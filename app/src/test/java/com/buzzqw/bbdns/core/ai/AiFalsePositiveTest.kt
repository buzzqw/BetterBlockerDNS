/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.buzzqw.bbdns.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFalsePositiveTest {

    private fun features(domain: String): DoubleArray {
        val out = DoubleArray(24)
        AiDomainClassifier.extractFeatures(domain, out)
        return out
    }

    @Test
    fun safeDomainsCoverSubdomainsButNotLookalikes() {
        assertTrue(AiSafeDomains.contains("adnkronos.com"))
        assertTrue(AiSafeDomains.contains("www.adnkronos.com"))
        assertTrue(AiSafeDomains.contains("share.google"))
        assertTrue(AiSafeDomains.contains("SHARE.GOOGLE."))
        assertFalse(AiSafeDomains.contains("notadnkronos.com"))
        assertFalse(AiSafeDomains.contains("share.google.evil.com"))
    }

    @Test
    fun adnkronosIsNotTreatedAsAnAdName() {
        assertEquals(0.0, features("adnkronos.com")[6], 0.0)
        assertEquals(0.0, features("adnkronos.com")[9], 0.0)
    }

    @Test
    fun brandTldIsNotABrandImitation() {
        assertEquals(0.0, features("share.google")[17], 0.0)
    }

    @Test
    fun realBrandImitationIsStillFlagged() {
        assertEquals(1.0, features("google-verify.com")[17], 0.0)
        assertEquals(1.0, features("paypall.com")[17], 0.0)
    }
}
