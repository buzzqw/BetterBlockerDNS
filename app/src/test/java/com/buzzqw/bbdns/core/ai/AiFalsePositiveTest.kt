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

    private fun shapeOnly(domain: String): Boolean {
        return AiDomainClassifier.isShapeOnly(domain, features(domain))
    }

    @Test
    fun readableNamesWithoutCluesAreShapeOnly() {
        assertTrue(shapeOnly("miamammausalinux.org"))
        assertTrue(shapeOnly("corrieredellasera.it"))
        assertTrue(shapeOnly("punto-informatico.it"))
        assertTrue(shapeOnly("giallozafferano.it"))
        assertTrue(shapeOnly("salvatorearanzulla.it"))
        assertTrue(shapeOnly("titolari.cartabcc.it"))
        assertTrue(shapeOnly("app.cartabcc.it"))
        assertTrue(shapeOnly("images2-comm.rcsobjects.it"))
        assertTrue(shapeOnly("h3.market.xiaomi.com"))
    }

    @Test
    fun randomIdsOnCloudHostsAreShapeOnly() {
        assertTrue(shapeOnly("d1v5b45xd905zm.cloudfront.net"))
        assertTrue(shapeOnly("public-satispay-com.s3.amazonaws.com"))
        assertTrue(shapeOnly("myphonenumbers-pa.googleapis.com"))
        assertFalse(shapeOnly("firebaselogging-pa.googleapis.com"))
    }

    @Test
    fun clearSignalsAndRandomNamesAreNotShapeOnly() {
        assertFalse(shapeOnly("doubleclick.net"))
        assertFalse(shapeOnly("pubads.g.doubleclick.net"))
        assertFalse(shapeOnly("tracking.example.com"))
        assertFalse(shapeOnly("xjq7k2lmz.com"))
        assertFalse(shapeOnly("qwzrtplk.top"))
        assertFalse(shapeOnly("cdn.mxpnl.com"))
        assertFalse(shapeOnly("mmstat.com"))
        assertFalse(shapeOnly("google-verify.com"))
        assertFalse(shapeOnly("paypal-login.com"))
        assertFalse(shapeOnly("tag.movingup.it"))
        assertFalse(shapeOnly("audit.imrworldwide.com"))
        assertFalse(shapeOnly("static.cloudflareinsights.com"))
        assertFalse(shapeOnly("s0.2mdn.net"))
    }

    @Test
    fun mediateInsideAnotherWordIsNotAnAdName() {
        assertTrue(shapeOnly("sfepodownload.mediatek.com"))
        assertTrue(shapeOnly("sgepodownload.mediatek.com"))
        assertTrue(shapeOnly("mediateca.it"))
        assertFalse(shapeOnly("mediate.example.com"))
        assertFalse(shapeOnly("ads.mediatek.com"))
    }

    @Test
    fun readableInfoSitesAreShapeOnly() {
        assertTrue(shapeOnly("guardianproject.info"))
        assertFalse(shapeOnly("xjq7k2lmz.info"))
        assertFalse(shapeOnly("tracking.example.info"))
        assertFalse(shapeOnly("example.site"))
    }
}
