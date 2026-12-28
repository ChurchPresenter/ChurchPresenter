package org.churchpresenter.signage.hub

import org.churchpresenter.signage.core.serverProof
import org.churchpresenter.signage.core.sha256Hex

/**
 * What shows player [playerId] that this ChurchPresenter knows it, for the connection whose
 * certificate is [certificateSha256]; one proof per token it may have, none when it is unknown.
 */
fun ScreenRegistry.proofs(playerId: String, nonce: String, certificateSha256: String): List<String> {
    val hashes = screen(playerId)?.tokenHashes
        ?: removed.kept().firstOrNull { it.id == playerId }?.tokenHashes
    return hashes.orEmpty().map { serverProof(it, playerId, nonce, certificateSha256) }
}

/**
 * Records that [id] connected over the encrypted link showing [token]. The first time, its old token
 * has crossed the network in clear, so a new one is returned to send it; the same when it comes back
 * still showing the old one, the new one having been lost on the way. Null when there is nothing to send.
 */
fun ScreenRegistry.connectedSecurely(id: String, token: String): String? {
    val screen = screen(id) ?: return null
    val shown = sha256Hex(token.toByteArray())
    val replacing = screen.previousTokenSha256
    val tookTheNewOne = screen.secure && sameHash(screen.tokenSha256, shown)
    if (tookTheNewOne && replacing != null) replace(screen.copy(previousTokenSha256 = null))
    val lost = replacing != null && sameHash(replacing, shown)
    if (tookTheNewOne || (screen.secure && !lost)) return null
    val fresh = newToken()
    replace(screen.copy(secure = true, tokenSha256 = sha256Hex(fresh.toByteArray()), previousTokenSha256 = shown))
    return fresh
}
