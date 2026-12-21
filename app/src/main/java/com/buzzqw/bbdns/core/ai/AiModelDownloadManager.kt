/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Download logic inspired by BlockAds Android
 * (app.pwhs.blockads.data.remote.AiModelDownloadManager), GPL-3.0.
 * Model files are published by https://github.com/pass-with-high-score/blockads-ai (MIT).
 */

package com.buzzqw.bbdns.core.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class AiModelInfo(
    val isDownloaded: Boolean,
    val version: String?,
    val fileSizeBytes: Long,
    val lastUpdatedMs: Long
)

/**
 * Downloads the on-device classifier (`adblock_trees.bin`, `adblock_char_ngram.bin`
 * for 25-feature models, and `model_meta.json`)
 * from the public blockads-ai GitHub release. The APK stays source-only: the
 * model is not bundled and is fetched only when the user taps the button.
 */
class AiModelDownloadManager(
    private val context: Context,
    private val client: OkHttpClient
) {
    private val mutex = Mutex()

    companion object {
        private const val TREES_URL =
            "https://github.com/pass-with-high-score/blockads-ai/releases/latest/download/adblock_trees.bin"
        private const val NGRAM_URL =
            "https://github.com/pass-with-high-score/blockads-ai/releases/latest/download/adblock_char_ngram.bin"
        private const val META_URL =
            "https://github.com/pass-with-high-score/blockads-ai/releases/latest/download/model_meta.json"
        private const val VERSION_FILE = "version.txt"
    }

    private fun aiDir(): File = File(context.filesDir, AiDomainClassifier.MODEL_DIR).apply { mkdirs() }

    fun isModelDownloaded(): Boolean = AiDomainClassifier.isModelDownloaded(context)

    fun getInstalledVersion(): String? {
        if (!isModelDownloaded()) return null
        val vf = File(aiDir(), VERSION_FILE)
        return runCatching { vf.readText().trim().ifEmpty { null } }.getOrNull()
    }

    fun getModelInfo(): AiModelInfo {
        val bin = AiDomainClassifier.modelFile(context)
        val downloaded = bin.isFile && bin.length() >= 20
        val ngram = AiDomainClassifier.charNgramFile(context)
        return AiModelInfo(
            isDownloaded = downloaded,
            version = if (downloaded) getInstalledVersion() else null,
            fileSizeBytes = if (downloaded) bin.length() + (if (ngram.isFile) ngram.length() else 0L) else 0L,
            lastUpdatedMs = if (downloaded) bin.lastModified() else 0L
        )
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} for $url" }
            return response.body?.string() ?: error("Empty response for $url")
        }
    }

    private fun fetchBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code} for $url" }
            return response.body?.bytes() ?: error("Empty response for $url")
        }
    }

    /**
     * Downloads the latest model, validates its BTRE header with the downloaded
     * metadata, then swaps the live files atomically. Old files stay in place
     * if any step fails.
     */
    suspend fun downloadOrUpdate(): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val metaText = fetchText(META_URL)
                val config = runCatching { AiModelConfig.fromJson(metaText) }
                    .getOrDefault(AiModelConfig.DEFAULT)
                val trees = fetchBytes(TREES_URL)
                check(trees.size >= 20) { "Downloaded model is truncated (${trees.size} bytes)" }
                // 25-feature models need their char n-gram stage; older ones do not.
                val nFeatures = AiDomainClassifier.peekFeatureCount(trees)
                val ngramBytes = if (nFeatures == 25) fetchBytes(NGRAM_URL) else null
                val ngram = ngramBytes?.let { AiCharNgramModel.fromStream(it.inputStream()) }
                // Validate the whole pair before replacing the live model.
                AiDomainClassifier.fromStream(trees.inputStream(), config, charNgramModel = ngram)

                val dir = aiDir()
                val tmpTrees = File(dir, "${AiDomainClassifier.MODEL_FILENAME}.tmp")
                val tmpMeta = File(dir, "${AiDomainClassifier.META_FILENAME}.tmp")
                val tmpNgram = File(dir, "${AiDomainClassifier.CHAR_NGRAM_FILENAME}.tmp")
                tmpTrees.writeBytes(trees)
                tmpMeta.writeText(metaText)
                if (ngramBytes != null) tmpNgram.writeBytes(ngramBytes)

                val finalNgram = File(dir, AiDomainClassifier.CHAR_NGRAM_FILENAME)
                if (ngramBytes != null) swap(tmpNgram, finalNgram) else finalNgram.delete()
                swap(tmpTrees, File(dir, AiDomainClassifier.MODEL_FILENAME))
                swap(tmpMeta, File(dir, AiDomainClassifier.META_FILENAME))
                val version = config.version.ifBlank { "latest" }
                File(dir, VERSION_FILE).writeText(version)
                AiShieldRuntime.reloadModel(context)
                version
            }
        }
    }

    private fun swap(tmp: File, target: File) {
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    suspend fun deleteModel(): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            val dir = aiDir()
            File(dir, AiDomainClassifier.MODEL_FILENAME).delete()
            File(dir, AiDomainClassifier.CHAR_NGRAM_FILENAME).delete()
            File(dir, AiDomainClassifier.META_FILENAME).delete()
            File(dir, VERSION_FILE).delete()
            AiShieldRuntime.reloadModel(context)
        }
    }
}
