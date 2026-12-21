/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.buzzqw.bbdns.core.ai

/**
 * Sites the AI Shield must never block, whatever score the model gives them.
 * A domain matches when it equals an entry or is a subdomain of it, so
 * `www.adnkronos.com` is covered by `adnkronos.com`. The user's own allowlist
 * is still checked first; this list only protects against model mistakes.
 */
object AiSafeDomains {
    private val DOMAINS = setOf(
        // Italian news agency: the "adn" prefix looks like an ad network.
        "adnkronos.com",
        // Google's short link for sharing Drive files: the ".google" TLD looks
        // like a brand imitation.
        "share.google"
    )

    fun contains(domain: String): Boolean {
        val d = domain.trim().lowercase().trimEnd('.')
        return DOMAINS.any { d == it || d.endsWith(".$it") }
    }
}
