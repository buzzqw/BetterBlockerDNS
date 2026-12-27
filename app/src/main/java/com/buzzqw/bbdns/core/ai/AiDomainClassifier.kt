/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Ported from BlockAds Android (app.pwhs.blockads.utils.AiDomainClassifier),
 * https://github.com/pass-with-high-score/blockads-android, GPL-3.0.
 * Model data: https://github.com/pass-with-high-score/blockads-ai (MIT).
 */
package com.buzzqw.bbdns.core.ai

import android.content.Context
import android.util.LruCache
import java.io.File
import java.io.InputStream
import java.net.IDN
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.ln

enum class AiSignal {
    AD_KEYWORD,
    SUBDOMAIN_AD,
    SUSPICIOUS_TLD,
    HIGH_ENTROPY,
    SAFE_SERVICE_PREFIX
}

data class AiDomainVerdict(
    val domain: String,
    val score: Float,
    val isAd: Boolean,
    val signals: List<AiSignal>
)

/**
 * Zero-dependency on-device domain classifier executing the BTRE v1 binary tree ensemble
 * (16 / 24 / 25 features) optionally paired with Stage 1 CNGR v1 char n-gram model
 * downloaded on demand from pass-with-high-score/blockads-ai.
 */
class AiDomainClassifier private constructor(
    val nFeatures: Int,
    private val nTrees: Int,
    private val baseValue: Float,
    private val treeOffsets: IntArray,
    private val featureIds: ByteArray,
    private val flags: ByteArray,
    private val trueChildren: IntArray,
    private val falseChildren: IntArray,
    private val values: FloatArray,
    private val charNgramModel: AiCharNgramModel? = null,
    val config: AiModelConfig = AiModelConfig.DEFAULT,
    val threshold: Float = config.decisionThreshold
) {
    private val cache = LruCache<String, AiDomainVerdict>(4096)

    fun classify(rawDomain: String): AiDomainVerdict {
        val domain = normalizeDomain(rawDomain)
        if (domain.isEmpty() || !domain.contains('.') || isIpAddress(domain) || isLocalDomain(domain)) {
            return AiDomainVerdict(domain, 0f, false, emptyList())
        }
        if (AiSafeDomains.contains(domain)) {
            return AiDomainVerdict(domain, 0f, false, listOf(AiSignal.SAFE_SERVICE_PREFIX))
        }
        cache.get(domain)?.let { return it }

        val features = DoubleArray(nFeatures)
        val signals = extractFeatures(domain, features, config, charNgramModel)
        var prob = evaluateTrees(features)
        // The model may only block when it has a concrete reason. A readable
        // name with no ad, tracking or phishing clue is scored on its shape
        // alone, and long words from languages the model was not trained on
        // (corrieredellasera.it, miamammausalinux.org) look random to it.
        if (prob > SHAPE_ONLY_MAX_SCORE && isShapeOnly(domain, features)) {
            prob = SHAPE_ONLY_MAX_SCORE
        }
        val verdict = AiDomainVerdict(
            domain = domain,
            score = prob,
            isAd = prob >= threshold,
            signals = signals
        )
        cache.put(domain, verdict)
        return verdict
    }

    internal fun evaluateTrees(features: DoubleArray): Float {
        var rawScore = baseValue.toDouble()
        for (t in 0 until nTrees) {
            val baseIdx = treeOffsets[t]
            var rel = 0
            while (true) {
                val idx = baseIdx + rel
                val fid = featureIds[idx].toInt()
                if (fid < 0) {
                    rawScore += values[idx]
                    break
                }
                val fv = features[fid]
                rel = if (fv.isNaN()) {
                    if ((flags[idx].toInt() and 1) != 0) trueChildren[idx] else falseChildren[idx]
                } else if (fv <= values[idx].toDouble()) {
                    trueChildren[idx]
                } else {
                    falseChildren[idx]
                }
            }
        }
        return (1.0 / (1.0 + exp(-rawScore))).toFloat()
    }

    companion object {
        const val DEFAULT_THRESHOLD = AiModelConfig.DEFAULT_THRESHOLD
        const val MODEL_DIR = "ai"
        const val MODEL_FILENAME = "adblock_trees.bin"
        const val CHAR_NGRAM_FILENAME = "adblock_char_ngram.bin"
        const val META_FILENAME = "model_meta.json"
        const val BLOCK_REASON_AI_SHIELD = "ai_shield"

        @Volatile
        private var instance: AiDomainClassifier? = null

        fun modelFile(context: Context): File = File(File(context.filesDir, MODEL_DIR), MODEL_FILENAME)

        fun charNgramFile(context: Context): File = File(File(context.filesDir, MODEL_DIR), CHAR_NGRAM_FILENAME)

        fun metaFile(context: Context): File = File(File(context.filesDir, MODEL_DIR), META_FILENAME)

        fun isModelDownloaded(context: Context): Boolean {
            val f = modelFile(context)
            return f.isFile && f.length() >= 20
        }

        fun getOrLoad(context: Context): AiDomainClassifier? {
            instance?.let { return it }
            if (!isModelDownloaded(context)) return null
            return synchronized(this) {
                instance ?: loadFromStorage(context)?.also { instance = it }
            }
        }

        fun reload(context: Context): AiDomainClassifier? = synchronized(this) {
            instance = loadFromStorage(context)
            instance
        }

        fun peekFeatureCount(bytes: ByteArray): Int {
            require(bytes.size >= 16) { "BTRE file too small" }
            val buf = ByteBuffer.wrap(bytes, 0, 16).order(ByteOrder.LITTLE_ENDIAN)
            require(
                buf.get() == 'B'.code.toByte() &&
                    buf.get() == 'T'.code.toByte() &&
                    buf.get() == 'R'.code.toByte() &&
                    buf.get() == 'E'.code.toByte()
            ) { "Invalid BTRE magic" }
            val version = buf.short.toInt() and 0xFFFF
            require(version == 1) { "Unsupported BTRE version: $version" }
            return buf.short.toInt() and 0xFFFF
        }

        private fun loadFromStorage(context: Context): AiDomainClassifier? {
            val bin = modelFile(context)
            if (!bin.isFile || bin.length() < 20) return null
            val config = runCatching {
                val meta = metaFile(context)
                if (meta.isFile) AiModelConfig.fromJson(meta.readText()) else AiModelConfig.DEFAULT
            }.getOrDefault(AiModelConfig.DEFAULT)
            val ngram = runCatching {
                val nf = charNgramFile(context)
                if (nf.isFile && nf.length() >= 20) {
                    nf.inputStream().use { AiCharNgramModel.fromStream(it) }
                } else null
            }.getOrNull()
            return runCatching {
                bin.inputStream().use { fromStream(it, config, charNgramModel = ngram) }
            }.getOrNull()
        }

        fun fromStream(
            input: InputStream,
            config: AiModelConfig = AiModelConfig.DEFAULT,
            threshold: Float = config.decisionThreshold,
            charNgramModel: AiCharNgramModel? = null
        ): AiDomainClassifier {
            val bytes = input.readBytes()
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(bytes.size >= 20) { "BTRE file too small" }
            require(
                buf.get() == 'B'.code.toByte() &&
                    buf.get() == 'T'.code.toByte() &&
                    buf.get() == 'R'.code.toByte() &&
                    buf.get() == 'E'.code.toByte()
            ) { "Invalid BTRE magic" }

            val version = buf.short.toInt() and 0xFFFF
            require(version == 1) { "Unsupported BTRE version: $version" }
            val nFeatures = buf.short.toInt() and 0xFFFF
            require(nFeatures == 16 || nFeatures == 24 || nFeatures == 25) {
                "Unsupported feature count: $nFeatures"
            }
            if (nFeatures == 25) {
                require(charNgramModel != null) {
                    "25-feature BTRE model requires CNGR v1 char n-gram model"
                }
            }
            val nTrees = buf.short.toInt() and 0xFFFF
            require(nTrees > 0) { "BTRE contains no trees" }
            buf.short // reserved
            val baseValue = buf.float

            val treeOffsets = IntArray(nTrees) { buf.int }
            val nNodes = buf.int
            require(nNodes > 0) { "BTRE contains no nodes" }
            val featureIds = ByteArray(nNodes)
            val flags = ByteArray(nNodes)
            val trueChildren = IntArray(nNodes)
            val falseChildren = IntArray(nNodes)
            val values = FloatArray(nNodes)

            for (i in 0 until nNodes) {
                featureIds[i] = buf.get()
                flags[i] = buf.get()
                trueChildren[i] = buf.short.toInt() and 0xFFFF
                falseChildren[i] = buf.short.toInt() and 0xFFFF
                values[i] = buf.float
            }
            return AiDomainClassifier(
                nFeatures = nFeatures,
                nTrees = nTrees,
                baseValue = baseValue,
                treeOffsets = treeOffsets,
                featureIds = featureIds,
                flags = flags,
                trueChildren = trueChildren,
                falseChildren = falseChildren,
                values = values,
                charNgramModel = charNgramModel,
                config = config,
                threshold = threshold
            )
        }

        /**
         * Highest score for a domain blocked on its shape alone: below the
         * lowest "suspicious" mark in the log details, so it is shown as safe.
         */
        const val SHAPE_ONLY_MAX_SCORE = 0.45f

        /**
         * True when nothing but the look of the name speaks against [domain],
         * so the model's score is not enough to block it: no concrete reason
         * ([hasConcreteEvidence]) and a name that reads like real words. On
         * cloud and CDN hosts a random-looking first part is normal
         * (d1v5b45xd905zm.cloudfront.net), so there only the concrete reasons
         * count, digits excluded.
         */
        internal fun isShapeOnly(domain: String, features: DoubleArray): Boolean {
            val onInfra = INFRA_SUFFIXES.any { domain == it || domain.endsWith(".$it") }
            if (hasConcreteEvidence(domain, features, countDigits = !onInfra)) return false
            return onInfra || looksLikeWords(domain)
        }

        /**
         * True when there is a reason to block beyond the look of the name: an
         * ad or tracking word, a tracking label (tag, stats, audit...), a
         * suspicious TLD, digits mixed into letters, or (with the 24/25-feature
         * models) punycode,
         * a brand imitation, a phishing word, free hosting, a dynamic DNS or
         * tunnel service, or a crypto word.
         */
        internal fun hasConcreteEvidence(
            domain: String,
            features: DoubleArray,
            countDigits: Boolean = true
        ): Boolean {
            if (features[4] > 0.0 || features[14] > 0.0) return true
            if (countDigits && hasEmbeddedDigit(domain)) return true
            // The downloaded metadata may shorten the TLD list (v13 dropped
            // .site), but spam on those TLDs is still a clue here. The list
            // leaves out .info, which many ordinary projects use.
            if (AiModelConfig.DEFAULT_SUSPICIOUS_TLDS.any { domain.endsWith(it) }) return true
            val (subdomains, sld) = splitDomainParts(domain)
            if (subdomains.any { sub -> splitTokens(sub).any { it in TRACKING_LABELS } }) return true
            if (TRACKING_SLD_PARTS.any { it in sld }) return true
            if (features.size >= 24) {
                for (i in intArrayOf(16, 17, 18, 20, 21, 22)) {
                    if (features[i] > 0.0) return true
                }
            }
            return false
        }

        /**
         * True when the name (without its TLD) reads like real words: only
         * letters and hyphens (a number may only close a word, as in images2
         * or s3), at least 25% vowels, and no label with more than five
         * consonants in a row (so abbreviations such as cartabcc pass).
         * Random strings such as xjq7k2lmz or mxpnl fail this, so the model
         * can still block them.
         */
        internal fun looksLikeWords(domain: String): Boolean {
            val (subdomains, sld) = splitDomainParts(domain)
            val labels = subdomains + sld
            var letters = 0
            var vowels = 0
            for (label in labels) {
                if (label.isEmpty()) return false
                var run = 0
                for ((i, ch) in label.withIndex()) {
                    when {
                        ch == '-' -> run = 0
                        ch in '0'..'9' -> {
                            if (i + 1 < label.length && label[i + 1] in 'a'..'z') return false
                            run = 0
                        }
                        ch !in 'a'..'z' -> return false
                        ch in VOWELS -> { letters++; vowels++; run = 0 }
                        else -> {
                            letters++
                            run++
                            if (run > 5) return false
                        }
                    }
                }
            }
            return letters >= 4 && vowels >= letters * 0.25
        }

        /**
         * True when a digit sits before a letter in a label (xjq7k2lmz, 2mdn,
         * d1v5b45): typical of generated names. A number that closes a word
         * (images2, s3, api16-access, eu-west-1) is not counted.
         */
        internal fun hasEmbeddedDigit(domain: String): Boolean {
            for (i in 0 until domain.length - 1) {
                if (domain[i] in '0'..'9' && domain[i + 1] in 'a'..'z') return true
            }
            return false
        }

        /** Subdomain words used by tracking and measurement hosts. */
        private val TRACKING_LABELS = setOf(
            "tag", "tags", "audit", "stat", "stats", "collect", "collector",
            "counter", "insights", "measure", "measurement"
        )

        /** Parts of a site name that mark a tracking service. */
        private val TRACKING_SLD_PARTS = listOf("insights", "tagmanager", "tagservices")

        /** Cloud and CDN hosts whose first label is usually a random id. */
        private val INFRA_SUFFIXES = listOf(
            "cloudfront.net", "amazonaws.com", "googleapis.com", "googleusercontent.com",
            "gstatic.com", "akamaized.net", "akamaihd.net", "edgekey.net", "edgesuite.net",
            "azureedge.net", "fastly.net", "r2.dev", "b-cdn.net"
        )

        private const val VOWELS = "aeiouy"

        internal fun normalizeDomain(raw: String): String {
            var d = raw.trim().lowercase().trimEnd('.')
            if (d.startsWith("www.")) d = d.substring(4)
            return d
        }

        fun isIpAddress(host: String): Boolean {
            if (host.isEmpty()) return false
            if (':' in host) return true
            var dots = 0
            for (ch in host) {
                if (ch == '.') dots++
                else if (ch !in '0'..'9') return false
            }
            return dots == 3
        }

        private fun isLocalDomain(domain: String): Boolean =
            domain.endsWith(".local") || domain.endsWith(".lan") || domain.endsWith(".arpa") ||
                domain.endsWith(".internal") || domain.endsWith(".home")

        internal fun extractFeatures(
            domain: String,
            out: DoubleArray,
            config: AiModelConfig = AiModelConfig.DEFAULT,
            charNgramModel: AiCharNgramModel? = null
        ): List<AiSignal> {
            val (normDomain, isIdnSpoof) = decodePunycodeAndHomoglyphs(domain, config.brandNames)
            val (subdomains, sld) = splitDomainParts(domain)
            val (_, normSld) = splitDomainParts(normDomain)

            val length = domain.length
            var hyphens = 0
            var digits = 0
            var vowels = 0
            for (ch in domain) {
                if (ch == '-') hyphens++
                if (ch in '0'..'9') digits++
                if (ch == 'a' || ch == 'e' || ch == 'i' || ch == 'o' || ch == 'u') vowels++
            }
            val safeLen = length.coerceAtLeast(1).toDouble()
            val digitRatio = digits / safeLen
            val vowelRatio = vowels / safeLen
            val entropy = shannonEntropy(domain)

            val tokens = splitTokens(domain)
            val normTokens = splitTokens(normDomain)
            val subTokens = subdomains.flatMap { splitTokens(it) }
            val sldTokens = splitTokens(sld)

            val sldCollapsed = sld.replace("-", "")
            val subAdHits = subTokens.sumOf { matchAdRoot(it, isSubdomain = true, config) }
            var sldAdHits = sldTokens.sumOf { matchAdRoot(it, isSubdomain = false, config) }
            if (sldAdHits == 0 && sldCollapsed != sld) {
                sldAdHits = matchAdRoot(sldCollapsed, isSubdomain = false, config)
            }
            val adHits = subAdHits + sldAdHits

            val subBenignHits = subdomains.count { sub ->
                sub in config.benignSubPrefixes ||
                    splitTokens(sub).any { it in config.benignSubPrefixes }
            }
            val effectiveBenign = if (sldAdHits > 0) 0 else subBenignHits
            val isSafeService = if (effectiveBenign > 0) 1.0 else 0.0
            val adIntentDelta = (adHits - effectiveBenign).toDouble()
            val isSuspiciousTld = if (config.suspiciousTlds.any { domain.endsWith(it) }) 1.0 else 0.0

            out[0] = length.toDouble()
            out[1] = hyphens.toDouble()
            out[2] = digitRatio
            out[3] = entropy
            out[4] = if (adHits > 0) 1.0 else 0.0
            out[5] = if (subAdHits > 0) 1.0 else 0.0
            out[6] = if (sldAdHits > 0) 1.0 else 0.0
            out[7] = adHits.toDouble()
            out[8] = subAdHits.toDouble()
            out[9] = sldAdHits.toDouble()
            out[10] = subBenignHits.toDouble()
            out[11] = isSafeService
            out[12] = adIntentDelta
            out[13] = sld.length.toDouble()
            out[14] = isSuspiciousTld
            out[15] = vowelRatio

            if (out.size >= 24) {
                var hasBrandCombo = 0.0
                // The TLD is not part of the name that could imitate a brand:
                // without this, share.google or any *.apple / *.amazon site
                // looks like a "brand + other word" phishing domain.
                val domainNoTld = domain.substringBeforeLast('.')
                val normDomainNoTld = normDomain.substringBeforeLast('.')
                if (sld !in OFFICIAL_BRAND_SLDS) {
                    if (isTyposquatting(sld, config.brandNames) || isTyposquatting(normSld, config.brandNames)) {
                        hasBrandCombo = 1.0
                    } else {
                        // Whole-word match (the v13 model was trained this way):
                        // "rappler" or "pineapple" contain "apple" but are not
                        // imitations of it.
                        val tokSet = splitTokens(domainNoTld).toSet()
                        val normTokSet = splitTokens(normDomainNoTld).toSet()
                        val sldHasPhish = config.phishingKeywords.any { it in sld || it in normSld }
                        for (brand in config.brandNames) {
                            if ((brand in tokSet && sld != brand) ||
                                (brand in normTokSet && (sld != brand || isIdnSpoof > 0f)) ||
                                (isIdnSpoof > 0f && brand in normDomainNoTld) ||
                                (sldHasPhish && sld != brand && (brand in sld || brand in normSld))
                            ) {
                                hasBrandCombo = 1.0
                                break
                            }
                        }
                    }
                }
                val phishHits = tokens.count { it in config.phishingKeywords } +
                    normTokens.count { it in config.phishingKeywords }
                val subPhishHits = subTokens.count { it in config.phishingKeywords }
                val isIdnPunycode = if (isIdnSpoof > 0f || "xn--" in domain) 1.0 else 0.0
                val isFreeHosting = if (FREE_HOSTING_SUFFIXES.any { domain.endsWith(it) }) 1.0 else 0.0
                val isDdnsTunnel = if (DDNS_TUNNEL_PATTERNS.any { it in domain }) 1.0 else 0.0
                val hasCrypto = if (CRYPTO_KEYWORDS.any { it in domain }) 1.0 else 0.0
                val sldEntropy = shannonEntropy(sld)

                out[16] = isIdnPunycode
                out[17] = hasBrandCombo
                out[18] = phishHits.toDouble()
                out[19] = subPhishHits.toDouble()
                out[20] = isFreeHosting
                out[21] = isDdnsTunnel
                out[22] = hasCrypto
                out[23] = sldEntropy
            }

            if (out.size >= 25 && charNgramModel != null) {
                out[24] = charNgramModel.score(domain)
            }

            return buildList(5) {
                if (adHits > 0) add(AiSignal.AD_KEYWORD)
                if (subAdHits > 0) add(AiSignal.SUBDOMAIN_AD)
                if (isSuspiciousTld > 0.0) add(AiSignal.SUSPICIOUS_TLD)
                if (entropy >= 3.8) add(AiSignal.HIGH_ENTROPY)
                if (effectiveBenign > 0 && adHits == 0) add(AiSignal.SAFE_SERVICE_PREFIX)
            }
        }

        private fun decodePunycodeAndHomoglyphs(domain: String, brandNames: Set<String>): Pair<String, Float> {
            var isSpoofed = 0f
            val decoded = if ("xn--" in domain) {
                isSpoofed = 1f
                runCatching { IDN.toUnicode(domain) }.getOrDefault(domain)
            } else {
                domain
            }

            val sb = StringBuilder(decoded.length)
            var hasCyrillic = false
            for (ch in decoded) {
                val mapped = CYRILLIC_HOMOGLYPHS[ch]
                if (mapped != null) {
                    hasCyrillic = true
                    sb.append(mapped)
                } else {
                    sb.append(ch)
                }
            }
            var norm = sb.toString()
            if (hasCyrillic && ("xn--" in domain || brandNames.any { it in norm })) {
                isSpoofed = 1f
            }

            val (_, sld) = splitDomainParts(norm)
            if (sld !in OFFICIAL_BRAND_SLDS) {
                val sldLeet = buildString(sld.length) {
                    for (ch in sld) append(LEET_MAP[ch] ?: ch)
                }
                if (sldLeet != sld && brandNames.any { it in sldLeet }) {
                    isSpoofed = 1f
                    norm = norm.replaceFirst(sld, sldLeet)
                }
            }
            return norm to isSpoofed
        }

        private fun isTyposquatting(sld: String, brandNames: Set<String>): Boolean {
            for (brand in brandNames) {
                if (sld == brand) return false
                // Avoid flagging short <1-2 letters>bank names (bbank, vbank, mmbank) as mbbank/vpbank typosquats
                if (brand.endsWith("bank") && sld.endsWith("bank") && brand.length <= 6) continue
                val maxDist = if (brand.length >= 9) 2 else 1
                if (kotlin.math.abs(sld.length - brand.length) > maxDist) continue
                val dist = levenshtein(sld, brand)
                if (dist in 1..maxDist) return true
            }
            return false
        }

        private fun levenshtein(a: String, b: String): Int {
            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
                }
                val tmp = prev; prev = curr; curr = tmp
            }
            return prev[b.length]
        }

        private fun splitDomainParts(domain: String): Pair<List<String>, String> {
            val parts = domain.split('.')
            return if (parts.size >= 3 && parts[parts.size - 2] in SECOND_LEVEL_TLDS) {
                parts.subList(0, parts.size - 3) to parts[parts.size - 3]
            } else if (parts.size >= 2) {
                parts.subList(0, parts.size - 2) to parts[parts.size - 2]
            } else {
                emptyList<String>() to parts.firstOrNull().orEmpty()
            }
        }

        private fun splitTokens(s: String): List<String> =
            TOKEN_REGEX.split(s).filter { it.isNotEmpty() }

        private fun matchAdRoot(token: String, isSubdomain: Boolean, config: AiModelConfig): Int {
            if (token.isEmpty()) return 0
            if (token == "ad" || token == "ads") return 1
            if (isSubdomain && token in config.subAdTokens) return 1
            if ((token.startsWith("ad") || token.startsWith("ads")) && token.length > 2) {
                if (token !in config.benignAdWords && config.benignAdWords.none { token.startsWith(it) }) {
                    return 1
                }
            }
            if (token.endsWith("ads") && token.length >= 6) {
                if (token !in config.benignAdsWords && config.benignAdsSuffixes.none { token.endsWith(it) }) {
                    return 1
                }
            }
            for (root in config.adRoots) {
                // "mediate" also opens ordinary words and names (MediaTek,
                // mediateca), so it counts only where the word ends there.
                if (root == "mediate" && !token.endsWith(root)) continue
                if (root in token) return 1
            }
            return 0
        }

        private fun shannonEntropy(s: String): Double {
            if (s.isEmpty()) return 0.0
            val counts = HashMap<Char, Int>(16)
            for (ch in s) counts[ch] = (counts[ch] ?: 0) + 1
            val len = s.length.toDouble()
            val invLn2 = 1.0 / ln(2.0)
            var sum = 0.0
            for (c in counts.values) {
                val p = c / len
                sum -= p * ln(p) * invLn2
            }
            return sum
        }

        private val TOKEN_REGEX = Regex("[-._0-9]+")
        private val SECOND_LEVEL_TLDS = setOf("com", "edu", "gov", "org", "net", "co", "ac")

        private val OFFICIAL_BRAND_SLDS = setOf(
            "google", "googleapis", "googleusercontent", "googlevideo", "googlemail",
            "googlesource", "gstatic", "apple", "icloud", "mzstatic", "paypal", "paypalobjects",
            "microsoft", "microsoftonline", "microsoftpersonalcontent", "live", "azure",
            "facebook", "fbcdn", "instagram", "whatsapp", "amazon", "amazonaws",
            "cloudfront", "netflix", "nflxvideo", "twitter", "twimg", "telegram",
            "binance", "trbinance", "coinbase", "vietcombank", "techcombank", "mbbank", "vpbank",
            "bidv", "agribank", "shopee", "shopeemobile", "lazada", "tiki", "tikicdn",
            "zalo", "zalocdn", "metamask"
        )

        private val FREE_HOSTING_SUFFIXES = listOf(
            "pages.dev", "vercel.app", "netlify.app", "firebaseapp.com", "web.app",
            "github.io", "gitlab.io", "glitch.me", "render.com", "railway.app"
        )

        private val DDNS_TUNNEL_PATTERNS = listOf(
            "ngrok", "ngrok-free.app", "trycloudflare.com", "loca.lt", "serveo.net",
            "duckdns.org", "no-ip", "ddns.net", "hopto.org", "zapto.org", "dynu.net"
        )

        private val CRYPTO_KEYWORDS = listOf(
            "coinhive", "cryptoloot", "coinimp", "minr", "cryptominer", "crypto-loot",
            "webminer", "monero", "minexmr", "nanopool", "stratum"
        )

        private val CYRILLIC_HOMOGLYPHS = mapOf(
            'а' to 'a', 'с' to 'c', 'е' to 'e', 'о' to 'o', 'р' to 'p', 'х' to 'x',
            'у' to 'y', 'і' to 'i', 'ј' to 'j', 'ѕ' to 's', 'ԁ' to 'd', 'ԛ' to 'q', 'ԝ' to 'w'
        )

        private val LEET_MAP = mapOf(
            '0' to 'o', '1' to 'l', '3' to 'e', '4' to 'a', '5' to 's'
        )
    }
}
