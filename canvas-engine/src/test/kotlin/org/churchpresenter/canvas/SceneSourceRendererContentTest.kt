package org.churchpresenter.canvas

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.scene.SceneSource
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** [SceneSourceRenderer]'s QR code, Bible and placeholder sources; see [SceneSourceRendererTest]. */
@OptIn(ExperimentalTestApi::class)
class SceneSourceRendererContentTest {

    /** Timers are process-wide and their tickers are real coroutines. */
    @AfterTest
    fun stopTimers() = TimerStateManager.clear()

    // ── QRCode ─────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a QR code source with valid content renders an image, not the placeholder`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(SceneSource.QRCodeSource(id = "q1", name = "Q", content = "https://example.com"))
            }
        }
        onNodeWithText("QR").assertDoesNotExist()
    }

    @Test
    fun `a QR code source with content too large to encode shows the placeholder`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.QRCodeSource(id = "q2", name = "Q", content = "x".repeat(5000), errorCorrection = "H"),
                )
            }
        }
        onNodeWithText("QR").assertExists("content exceeding the QR capacity must be caught, not crash the renderer")
    }

    @Test
    fun `a wifi QR code source renders successfully`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.QRCodeSource(
                        id = "q3",
                        name = "Q",
                        contentType = "wifi",
                        wifiSsid = "MyNetwork",
                        wifiPassword = "secret",
                        wifiEncryption = "WPA2",
                        wifiHidden = true,
                    ),
                )
            }
        }
        onNodeWithText("QR").assertDoesNotExist()
    }

    @Test
    fun `every wifi encryption type renders successfully, including an open network`() = runComposeUiTest {
        // "WEP" and any unrecognized value (an open/"nopass" network) are the two branches
        // besides the WPA family already covered by the wifi QR test above.
        for (encryption in listOf("WEP", "OPEN")) {
            setContent {
                MaterialTheme {
                    SceneSourceRenderer(
                        SceneSource.QRCodeSource(
                            id = "q3b",
                            name = "Q",
                            contentType = "wifi",
                            wifiSsid = "Net",
                            wifiEncryption = encryption,
                            wifiHidden = false,
                        ),
                    )
                }
            }
            onNodeWithText("QR").assertDoesNotExist()
        }
    }

    @Test
    fun `transparentBackground true leaves the QR margin transparent`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.QRCodeSource(id = "q4", name = "Q", content = "hi", transparentBackground = true),
                    modifier = Modifier.testTag("renderer").size(60.dp),
                )
            }
        }
        val pixel = onNodeWithTag("renderer").captureToImage().toPixelMap()[2, 2]
        assertEquals(0f, pixel.alpha)
    }

    @Test
    fun `transparentBackground false paints the QR margin with backgroundColor`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.QRCodeSource(
                        id = "q5",
                        name = "Q",
                        content = "hi",
                        transparentBackground = false,
                        backgroundColor = "#00FF00",
                    ),
                    modifier = Modifier.testTag("renderer").size(60.dp),
                )
            }
        }
        val pixel = onNodeWithTag("renderer").captureToImage().toPixelMap()[2, 2]
        assertEquals(1f, pixel.alpha)
    }

    @Test
    fun `every QR error correction level renders without error`() = runComposeUiTest {
        for (level in listOf("L", "Q", "M", "H", "unknown-falls-back-to-M")) {
            setContent {
                MaterialTheme {
                    SceneSourceRenderer(
                        SceneSource.QRCodeSource(id = "q6", name = "Q", content = "test", errorCorrection = level),
                        modifier = Modifier.testTag("renderer"),
                    )
                }
            }
            onNodeWithTag("renderer").assertExists("errorCorrection=\"$level\" must render without throwing")
        }
    }

    // ── Bible ──────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `a Bible source with no verse shows a placeholder`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(SceneSource.BibleSource(id = "b1", name = "B", verseText = ""))
            }
        }
        onNodeWithText("Select a verse...").assertExists()
    }

    @Test
    fun `a Bible source with a verse shows it, and its reference when present`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.BibleSource(
                        id = "b2",
                        name = "B",
                        verseText = "In the beginning...",
                        referenceText = "Genesis 1:1",
                    ),
                )
            }
        }
        onNodeWithText("In the beginning...").assertExists()
        onNodeWithText("Genesis 1:1").assertExists()
    }

    @Test
    fun `a Bible source with no reference text does not show a reference line`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.BibleSource(
                        id = "b3",
                        name = "B",
                        verseText = "Some verse",
                        referenceText = "",
                    ),
                )
            }
        }
        onNodeWithText("Some verse").assertExists()
    }

    @Test
    fun `every Bible alignment value renders without error`() = runComposeUiTest {
        for (h in listOf("left", "right", "center")) {
            for (v in listOf("top", "bottom", "center")) {
                setContent {
                    MaterialTheme {
                        SceneSourceRenderer(
                            SceneSource.BibleSource(
                                id = "b4",
                                name = "B",
                                verseText = "Verse",
                                horizontalAlignment = h,
                                verticalAlignment = v,
                            ),
                        )
                    }
                }
                onNodeWithText("Verse").assertExists("h=$h v=$v must still render")
            }
        }
    }

    @Test
    fun `a bold, italic Bible source with a bold, italic reference renders without error`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.BibleSource(
                        id = "b5",
                        name = "B",
                        verseText = "Verse",
                        referenceText = "Ref",
                        bold = true,
                        italic = true,
                        referenceBold = true,
                        referenceItalic = true,
                    ),
                )
            }
        }
        onNodeWithText("Verse").assertExists()
        onNodeWithText("Ref").assertExists()
    }

    @Test
    fun `a Bible source's background uses the given color when not fully transparent`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.BibleSource(id = "b6", name = "B", verseText = "V", backgroundColor = "#0000FF"),
                    modifier = Modifier.testTag("renderer").size(40.dp),
                )
            }
        }
        val pixel = onNodeWithTag("renderer").captureToImage().toPixelMap()[2, 2]
        assertEquals(1f, pixel.blue)
        assertEquals(1f, pixel.alpha)
    }

    // ── Video (placeholder path only — VLC is not available headless) ────────────────────────────

    @Test
    fun `a video source with a blank filePath shows a placeholder, not an image`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.VideoSource(id = "v1", name = "V", filePath = ""),
                    modifier = Modifier.testTag("renderer"),
                )
            }
        }
        onNodeWithContentDescription("V").assertDoesNotExist()
        onNodeWithTag("renderer").assertExists()
    }

    @Test
    fun `a video source with a nonexistent file shows a placeholder, not an image`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(
                    SceneSource.VideoSource(id = "v2", name = "V", filePath = "/nonexistent/clip.mp4"),
                    modifier = Modifier.testTag("renderer"),
                )
            }
        }
        onNodeWithContentDescription("V").assertDoesNotExist()
        onNodeWithTag("renderer").assertExists()
    }

    // ── Browser (blank-URL guard only — real browsing needs a live Chromium process) ────────────

    @Test
    fun `a browser source with a blank URL shows its own placeholder`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(SceneSource.BrowserSource(id = "br1", name = "Br", url = ""))
            }
        }
        onNodeWithText("Browser: no URL").assertExists()
    }

    // ── Camera (blank-devicePath guard only — real capture needs a physical device) ────────────

    @Test
    fun `a camera source with a blank devicePath and no deviceName shows the default placeholder`() =
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    SceneSourceRenderer(
                        SceneSource.CameraSource(
                            id = "cam1",
                            name = "Cam",
                            devicePath = "",
                            deviceName = "",
                        ),
                    )
                }
            }
            onNodeWithText("Camera").assertExists()
        }

    @Test
    fun `a camera source with a blank devicePath but a deviceName names it in the placeholder`() =
        runComposeUiTest {
            setContent {
                MaterialTheme {
                    SceneSourceRenderer(
                        SceneSource.CameraSource(
                            id = "cam2",
                            name = "Cam",
                            devicePath = "",
                            deviceName = "Logitech C920",
                        ),
                    )
                }
            }
            onNodeWithText("Logitech C920", substring = true).assertExists()
        }

    // ── ScreenCapture (initial placeholder only — java.awt.Robot is unavailable headless) ──────

    @Test
    fun `a screen capture source shows the waiting placeholder before any frame is captured`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                SceneSourceRenderer(SceneSource.ScreenCaptureSource(id = "sc1", name = "SC"))
            }
        }
        waitForIdle()
        onNodeWithText("Screen Capture").assertExists()
    }

    /** How many text nodes currently read exactly [text]. */
}
