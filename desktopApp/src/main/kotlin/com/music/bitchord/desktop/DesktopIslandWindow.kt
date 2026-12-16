package com.music.bitchord.desktop

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.music.bitchord.ui.theme.BcMotion
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import java.awt.Dimension
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.Window as AwtWindow
import javax.swing.SwingUtilities
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Windows' click-through for the capsule's window.
 *
 * `WS_EX_TRANSPARENT` (with `WS_EX_LAYERED`, its usual companion on a transparent window) is what
 * makes the system's hit test skip a window entirely, so a click lands on whatever is underneath.
 * With the flag on, the capsule receives no mouse input at all — no menu, no transport — which is
 * exactly what the toggle promises, and the way back is the toolbar's island button or Settings,
 * neither of which lives under the capsule.
 *
 * JNA's own User32 mapping is used rather than a new export in `bitchord_window.dll`: the frame
 * bridge installs on the main window and would need a second lookup for the island, while this is
 * one window whose handle the caller already holds. Linux has no equivalent here — its window
 * manager owns input shape, and the toggle is simply not offered there.
 */
internal object DesktopIslandClickThrough {

    suspend fun apply(window: AwtWindow, enabled: Boolean) {
        if (!DesktopPlatform.isWindows) return
        repeat(APPLY_ATTEMPTS) { attempt ->
            val done = runCatching {
                val handle = Native.getComponentPointer(window) ?: return@runCatching false
                val user32 = User32.INSTANCE
                val hwnd = HWND(handle)
                val style = user32.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE)
                val wanted = if (enabled) {
                    style or WinUser.WS_EX_TRANSPARENT or WinUser.WS_EX_LAYERED
                } else {
                    style and WinUser.WS_EX_TRANSPARENT.inv()
                }
                if (wanted != style) user32.SetWindowLong(hwnd, WinUser.GWL_EXSTYLE, wanted)
                true
            }.getOrElse {
                DesktopTrackLog.log("island click-through failed: ${it.message}")
                true
            }
            if (done) return
            // The AWT peer does not exist the instant the composable enters composition; give it
            // a moment rather than dropping the toggle the user just switched.
            delay(APPLY_RETRY_MILLIS)
        }
        DesktopTrackLog.log("island click-through: no native handle for the capsule's window")
    }

    private const val APPLY_ATTEMPTS = 20
    private const val APPLY_RETRY_MILLIS = 100L
}

/**
 * Whether the island window is on screen.
 *
 * It remains a single pixel until playback has actually started in this session: opening the app
 * must not place a capsule over the display with a song restored from the last run. The first play
 * latches it on screen; after that, only the explicit "hide while paused" preference takes it away.
 */
internal fun islandWindowVisible(
    hideWhenPaused: Boolean,
    isPlaying: Boolean,
    playbackStarted: Boolean,
): Boolean = playbackStarted && (!hideWhenPaused || isPlaying)

/**
 * Whether the capsule is showing its open face.
 *
 * Three things open it: the pointer on the glass, the context menu, and a scrub already in
 * progress. Playing a song is not one of them — the island stays a wide, readable pill while the
 * song runs and grows only when it is reached for.
 *
 * Click-through outranks all of it: a capsule that hands its clicks to the window below cannot be
 * a control surface, however far it has grown. Tucked outranks it too: the tab at the top edge is
 * a handle to restore from, and opening under a resting pointer would undo the tuck at once.
 */
internal fun islandWantsExpanded(
    clickThrough: Boolean,
    hovered: Boolean,
    menuOpen: Boolean,
    seeking: Boolean,
    tucked: Boolean = false,
): Boolean = !clickThrough && !tucked && (hovered || menuOpen || seeking)

/**
 * Whether the open face carries the transport and the scrub bar, or only the cover and the lyric.
 *
 * The cover and the lyric are there whenever the face is open. Buttons that sit over the window
 * underneath come out only when the pointer is on the glass, when the menu is up, or while a press
 * is being dragged along the bar — the same reasons the capsule opens at all.
 */
