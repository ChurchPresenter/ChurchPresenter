package org.churchpresenter.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import org.churchpresenter.signage.core.ProofRequest
import org.churchpresenter.signage.core.ProofResponse
import org.churchpresenter.signage.core.SignageJson
import org.churchpresenter.signage.hub.proofs

/** A proof request is two short strings; anything longer is not one. */
private const val MAX_PROOF_REQUEST = 1024L

/** Where a player finds the encrypted link, asked on the plain port it discovered. */
internal fun Route.securePortRoute(server: CompanionServer) {
    get("/secure-port") {
        val port = server.signageLink.port
        if (port == null) call.respond(HttpStatusCode.NotFound) else call.respondText(port.toString())
    }
}

/** A player asking, before it sends its token, whether this computer knows its screen. */
internal fun Route.proveRoute(server: CompanionServer, certificateSha256: String) {
    post("/prove") {
        val length = call.request.contentLength()
        val asked = if (length == null || length > MAX_PROOF_REQUEST) null else decodeProofRequest(call.receiveText())
        if (asked == null) {
            call.respond(HttpStatusCode.BadRequest)
            return@post
        }
        val proofs = server.signage?.registry?.proofs(asked.playerId, asked.nonce, certificateSha256).orEmpty()
        call.respondText(
            SignageJson.encodeToString(ProofResponse.serializer(), ProofResponse(proofs)),
            ContentType.Application.Json,
        )
    }
}

private fun decodeProofRequest(body: String): ProofRequest? = try {
    SignageJson.decodeFromString(ProofRequest.serializer(), body)
} catch (_: IllegalArgumentException) {
    null
}
