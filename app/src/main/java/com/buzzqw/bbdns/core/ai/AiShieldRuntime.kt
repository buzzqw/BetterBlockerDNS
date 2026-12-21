/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.buzzqw.bbdns.core.ai

import android.content.Context
import com.buzzqw.bbdns.core.diagnostics.DiagnosticsCounters

/**
 * Process-wide AI Shield state shared by the settings screen, the DNS rule and
 * the diagnostics log. The packet path only reads @Volatile fields and the
 * already-loaded classifier; no disk or network access happens there.
 */
object AiShieldRuntime {
    @Volatile
    var enabled: Boolean = false
        private set

    @Volatile
    var threshold: Float = DEFAULT_THRESHOLD
        private set

    @Volatile
    private var appContext: Context? = null

    const val DEFAULT_THRESHOLD = 0.80f

    fun configure(context: Context, enabled: Boolean, threshold: Float) {
        appContext = context.applicationContext
        this.enabled = enabled
        this.threshold = threshold.coerceIn(0.1f, 0.99f)
        if (enabled) {
            // Load the model off the main thread; when absent this is a cheap
            // file check and the feature simply stays inert.
            runCatching { AiDomainClassifier.getOrLoad(context.applicationContext) }
        }
    }

    /** Reloads the classifier after an OTA model download or delete. */
    fun reloadModel(context: Context) {
        runCatching { AiDomainClassifier.reload(context.applicationContext) }
    }

    fun modelAvailable(context: Context): Boolean =
        runCatching { AiDomainClassifier.isModelDownloaded(context.applicationContext) }.getOrDefault(false)

    /** Blocking decision on the DNS path, with cheap counters for the battery log. */
    fun shouldBlock(domain: String): Boolean {
        if (!enabled) return false
        val ctx = appContext ?: return false
        val classifier = AiDomainClassifier.getOrLoad(ctx) ?: return false
        val start = System.nanoTime()
        val verdict = classifier.classify(domain)
        val elapsed = System.nanoTime() - start
        val blocked = verdict.score >= threshold
        DiagnosticsCounters.aiCalls.incrementAndGet()
        DiagnosticsCounters.aiNanos.addAndGet(elapsed)
        if (blocked) DiagnosticsCounters.aiBlocks.incrementAndGet()
        return blocked
    }

    /** Verdict for display (log details) regardless of the blocking toggle. */
    fun analyze(context: Context, domain: String): AiDomainVerdict? {
        val classifier = AiDomainClassifier.getOrLoad(context.applicationContext) ?: return null
        return runCatching { classifier.classify(domain) }.getOrNull()
    }

    /** True when [domain] would be blocked by the current AI Shield settings. */
    fun isBlockedByAi(domain: String): Boolean {
        if (!enabled) return false
        val ctx = appContext ?: return false
        val classifier = AiDomainClassifier.getOrLoad(ctx) ?: return false
        return runCatching { classifier.classify(domain).score >= threshold }.getOrDefault(false)
    }
}