internal fun islandShowsControls(
    hovered: Boolean,
    menuOpen: Boolean,
    seeking: Boolean,
): Boolean = hovered || menuOpen || seeking

/**
 * The island: a frameless window that stays on screen and changes shape.
 *
 * It used to be drawn inside the main window, which made "hide the app" and "keep the island" the
 * same request: hiding the window took the capsule with it. A Dynamic Island that disappears when
 * the app does is just a widget; the point of one is that it stays on screen over everything else
 * while the app itself is out of the way. So it is a separate, undecorated, transparent,
 * always-on-top window that the main window's visibility has no say over.
 *
 * And it does not go away when the app comes forward either. That is the other half of "stuck to
 * the screen": the capsule rests at the top centre of the display, over whatever is in front of
 * it, and opens when the pointer lands on it. It is a readout you glance at, not a window you
 * work in — it never takes the focus, and it never appears in the taskbar or in Alt-Tab.
 *
 * It is not a window you move either. It belongs to the screen the way the notch belongs to the
 * phone, so there is no dragging, no place to put it and no way to lose it off the edge of the
 * display.
 *
 * When the island is switched off, nothing is composed at all — the window is not merely hidden
 * but absent, so an off island costs no AWT peer, no Compose composition and no state collection.
 * Turning it back on builds a fresh window, which is also why the click-through style is applied
 * per-window rather than once.
 */
