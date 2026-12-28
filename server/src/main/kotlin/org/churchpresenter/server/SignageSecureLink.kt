package org.churchpresenter.server

import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.applicationEnvironment
import io.ktor.server.engine.embeddedServer
import io.ktor.server.engine.sslConnector
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.signage.core.sha256Hex
import java.io.IOException
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

/**
 * The signage routes over TLS, on a port of their own, open while [wanted]. Its certificate is made in
 * memory each time it opens and signed by nobody: a player trusts it by the proof tied to it
 * ([org.churchpresenter.signage.core.serverProof]), so there is no key to keep.
 */
internal class SignageSecureLink(private val server: CompanionServer, private val wanted: () -> Boolean) {
    /** The port it answers on, or null while it is closed. */
    @Volatile
    var port: Int? = null
        private set

    private var running: EmbeddedServer<*, *>? = null

    /** One thread, never cancelled, so opens and closes keep their order. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    fun refresh() {
        scope.launch { if (wanted()) open() else stop() }
    }

    @Synchronized
    private fun open() {
        if (running != null) return
        val password = "in-memory".toCharArray()
        val (keys, certificate) = newKeys(password)
        val fingerprint = sha256Hex(certificate.encoded)
        try {
            val opened = embeddedServer(
                Netty,
                applicationEnvironment {},
                { sslConnector(keys, ALIAS, { password }, { password }) { port = 0 } },
            ) {
                install(WebSockets) {
                    pingPeriodMillis = PING_PERIOD_MS
                    timeoutMillis = TIMEOUT_MS
                }
                routing { signageRoutes(server, fingerprint) }
            }
            opened.start(wait = false)
            running = opened
            port = runBlocking { opened.engine.resolvedConnectors().first().port }
            Log.info(TAG, "Encrypted signage link on port $port")
        } catch (e: IOException) {
            Log.warn(TAG, "Could not open the encrypted signage link: ${e.message}")
        }
    }

    @Synchronized
    fun stop() {
        port = null
        running?.stop(0, STOP_TIMEOUT_MS)
        running = null
    }

    private fun newKeys(password: CharArray): Pair<KeyStore, X509Certificate> {
        val pair = KeyPairGenerator.getInstance("EC")
            .also { it.initialize(ECGenParameterSpec("secp256r1"), SecureRandom()) }
            .generateKeyPair()
        val now = Instant.now()
        val name = X500Name("CN=ChurchPresenter Signage")
        val builder = JcaX509v3CertificateBuilder(
            name,
            BigInteger.valueOf(now.toEpochMilli()),
            Date.from(now.minus(1, ChronoUnit.DAYS)),
            Date.from(now.plus(VALID_DAYS, ChronoUnit.DAYS)),
            name,
            pair.public,
        )
        val signer = JcaContentSignerBuilder("SHA256withECDSA").build(pair.private)
        val certificate = JcaX509CertificateConverter().getCertificate(builder.build(signer))
        val keys = KeyStore.getInstance("PKCS12").apply { load(null, password) }
        keys.setKeyEntry(ALIAS, pair.private, password, arrayOf(certificate))
        return keys to certificate
    }

    private companion object {
        const val ALIAS = "signage"
        const val TAG = "Signage"
        const val VALID_DAYS = 3650L
        const val PING_PERIOD_MS = 10_000L
        const val TIMEOUT_MS = 20_000L
        const val STOP_TIMEOUT_MS = 1_000L
    }
}
