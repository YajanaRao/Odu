package com.yajana.odu.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yajana.odu.R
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        windowInsets = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    )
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
    val status = stringResource(R.string.page_status, pageIndex + 1, pageCount, percent)
    val sliderLabel = stringResource(R.string.page_slider)
    var sliding by remember { mutableStateOf<Float?>(null) }
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(bottomChromeInsets())
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp)
                        .semantics {
                            contentDescription = sliderLabel
                            stateDescription = status
                        },
                )
            }
        }
    }
}

@Composable
fun ReadingLocation(pageIndex: Int, pageCount: Int, percent: Int, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.location_description, pageIndex + 1, pageCount, percent)
    Text(
        text = "$percent%",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .windowInsetsPadding(bottomChromeInsets())
            .padding(bottom = 12.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    )
}

@Composable
fun ChromeVisibility(visible: Boolean, edge: ChromeEdge, content: @Composable () -> Unit) {
    val enter = if (edge == ChromeEdge.Top) slideInVertically { -it } else slideInVertically { it }
    val exit = if (edge == ChromeEdge.Top) slideOutVertically { -it } else slideOutVertically { it }
    AnimatedVisibility(visible = visible, enter = enter + fadeIn(), exit = exit + fadeOut()) {
        content()
    }
}

enum class ChromeEdge { Top, Bottom }

@Composable
fun TextSettingsButton(onClick: () -> Unit) {
    val label = stringResource(R.string.text_settings)
    IconButton(onClick = onClick) {
        Text(
            text = "Aa",
            modifier = Modifier.clearAndSetSemantics { contentDescription = label },
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Serif,
            color = MaterialTheme.colorScheme.onSurface,
        )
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