@Composable
internal fun DesktopIslandWindow() {
    val enabled by DesktopDynamicIslandSettings.enabled.collectAsState()
    // An off island is no island: no window, no composition, nothing to weigh the process down.
    if (!enabled) return

    val hideWhenPaused by DesktopDynamicIslandSettings.hideWhenPaused.collectAsState()
    val clickThrough by DesktopDynamicIslandSettings.clickThrough.collectAsState()
    val collapsedWidth by DesktopDynamicIslandSettings.collapsedWidth.collectAsState()
    val glassAlpha by DesktopDynamicIslandSettings.glassAlpha.collectAsState()
    val tucked by DesktopDynamicIslandSettings.tucked.collectAsState()

    val song by DesktopIslandState.currentSong.collectAsState()
    val isPlaying by DesktopIslandState.isPlaying.collectAsState()
    val lines by DesktopIslandState.lyricsLines.collectAsState()
    val romanizedLines by DesktopIslandState.romanizedLines.collectAsState()
    val repeatMode by DesktopIslandState.repeatMode.collectAsState()

    var menuOpen by remember { mutableStateOf(false) }
    // True while the pointer is down on the scrub bar, so the same drag scrubs the song.
    var seeking by remember { mutableStateOf(false) }

    // The island is born hidden. The first play latches it on screen; pausing alone does not undo
    // that, which is why this is a latch rather than a read of `isPlaying`.
    var playbackStarted by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) playbackStarted = true
    }

    /**
     * Whether the pointer is on the capsule.
     *
     * Not the platform's own answer. The window is resized on every frame of the morph, and a
     * window that moves under a stationary pointer has its enter and leave events delivered
     * whenever the system's hit test changes its mind — which, on a growing window sitting over
     * another one, it did: the pointer stayed on the glass and the island kept losing the hover,
     * so it opened and shut again and again while the mouse sat still.
     *
     * The pointer's place on the screen is read directly instead, and compared with the glass's
     * own rectangle. That cannot flicker: the same question gets the same answer until either
     * the glass or the pointer really has moved.
     */
    val hovered = remember { mutableStateOf(false) }

    /**
     * How far the capsule has grown, from 0 (the resting pill) to 1 (the full face).
     *
     * One number drives everything: the window's own bounds and the drawing inside it. That is
     * what makes the morph seamless — before, the window snapped to the new size while the
     * capsule animated inside it, so for a third of a second the glass was either clipped or
     * floating in a box of empty space.
     */
    val expansion = remember { mutableFloatStateOf(0f) }
    // The island is a readout: a wide pill with the cover and the lyric, not a control surface
    // until the pointer comes to it (or a menu or scrub is under way).
    val wantExpanded = islandWantsExpanded(
        clickThrough = clickThrough,
        hovered = hovered.value,
        menuOpen = menuOpen,
        seeking = seeking,
        tucked = tucked,
    )
    LaunchedEffect(wantExpanded) {
        animate(
            initialValue = expansion.floatValue,
            targetValue = if (wantExpanded) 1f else 0f,
            animationSpec = BcMotion.islandSpring(),
        ) { value, _ -> expansion.floatValue = value }
    }

    /** How far the capsule has shrunk into its top-edge tab, 0 at rest and 1 tucked. */
    val tuck = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tucked) {
        animate(
            initialValue = tuck.floatValue,
            targetValue = if (tucked) 1f else 0f,
            animationSpec = BcMotion.islandSpring(),
        ) { value, _ -> tuck.floatValue = value }
    }

    // A fresh app keeps the island at one pixel until a song actually plays. After that, only the
    // explicit "hide while paused" preference takes it off screen.
    val showing = islandWindowVisible(hideWhenPaused, isPlaying, playbackStarted)

    /**
     * The window's state.
     *
     * It never changes. Compose applies a window's own state when the window is created, and
     * applying it again on every frame of the morph had the window resizing to two different
     * sizes in turn — the glass juddered between them. AWT is the only thing that moves the
     * bounds; see below.
     */
    val state = rememberWindowState(
        size = DpSize(1.dp, 1.dp),
        position = WindowPosition.Aligned(androidx.compose.ui.Alignment.TopCenter),
    )

    Window(
        // A close request is not a request to turn the feature off. Several Windows gestures can
        // deliver WM_CLOSE to a frameless, non-focusable, always-on-top window — the capsule is
        // dismissed when an app underneath is closed or the desktop switches — and persisting
        // enabled = false there made the island vanish with no capsule left to press. The
        // deliberate off switches (menu, tray, toolbar, Settings, Ctrl+Alt+D) all go through
        // setEnabled() themselves; this window's close is a no-op on purpose.
        onCloseRequest = { DesktopTrackLog.log("island close request ignored; island stays on") },
        /**
         * The window is always on screen, even with nothing to show.
         *
         * A window that has never been shown has no size of its own yet, and Compose gives it
         * one when it is created — with the screen's scaling factor missing, so the capsule was
         * laid out at one size and drawn at another, a fifth apart. Bringing the window up once,
         * empty, settles that: it is on the display, it knows how big a pixel is, and it stays
         * that way for the rest of the session.
         *
         * An empty island is a window one pixel across, so it neither shows nor catches a click.
         */
        visible = true,
        title = "Lirika Island",
        undecorated = true,
        transparent = true,
        resizable = false,
        // Over other applications, which is the whole reason this is a window of its own.
        alwaysOnTop = true,
        // A readout, not a workspace: it must not steal focus from whatever is being typed into.
        focusable = false,
        state = state,
    ) {
        /**
         * The window's own density — the factor that turns the dp everything here is written in
         * into the pixels that are actually drawn.
         *
         * It is read from inside the window rather than from the screen, because this window is
         * created before it is on screen and picks its density up as it is realised. The two
         * agree once the capsule is up; in the moment before, the capsule is smaller than it will
         * be, but it is still in the right place.
         */
        val density = LocalDensity.current.density
        val work = remember(density) { workAreaInDp(density) }

        LaunchedEffect(window) {
            // Out of the taskbar and out of Alt-Tab, the way a system overlay behaves.
            runCatching { window.type = java.awt.Window.Type.UTILITY }
            window.background = java.awt.Color(0, 0, 0, 0)
            window.contentPane.background = java.awt.Color(0, 0, 0, 0)
            (window.contentPane as? javax.swing.JComponent)?.isOpaque = false
            window.rootPane.isOpaque = false
            // A transparent AWT window still paints its own shadow and border on some Windows
            // builds, which shows as a grey rectangle around the capsule.
            runCatching { window.minimumSize = Dimension(1, 1) }
        }

        /**
         * Where the pointer is, and whether it is on the glass.
         *
         * The glass *is* the window now — there is no shadow slack around it — so the island opens
         * only when the pointer is on the capsule itself. Polling also stops while paused or in
         * click-through mode, neither of which can expand the island; that saves a 25 Hz AWT call
         * whenever the capsule is just sitting there.
         */
        LaunchedEffect(window, density, isPlaying, clickThrough) {
            while (true) {
                if (clickThrough) {
                    hovered.value = false
                    delay(POINTER_POLL_MS)
                    continue
                }
                val pointer = runCatching { java.awt.MouseInfo.getPointerInfo().location }.getOrNull()
                // The latch strip below the capsule is outside the glass: hovering it must not
                // open the big face, or the latch would vanish under the expansion before a click.
                val latchPx = (ISLAND_LATCH_HEIGHT * density).roundToInt()
                val capsuleHeightPx = if (tuck.floatValue >= 0.5f) window.height
                    else (window.height - latchPx).coerceAtLeast(0)
                val onGlass = pointer != null &&
                    pointer.x >= window.x && pointer.x < window.x + window.width &&
                    pointer.y >= window.y && pointer.y < window.y + capsuleHeightPx
                hovered.value = onGlass
                delay(POINTER_POLL_MS)
            }
        }

        // Keyed on the window too: an island switched off and back on gets a fresh window, whose
        // style has to be set again if click-through is still asked for.
        LaunchedEffect(window, clickThrough) {
            DesktopIslandClickThrough.apply(window, clickThrough)
        }

        /**
         * The bounds the capsule has asked the window to take, so a resize from anywhere else can
         * be told apart from the capsule's own and put back. Plain state rather than Compose state:
         * this is bookkeeping for the window layer, not something the drawing reads.
         */
        val wantedBounds = remember { IslandWantedBounds() }

        // A local function rather than a copy of the arithmetic in each effect: the resting pass
        // and the morph pass must agree to the pixel, or one would "correct" the other.
        fun applyBounds(grown: Float, tuckedFraction: Float) {
            val wanted = if (!showing) {
                // Nothing to show: the window shrinks to a single pixel, so it neither shows
                // nor stands between the pointer and whatever is underneath.
                Rectangle(0, 0, 1, 1)
            } else {
                val pill = islandCollapsedWidth(collapsedWidth)
                val baseWidth = pill + (islandExpandedWidth(pill) - pill) * grown
                val baseHeight = ISLAND_COLLAPSED_HEIGHT +
                    (ISLAND_EXPANDED_HEIGHT - ISLAND_COLLAPSED_HEIGHT) * grown
                // Tucking lerps whatever face is showing down to the tab at the top edge; the
                // latch strip below the capsule rides along until the tuck takes over.
                val width = baseWidth + (ISLAND_TAB_WIDTH - baseWidth) * tuckedFraction
                val capsuleHeight = baseHeight + (ISLAND_TAB_HEIGHT - baseHeight) * tuckedFraction
                val height = capsuleHeight + ISLAND_LATCH_HEIGHT * (1f - tuckedFraction)
                val placed = work?.let { islandPlacedRect(it, width, height) }
                val x = (placed?.left ?: 0f) * density
                val y = (placed?.top ?: 0f) * density
                val w = width * density
                val h = height * density
                Rectangle(
                    x.roundToInt(),
                    y.roundToInt(),
                    w.roundToInt(),
                    h.roundToInt(),
                )
            }
            wantedBounds.value = wanted
            if (window.bounds != wanted) window.bounds = wanted
        }

        /**
         * The window follows the morph.
         *
         * Every frame the capsule's size changes, the window that holds it is told its new size
         * and its new place on the screen. The two therefore move as one thing: the glass is
         * never clipped by a frame that has not caught up, and never floats in a box of empty
         * space that would swallow the clicks meant for whatever is underneath.
         *
         * AWT is the only thing that touches the bounds. Compose re-applies a window's own size
         * whenever the window's state changes, and it applies it with a different density than
         * the one the capsule is drawn at — so the two took turns resizing the window to
         * different sizes, and the window juddered between them on every frame of the morph.
         * Leaving the window's state alone keeps one writer and one size.
         */
        LaunchedEffect(window, collapsedWidth, density, showing) {
            snapshotFlow { expansion.floatValue to tuck.floatValue }.collect { (grown, tuckedFraction) ->
                applyBounds(grown, tuckedFraction)
            }
        }

        /**
         * Put the resting capsule on screen before anything moves.
         *
         * The remembered window state is a single-pixel square at the top centre, and Compose
         * applies it as the window is first shown — sometimes *after* the collector above has
         * already written the capsule's real bounds. While nothing is playing the expansion never
         * changes again, so no later frame corrected it: the island stayed a 1×1 point that the
         * pointer could not find and hover, which read as the island having disappeared. Re-assert
         * the bounds on the next frame, once that first application has gone through.
         */
        LaunchedEffect(window, collapsedWidth, density, showing) {
            withFrameNanos { }
            applyBounds(expansion.floatValue, tuck.floatValue)
        }

        /**
         * Keep the bounds the capsule chose.
         *
         * Belt and braces for the startup race above: whenever the window ends up at a size the
         * capsule did not ask for, put it back after the current dispatch finishes. This is also
         * what stops a stray window-manager resize from silently shrinking the island away again,
         * since the capsule is not a window anyone is meant to resize.
         */
        DisposableEffect(window) {
            val guard = object : ComponentAdapter() {
                override fun componentResized(event: ComponentEvent) {
                    val wanted = wantedBounds.value ?: return
                    if (window.bounds != wanted) {
                        SwingUtilities.invokeLater {
                            val latest = wantedBounds.value ?: return@invokeLater
                            if (window.bounds != latest) {
                                DesktopTrackLog.log(
                                    "island window was ${window.width}x${window.height}, " +
                                        "restored ${latest.width}x${latest.height}",
                                )
                                window.bounds = latest
                            }
                        }
                    }
                }
            }
            window.addComponentListener(guard)
            onDispose { window.removeComponentListener(guard) }
        }

        Column(Modifier.fillMaxSize()) {
          Box(
            Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
          ) {
            if (tuck.floatValue >= 0.5f) {
                IslandTab(
                    onClick = { DesktopDynamicIslandSettings.setTucked(false) },
                    glassAlpha = glassAlpha,
                )
            } else Box(
                Modifier
                    .islandLeftClickMenu { menuOpen = true },
            ) {
                DesktopIslandCard(
                        song = song,
                        lines = lines,
                        romanizedLines = romanizedLines,
                        positionMs = { DesktopIslandState.currentPositionMs.value },
                        durationMs = { DesktopIslandState.durationMs.value },
                        isPlaying = isPlaying,
                        repeatMode = repeatMode,
                        hovered = hovered.value,
                        collapsedWidth = collapsedWidth,
                        glassAlpha = glassAlpha,
                        controlsVisible = islandShowsControls(hovered.value, menuOpen, seeking),
                        expansion = expansion.floatValue,
                        interactive = true,
                        onPlayPause = { DesktopIslandState.onPlayPause?.invoke() },
                        onNext = { DesktopIslandState.onNext?.invoke() },
                        onPrevious = { DesktopIslandState.onPrevious?.invoke() },
                        onToggleRepeat = { DesktopIslandState.onToggleRepeat?.invoke() },
                        // Click-through hands every press to the window underneath, so a scrub bar
                        // there would only take space and promise something it cannot do.
                        onSeek = if (clickThrough) null else DesktopIslandState.onSeek,
                        onSeekStarted = { seeking = true },
                        onSeekFinished = { seeking = false },
                        menu = {
                            DynamicIslandMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false })
                        },
                    )
            }
          }
          // The latch hangs below the capsule, outside its box but joined to it: same glass,
          // chevron down. Hovering it does not open the big face (see the pointer poll), so the
          // click always lands here instead of on a face that swapped under the pointer.
          if (tuck.floatValue < 0.5f && !clickThrough) {
              Box(
                  Modifier.fillMaxWidth().height(ISLAND_LATCH_HEIGHT.dp),
                  contentAlignment = Alignment.TopCenter,
              ) {
                  Box(
                      Modifier
                          .size(width = 44.dp, height = ISLAND_LATCH_HEIGHT.dp)
                          .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                          .background(
                              (if (hovered.value) Color(0xFF23232B) else Color(0xFF17171E))
                                  .copy(alpha = glassAlpha),
                          )
                          .clickable { DesktopDynamicIslandSettings.setTucked(true) }
                          .pointerHoverIcon(PointerIcon.Hand),
                      contentAlignment = Alignment.Center,
                  ) {
                      Icon(
                          Icons.Rounded.KeyboardArrowDown,
                          contentDescription = "Hide island",
                          tint = Color.White.copy(alpha = 0.75f),
                          modifier = Modifier.size(12.dp),
                      )
                  }
              }
          }
        }
    }
}

