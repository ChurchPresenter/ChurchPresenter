package org.churchpresenter.signage.core

import kotlinx.serialization.Serializable
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Where ChurchPresenter's plain port answers, as plain text, the port its encrypted signage routes are
 * on. A ChurchPresenter from before the encrypted link answers 404.
 */
const val SECURE_PORT_PATH = "/api/signage/secure-port"

/** Where a paired player asks, over the encrypted link and without its token, for [ProofResponse]. */
const val PROVE_PATH = "/api/signage/prove"

/**
 * A paired player asking ChurchPresenter to show it knows this screen, before trusting it with the
 * token. [nonce] is fresh for each request.
 */
@Serializable
data class ProofRequest(val playerId: String, val nonce: String)

/**
 * [serverProof] for each token ChurchPresenter holds for the player that asked: usually one, two
 * while a token is being replaced. Empty when it does not know the screen.
 */
@Serializable
data class ProofResponse(val proofs: List<String> = emptyList())

/**
 * Shows that whoever computes it knows [tokenSha256], the hash ChurchPresenter keeps of a screen's
 * token, and ties that to the certificate of the connection it is sent over: [certificateSha256], so
 * an answer passed on from another computer does not match the certificate the player sees.
 */
fun serverProof(tokenSha256: String, playerId: String, nonce: String, certificateSha256: String): String {
    val mac = Mac.getInstance(PROOF_ALGORITHM)
    mac.init(SecretKeySpec(tokenSha256.toByteArray(), PROOF_ALGORITHM))
    val said = listOf(PROOF_CONTEXT, playerId, nonce, certificateSha256).joinToString("\n")
    return mac.doFinal(said.toByteArray()).joinToString("") { "%02x".format(it) }
}

private const val PROOF_ALGORITHM = "HmacSHA256"
private const val PROOF_CONTEXT = "churchpresenter-signage-proof-v1"
