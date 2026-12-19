package org.churchpresenter.app.churchpresenter

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.SplashScreen
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.delay
import org.churchpresenter.icons.generated.resources.ic_app_icon
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.app_name
import org.churchpresenter.strings.generated.resources.loading
import org.churchpresenter.strings.generated.resources.splash_message_batteries
import org.churchpresenter.strings.generated.resources.splash_message_bulletins
import org.churchpresenter.strings.generated.resources.splash_message_cables
import org.churchpresenter.strings.generated.resources.splash_message_capo
import org.churchpresenter.strings.generated.resources.splash_message_chairs
import org.churchpresenter.strings.generated.resources.splash_message_choir
import org.churchpresenter.strings.generated.resources.splash_message_coffee
import org.churchpresenter.strings.generated.resources.splash_message_doors
import org.churchpresenter.strings.generated.resources.splash_message_guitars
import org.churchpresenter.strings.generated.resources.splash_message_harmonies
import org.churchpresenter.strings.generated.resources.splash_message_latecomers
import org.churchpresenter.strings.generated.resources.splash_message_microphone
import org.churchpresenter.strings.generated.resources.splash_message_name_tags
import org.churchpresenter.strings.generated.resources.splash_message_organ
import org.churchpresenter.strings.generated.resources.splash_message_pews
import org.churchpresenter.strings.generated.resources.splash_message_plants
import org.churchpresenter.strings.generated.resources.splash_message_projector
import org.churchpresenter.strings.generated.resources.splash_message_seat
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes
import org.churchpresenter.theme.DefaultAppShapes
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12

// The splash looks the same whatever the theme: the launcher shows a picture of it
// (appResources/common/splash.png) before any setting has been read, and this takes its place.
internal const val SPLASH_WIDTH = 440
internal const val SPLASH_HEIGHT = 140

private val CARD_TOP_LEFT = Color(0xE12F4170)
private val CARD_BOTTOM_RIGHT = Color(0xC8161E3E)
private val CARD_EDGE = Color(0x32FFFFFF)
private val NAME_COLOR = Color.White
private val MESSAGE_COLOR = Color(0xCDFFFFFF)
private val CARD_SHAPE = DefaultAppShapes.l

private const val MESSAGE_MS = 3_000L

/** What the splash says in English while it loads; other languages say "Loading". */
internal val SPLASH_MESSAGES: List<StringResource> = listOf(
    Res.string.splash_message_organ,
    Res.string.splash_message_guitars,
    Res.string.splash_message_coffee,
    Res.string.splash_message_pews,
    Res.string.splash_message_choir,
    Res.string.splash_message_microphone,
    Res.string.splash_message_seat,
    Res.string.splash_message_chairs,
    Res.string.splash_message_cables,
    Res.string.splash_message_latecomers,
    Res.string.splash_message_doors,
    Res.string.splash_message_harmonies,
    Res.string.splash_message_bulletins,
    Res.string.splash_message_batteries,
    Res.string.splash_message_projector,
    Res.string.splash_message_capo,
    Res.string.splash_message_name_tags,
    Res.string.splash_message_plants,
)

/** Where the launcher's splash is on screen, or null when there is none or it has already gone. */
internal fun launchSplashBounds(): Rectangle? = runCatching { SplashScreen.getSplashScreen()?.bounds }.getOrNull()

/**
 * The display scale (1.5 at Windows' 150%). The launcher's bounds are physical pixels and a window
 * is placed and sized in dp, so both are divided by this to land on the same pixels.
 */
internal fun displayScale(): Float = runCatching {
    GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
        .defaultTransform.scaleX.toFloat()
}.getOrNull()?.takeIf { it > 0f } ?: 1f

/** Exactly over the launcher's splash, [over]; the middle of the screen when there was none. */
internal fun splashPosition(over: Rectangle?, scale: Float = 1f): WindowPosition =
    if (over == null) {
        WindowPosition(Alignment.Center)
    } else {
        WindowPosition((over.x / scale).dp, (over.y / scale).dp)
    }

/**
 * The window shown while the app loads, before the real one can be built. It takes the launcher's
 * place: the launcher centres on the whole screen and a window on the part clear of the menu bar
 * and Dock, so centring it again would make the splash jump.
 */
@Composable
internal fun SplashWindow(over: Rectangle?) {
    // Over the launcher's picture it is that picture's size in pixels; alone it is the card's own size.
    val scale = if (over == null) 1f else displayScale()
    Window(
        onCloseRequest = {},
        title = stringResource(Res.string.app_name),
        icon = painterResource(IconRes.drawable.ic_app_icon),
        state = rememberWindowState(
            width = (SPLASH_WIDTH / scale).dp,
            height = (SPLASH_HEIGHT / scale).dp,
            position = splashPosition(over, scale)
        ),
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true
    ) {
        // Drawn at the launcher picture's size too: the card is laid out in dp, so undo the scale.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density / scale, density.fontScale)) {
            SplashContent()
        }
    }
}

/** The card with its message changing every few seconds. */
@Composable
internal fun SplashContent(
    language: String = Locale.getDefault().language,
    firstMessage: Int = remember { Random.nextInt(SPLASH_MESSAGES.size) },
) {
    var shown by remember { mutableStateOf(firstMessage) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MESSAGE_MS)
            shown++
        }
    }
    val cycle by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(DOT_CYCLE_MS, easing = LinearEasing)),
    )
    SplashCard(
        dotsAtMs = { (cycle * DOT_CYCLE_MS).toLong() },
        message = if (language == Locale.ENGLISH.language) {
            stringResource(SPLASH_MESSAGES[shown % SPLASH_MESSAGES.size]) + "…"
        } else {
            stringResource(Res.string.loading)
        },
    )
}

/**
 * The splash itself. With a blank [message] and no dots it is what the launcher's picture shows;
 * [dotsAtMs] is how far into their animation the dots are.
 */
@Composable
internal fun SplashCard(message: String, dotsAtMs: (() -> Long)? = null) {
    Box(Modifier.size(SPLASH_WIDTH.dp, SPLASH_HEIGHT.dp)) {
        Box(
            Modifier
                .padding(horizontal = spacing10, vertical = spacing12)
                .size(420.dp, 116.dp)
                .clip(CARD_SHAPE)
                .background(Brush.linearGradient(listOf(CARD_TOP_LEFT, CARD_BOTTOM_RIGHT), Offset.Zero))
                .border(1.dp, CARD_EDGE, CARD_SHAPE)
        ) {
            Image(
                painter = painterResource(IconRes.drawable.ic_app_icon),
                contentDescription = null,
                modifier = Modifier.offset(24.dp, 18.dp).size(80.dp)
            )
            Text(
                text = stringResource(Res.string.app_name),
                color = NAME_COLOR,
                fontSize = 25.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.offset(124.dp, 26.dp)
            )
            Text(
                text = message,
                color = MESSAGE_COLOR,
                fontSize = AppTheme.typography.caption.fontSize,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(124.dp, 63.dp).width(280.dp)
            )
        }
        // Placed from the splash's corner, as the launcher's are, so they do not move at the handover.
        if (dotsAtMs != null) Canvas(Modifier.size(SPLASH_WIDTH.dp, SPLASH_HEIGHT.dp)) {
            val at = dotsAtMs()
            repeat(DOT_COUNT) { index ->
                drawCircle(
                    color = Color(DOT_RGB).copy(alpha = dotAlpha(at, index)),
                    radius = DOT_RADIUS.dp.toPx(),
                    center = Offset((FIRST_DOT_X + DOT_SPACING * index).dp.toPx(), DOT_Y.dp.toPx()),
                )
            }
        }
    }
}
