package org.churchpresenter.planningcenter.ui

import io.mockk.coEvery
import io.mockk.slot
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.runBlocking
import org.churchpresenter.planningcenter.PlanningCenterClient
import org.churchpresenter.planningcenter.OAuthAttempt
import org.churchpresenter.planningcenter.PlanningCenterAuthServer
import java.net.URI
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanningCenterConnectFlowTest {

    @BeforeTest
    fun stubClients() {
        mockkObject(PlanningCenterClient)
        mockkObject(PlanningCenterAuthServer)
    }

    @AfterTest
    fun cleanUp() {
        unmockkObject(PlanningCenterClient)
        unmockkObject(PlanningCenterAuthServer)
    }

    private class Recorder {
        var browsedUri: URI? = null
        var connected: List<Any?>? = null
        var error: String? = null
    }

    private fun run(recorder: Recorder = Recorder()): Recorder {
        runBlocking {
            connectToPlanningCenter(
                services = PlanningCenterImportServices(clientId = CLIENT_ID, clientSecret = CLIENT_SECRET),
                browse = { recorder.browsedUri = it },
                onConnected = { accessToken, refreshToken, expiresAtEpochMs, personName ->
                    recorder.connected = listOf(accessToken, refreshToken, expiresAtEpochMs, personName)
                },
                onError = { recorder.error = it },
            )
        }
        return recorder
    }

    @Test
    fun `a successful flow browses to the authorization url and connects with the person's name`() {
        val attempt = slot<OAuthAttempt>()
        val verifier = slot<String>()
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(capture(attempt)) } returns
            PlanningCenterAuthServer.CallbackResult.Success("auth-code")
        coEvery {
            PlanningCenterClient.exchangeCodeForToken(CLIENT_ID, CLIENT_SECRET, "auth-code", capture(verifier), any())
        } returns
            PlanningCenterClient.TokenOutcome.Success(
                PlanningCenterClient.TokenSet("access-1", "refresh-1", 123456789L),
            )
        coEvery { PlanningCenterClient.getCurrentPerson(any(), any()) } returns
            PlanningCenterClient.PersonOutcome.Success(PlanningCenterClient.ConnectedPerson("Jane Doe"))

        val recorder = run()

        assertTrue(recorder.browsedUri.toString().startsWith("https://"))
        assertTrue(CLIENT_ID in recorder.browsedUri.toString(), "the consent page is asked for the host's client")
        // One attempt throughout: its state and challenge go out, the callback is checked against
        // it, and its verifier proves the code.
        assertTrue("state=${attempt.captured.state}" in recorder.browsedUri.toString())
        assertTrue("code_challenge=${attempt.captured.codeChallenge}" in recorder.browsedUri.toString())
        assertEquals(attempt.captured.codeVerifier, verifier.captured)
        assertEquals(listOf("access-1", "refresh-1", 123456789L, "Jane Doe"), recorder.connected)
        assertNull(recorder.error)
    }

    @Test
    fun `a person lookup failure still connects, with a blank name`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Success("auth-code")
        coEvery { PlanningCenterClient.exchangeCodeForToken(any(), any(), any(), any(), any()) } returns
            PlanningCenterClient.TokenOutcome.Success(
                PlanningCenterClient.TokenSet("access-1", "refresh-1", 123456789L),
            )
        coEvery { PlanningCenterClient.getCurrentPerson(any(), any()) } returns
            PlanningCenterClient.PersonOutcome.NetworkError

        val recorder = run()

        assertEquals(listOf("access-1", "refresh-1", 123456789L, ""), recorder.connected)
    }

    @Test
    fun `invalid client credentials surface their own message`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Success("auth-code")
        coEvery { PlanningCenterClient.exchangeCodeForToken(any(), any(), any(), any(), any()) } returns
            PlanningCenterClient.TokenOutcome.InvalidCredentials

        val recorder = run()

        assertEquals("Invalid client ID or secret", recorder.error)
        assertNull(recorder.connected)
    }

    @Test
    fun `a network error during token exchange surfaces its own message`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Success("auth-code")
        coEvery { PlanningCenterClient.exchangeCodeForToken(any(), any(), any(), any(), any()) } returns
            PlanningCenterClient.TokenOutcome.NetworkError

        val recorder = run()

        assertEquals("Network error — check your connection", recorder.error)
    }

    @Test
    fun `an unspecified token failure surfaces a generic message`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Success("auth-code")
        coEvery { PlanningCenterClient.exchangeCodeForToken(any(), any(), any(), any(), any()) } returns
            PlanningCenterClient.TokenOutcome.Failure

        val recorder = run()

        assertEquals("Connection failed", recorder.error)
    }

    @Test
    fun `a callback error surfaces the server's own message`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Error("access_denied")

        val recorder = run()

        assertEquals("access_denied", recorder.error)
        assertNull(recorder.connected)
    }

    @Test
    fun `a callback timeout surfaces a timeout message`() {
        coEvery { PlanningCenterAuthServer.awaitAuthorizationCode(any()) } returns
            PlanningCenterAuthServer.CallbackResult.Timeout

        val recorder = run()

        assertEquals("Timed out waiting for browser sign-in", recorder.error)
    }

    private companion object {
        /** The OAuth client the host app is registered as -- passed in, never read from a build file. */
        const val CLIENT_ID = "host-client-id"
        const val CLIENT_SECRET = "host-client-secret"
    }
}
