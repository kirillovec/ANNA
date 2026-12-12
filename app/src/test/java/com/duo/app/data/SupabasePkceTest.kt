package com.duo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabasePkceTest {
    @Test
    fun challengeMatchesRfc7636KnownVector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            SupabaseClient.pkceChallenge(verifier)
        )
    }

    @Test
    fun generatedVerifierAndChallengeAreUrlSafeAndConsistent() {
        val pkce = SupabaseClient.createPkceChallenge()
        assertTrue(pkce.verifier.length in 43..128)
        assertTrue(pkce.verifier.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertTrue(pkce.challenge.matches(Regex("^[A-Za-z0-9_-]+$")))
        assertEquals(SupabaseClient.pkceChallenge(pkce.verifier), pkce.challenge)
    }
}