/**
 * The tucked island: a small tab hanging from the top edge, nothing more. Flat on top where it
 * meets the screen, rounded below, one chevron to say "the capsule is still here". Clicking it
 * brings the capsule back with the same spring that tucked it.
 */
@Composable
private fun IslandTab(onClick: () -> Unit, glassAlpha: Float) {
    val shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color(0xFF17171E).copy(alpha = glassAlpha))
            .border(1.dp, Color.White.copy(alpha = 0.24f), shape)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Show island",
            tint = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(16.dp),
        )
    }
}

/** The last bounds the capsule asked for, in device pixels. */
private class IslandWantedBounds {
    var value: Rectangle? = null
}

/**
 * A screen's work area, in device pixels.
 *
 * The island's own window is not the main window, so it cannot borrow the main window's idea of
 * a screen: this is the display the capsule is actually resting on.
 */
private class IslandScreenPixels(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

private fun screenArea(config: GraphicsConfiguration): IslandScreenPixels {
    val bounds = config.bounds
    val insets = runCatching { Toolkit.getDefaultToolkit().getScreenInsets(config) }.getOrNull()
    return IslandScreenPixels(
        left = bounds.x + (insets?.left ?: 0),
        top = bounds.y + (insets?.top ?: 0),
        right = bounds.x + bounds.width - (insets?.right ?: 0),
        bottom = bounds.y + bounds.height - (insets?.bottom ?: 0),
    )
}

private fun defaultScreenArea(): IslandScreenPixels? = runCatching {
    screenArea(GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration)
}.getOrNull()

/**
 * The work area of the display the capsule rests on, in the window's own dp.
 *
 * The divisor is the island window's density, not the screen's: that is the factor Compose will
 * use to turn the dp it is given into the pixels it draws, so dividing by it here is what keeps
 * the capsule the same physical size as everything else and the same distance from the screen's
 * edges. The two are the same on an unscaled display and differ by exactly the scaling factor on
 * a scaled one — which is where the capsule used to drift off centre and shrink.
 */
private fun workAreaInDp(density: Float): IslandScreen? {
    val screen = defaultScreenArea() ?: return null
    if (density <= 0f) return null
    return IslandScreen(
        left = screen.left / density,
        top = screen.top / density,
        right = screen.right / density,
        bottom = screen.bottom / density,
    )
}

/** How often the pointer's place on the screen is read: 25 Hz is enough for a hover. */
private const val POINTER_POLL_MS = 40L
