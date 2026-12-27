plugins {
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.jetbrains.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Guava reaches the build only through the Android Gradle plugin and its tools
// (it is not part of the app). Versions up to 33.7.1 have a known memory
// exhaustion flaw (GHSA-xxph-c9ww-hj94), so the build uses the patched one.
buildscript {
    dependencies {
        constraints {
            classpath("com.google.guava:guava:33.7.2-jre") {
                because("GHSA-xxph-c9ww-hj94: fixed in 33.7.2")
            }
            // Bouncy Castle is used by the Android Gradle plugin to sign the
            // APK; versions before 1.85 accept some malformed RSA signatures.
            // The three modules must share the same version.
            for (module in listOf("bcprov", "bcpkix", "bcutil")) {
                classpath("org.bouncycastle:$module-jdk18on:1.85") {
                    because("RSA PKCS#1 verification flaw fixed in 1.85")
                }
            }
        }
    }
}
