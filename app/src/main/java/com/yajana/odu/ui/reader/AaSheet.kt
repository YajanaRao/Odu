package com.yajana.odu.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yajana.odu.R
import com.yajana.odu.data.FontScaleRange
import com.yajana.odu.data.LineSpacing
import com.yajana.odu.data.PageMargin
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.ViewMode
import com.yajana.odu.ui.theme.Literata
import com.yajana.odu.ui.theme.LocalReaderPalette
import com.yajana.odu.ui.theme.ReaderPaperDark
import com.yajana.odu.ui.theme.ReaderPaperLight
import com.yajana.odu.ui.theme.ReaderPaperSepia
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AaSheet(
    mode: ViewMode,
    fontScale: Float,
    theme: ReaderTheme,
    margin: PageMargin,
    spacing: LineSpacing,
    onMode: (ViewMode) -> Unit,
    onFont: (Float) -> Unit,
    onTheme: (ReaderTheme) -> Unit,
    onMargin: (PageMargin) -> Unit,
    onSpacing: (LineSpacing) -> Unit,
) {
    val reader = LocalReaderPalette.current
    val title = stringResource(R.string.text_settings)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .padding(bottom = 8.dp)
                .semantics {
                    heading()
                    contentDescription = title
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = reader.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.18).sp,
            )
            Text(
                text = "Aa",
                fontFamily = Literata,
                fontSize = 22.sp,
                color = reader.text,
            )
        }
        SheetSection {
            SectionLabel(stringResource(R.string.view_mode))
            ChoiceRow(
                options = listOf(ViewMode.Reflow to stringResource(R.string.reflow), ViewMode.Page to stringResource(R.string.original_page)),
                selected = mode,
                onSelect = onMode,
            )
        }
        SheetSection {
            FontSize(fontScale, onFont)
        }
        SheetSection {
            SectionLabel(stringResource(R.string.theme))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeSwatch(ReaderTheme.System, theme, stringResource(R.string.theme_system), onTheme, Modifier.weight(1f))
                ThemeSwatch(ReaderTheme.Light, theme, stringResource(R.string.theme_light), onTheme, Modifier.weight(1f))
                ThemeSwatch(ReaderTheme.Sepia, theme, stringResource(R.string.theme_sepia), onTheme, Modifier.weight(1f))
                ThemeSwatch(ReaderTheme.Dark, theme, stringResource(R.string.theme_dark), onTheme, Modifier.weight(1f))
            }
        }
        SheetSection {
            SectionLabel(stringResource(R.string.margins))
            ChoiceRow(
                options = listOf(
                    PageMargin.Narrow to stringResource(R.string.margin_narrow),
                    PageMargin.Medium to stringResource(R.string.margin_medium),
                    PageMargin.Wide to stringResource(R.string.margin_wide),
                ),
                selected = margin,
                onSelect = onMargin,
            )
        }
        SheetSection {
            SectionLabel(stringResource(R.string.line_spacing))
            ChoiceRow(
                options = listOf(
                    LineSpacing.Tight to stringResource(R.string.spacing_tight),
                    LineSpacing.Medium to stringResource(R.string.spacing_medium),
                    LineSpacing.Loose to stringResource(R.string.spacing_loose),
                ),
                selected = spacing,
                onSelect = onSpacing,
            )
        }
    }
}

@Composable
private fun SheetSection(content: @Composable () -> Unit) {
    val reader = LocalReaderPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(reader.canvas)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
    }
}

@Composable
private fun FontSize(scale: Float, onFont: (Float) -> Unit) {
    val reader = LocalReaderPalette.current
    val label = stringResource(R.string.font_size)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: scale
    LaunchedEffect(scale) {
        val held = dragging ?: return@LaunchedEffect
        if (abs(scale - held) < 0.001f) dragging = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(label)
            Text(
                text = stringResource(R.string.font_size_value, (shown * 100).roundToInt()),
                color = reader.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StepButton(
                label = "A−",
                fontSize = 14.sp,
                enabled = shown > FontScaleRange.start + 0.001f,
                contentDescription = stringResource(R.string.smaller_text),
                onClick = { onFont(stepScale(shown, -0.1f)) },
            )
            Slider(
                value = shown,
                onValueChange = {
                    dragging = it
                    onFont(it)
                },
                onValueChangeFinished = {
                    val held = dragging ?: return@Slider
                    if (abs(scale - held) < 0.001f) dragging = null
                },
                valueRange = FontScaleRange,
                steps = 7,
                colors = SliderDefaults.colors(
                    thumbColor = reader.accent,
                    activeTrackColor = reader.accent,
                    inactiveTrackColor = reader.track,
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = label },
            )
            StepButton(
                label = "A+",
                fontSize = 17.sp,
                enabled = shown < FontScaleRange.endInclusive - 0.001f,
                contentDescription = stringResource(R.string.larger_text),
                onClick = { onFont(stepScale(shown, 0.1f)) },
            )
        }
    }
}

internal fun stepScale(scale: Float, delta: Float): Float {
    return (((scale + delta) * 10f).roundToInt() / 10f)
        .coerceIn(FontScaleRange.start, FontScaleRange.endInclusive)
}

@Composable
private fun StepButton(
    label: String,
    fontSize: androidx.compose.ui.unit.TextUnit,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val reader = LocalReaderPalette.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(reader.soft.copy(alpha = if (enabled) 1f else 0.38f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = Literata,
                fontWeight = FontWeight.Medium,
                fontSize = fontSize,
                color = reader.text.copy(alpha = if (enabled) 1f else 0.38f),
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun ThemeSwatch(
    theme: ReaderTheme,
    selected: ReaderTheme,
    label: String,
    onTheme: (ReaderTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reader = LocalReaderPalette.current
    val chosen = theme == selected
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (chosen) reader.tonal else reader.soft)
            .then(if (chosen) Modifier.border(1.5.dp, reader.accent, RoundedCornerShape(18.dp)) else Modifier)
            .clickable { onTheme(theme) }
            .semantics {
                this.selected = chosen
                role = Role.Button
            }
            .padding(top = 10.dp, bottom = 9.dp)
            .defaultMinSize(minHeight = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .then(
                    when (theme) {
                        ReaderTheme.System -> Modifier.background(
                            Brush.linearGradient(
                                0f to ReaderPaperLight,
                                0.5f to ReaderPaperLight,
                                0.5f to ReaderPaperDark,
                                1f to ReaderPaperDark,
                                start = Offset.Zero,
                                end = Offset.Infinite,
                            ),
                        )
                        ReaderTheme.Light -> Modifier.background(ReaderPaperLight)
                        ReaderTheme.Sepia -> Modifier.background(ReaderPaperSepia)
                        ReaderTheme.Dark -> Modifier
                            .background(ReaderPaperDark)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    },
                )
                .border(1.dp, Color.Black.copy(alpha = 0.16f), CircleShape),
        )
        Text(
            text = label,
            color = if (chosen) reader.onTonal else reader.muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val reader = LocalReaderPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(reader.soft)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val chosen = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (chosen) reader.bar else Color.Transparent)
                    .then(if (chosen) Modifier.border(1.dp, reader.line, RoundedCornerShape(50)) else Modifier)
                    .clickable { onSelect(value) }
                    .semantics {
                        this.selected = chosen
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (chosen) reader.text else reader.muted,
                    fontSize = 14.sp,
                    fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = LocalReaderPalette.current.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    )
}
