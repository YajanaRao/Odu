package com.yajana.odu.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yajana.odu.R
import com.yajana.odu.data.ViewMode
import com.yajana.odu.ui.theme.Literata
import com.yajana.odu.ui.theme.LocalReaderPalette
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ImmersiveReader() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = view.context.findActivity() ?: return
    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previous = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = previous
        }
    }
}

fun readingScroll(enabled: Boolean, onHide: () -> Unit): NestedScrollConnection {
    return object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (enabled && source == NestedScrollSource.UserInput && abs(available.y) > 2f) {
                onHide()
            }
            return Offset.Zero
        }
    }
}

fun Modifier.centerTap(enabled: Boolean, onCenter: () -> Unit): Modifier {
    if (!enabled) return this
    return pointerInput(onCenter) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val origin = down.position
            val pointer = down.id
            val slop = viewConfiguration.touchSlop
            var moved = false
            var consumed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == pointer } ?: return@awaitEachGesture
                if ((change.position - origin).getDistance() > slop) moved = true
                if (change.isConsumed) consumed = true
                if (!change.pressed) {
                    val central = origin.x in size.width * 0.3f..size.width * 0.7f &&
                        origin.y in size.height * 0.22f..size.height * 0.78f
                    if (!moved && !consumed && central) onCenter()
                    break
                }
            }
        }
    }
}

fun Modifier.readingActions(label: String, onToggle: () -> Unit): Modifier = semantics {
    customActions = listOf(
        CustomAccessibilityAction(label = label, action = {
            onToggle()
            true
        }),
    )
}

@Composable
fun ReaderTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val reader = LocalReaderPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(reader.canvas.copy(alpha = 0.92f))
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .height(60.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = reader.text)
        }
        Text(
            text = title,
            color = reader.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp).weight(1f),
        )
    }
}

@Composable
fun ReaderBottomBar(
    pageIndex: Int,
    pageCount: Int,
    percent: Int,
    onSeek: (Int) -> Unit,
    onSeekFinished: () -> Unit,
    onTextSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reader = LocalReaderPalette.current
    val status = stringResource(R.string.page_status, pageIndex + 1, pageCount, percent)
    val sliderLabel = stringResource(R.string.page_slider)
    var sliding by remember { mutableStateOf<Float?>(null) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(bottomChromeInsets())
            .padding(start = 12.dp, end = 12.dp, bottom = 30.dp)
            .shadow(10.dp, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = reader.bar,
        border = androidx.compose.foundation.BorderStroke(1.dp, reader.line),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = status,
                    color = reader.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                TextSettingsButton(onClick = onTextSettings)
            }
            if (pageCount > 1) {
                Slider(
                    value = sliding ?: pageIndex.toFloat(),
                    onValueChange = { value ->
                        sliding = value
                        val page = value.roundToInt().coerceIn(0, pageCount - 1)
                        if (page != pageIndex) onSeek(page)
                    },
                    onValueChangeFinished = {
                        sliding = null
                        onSeekFinished()
                    },
                    valueRange = 0f..(pageCount - 1).toFloat(),
                    steps = (pageCount - 2).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = reader.accent,
                        activeTrackColor = reader.accent,
                        inactiveTrackColor = reader.track,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 8.dp)
                        .semantics {
                            contentDescription = sliderLabel
                            stateDescription = status
                        },
                )
            } else {
                Box(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun ReadingLocation(
    pageIndex: Int,
    pageCount: Int,
    percent: Int,
    mode: ViewMode,
    modifier: Modifier = Modifier,
) {
    val reader = LocalReaderPalette.current
    val spoken = stringResource(R.string.location_description, pageIndex + 1, pageCount, percent)
    val visible = if (mode == ViewMode.Page) {
        stringResource(R.string.location_page, percent)
    } else {
        stringResource(R.string.location_reflow, percent)
    }
    Text(
        text = visible,
        color = reader.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .windowInsetsPadding(bottomChromeInsets())
            .padding(bottom = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(reader.canvas.copy(alpha = 0.88f))
            .border(1.dp, reader.line, RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    )
}

@Composable
fun ChromeVisibility(visible: Boolean, edge: ChromeEdge, content: @Composable () -> Unit) {
    val enterSlide = if (edge == ChromeEdge.Top) slideInVertically(tween(240)) { -it } else slideInVertically(tween(240)) { it }
    val exitSlide = if (edge == ChromeEdge.Top) slideOutVertically(tween(240)) { -it } else slideOutVertically(tween(240)) { it }
    AnimatedVisibility(
        visible = visible,
        enter = enterSlide + fadeIn(tween(200)),
        exit = exitSlide + fadeOut(tween(200)),
    ) {
        content()
    }
}

enum class ChromeEdge { Top, Bottom }

@Composable
fun TextSettingsButton(onClick: () -> Unit) {
    val reader = LocalReaderPalette.current
    val label = stringResource(R.string.text_settings)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(reader.tonal)
                .padding(horizontal = 14.dp)
                .clearAndSetSemantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Aa",
                fontFamily = Literata,
                fontSize = 21.sp,
                letterSpacing = (-0.42).sp,
                color = reader.onTonal,
            )
        }
    }
}

@Composable
private fun bottomChromeInsets(): WindowInsets {
    return WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.mandatorySystemGestures)
        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
