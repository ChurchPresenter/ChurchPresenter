package org.churchpresenter.signage.core

import kotlinx.serialization.KSerializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The proof both sides compute; the value here holds every copy of it to the same bytes. */
class SecureLinkTest {
    private val proof = serverProof("token-hash", "player", "nonce", "certificate")

    @Test
    fun theProofIsTheSameEverywhere() {
        assertEquals(EXPECTED, proof)
    }

    @Test
    fun everyPartOfItCounts() {
        assertNotEquals(proof, serverProof("other", "player", "nonce", "certificate"))
        assertNotEquals(proof, serverProof("token-hash", "other", "nonce", "certificate"))
        assertNotEquals(proof, serverProof("token-hash", "player", "other", "certificate"))
        assertNotEquals(proof, serverProof("token-hash", "player", "nonce", "other"))
    }

    @Test
    fun whatIsSentReadsBackAsItWas() {
        val asked = ProofRequest("player", "nonce")
        val answer = ProofResponse(listOf(proof))
        val replaced: ServerMessage = ServerMessage.NewToken("fresh")

        assertEquals(asked, roundTrip(ProofRequest.serializer(), asked))
        assertEquals(answer, roundTrip(ProofResponse.serializer(), answer))
        assertEquals(replaced, roundTrip(ServerMessage.serializer(), replaced))
        assertEquals(ProofResponse(), SignageJson.decodeFromString(ProofResponse.serializer(), "{}"))
    }

    private fun <T> roundTrip(serializer: KSerializer<T>, value: T): T =
        SignageJson.decodeFromString(serializer, SignageJson.encodeToString(serializer, value))

    private companion object {
        const val EXPECTED = "f2aecdef24a3b07ca2fe620c57baf4d13e609b66c8a20e084a0d7b750936ff96"
    }
}
