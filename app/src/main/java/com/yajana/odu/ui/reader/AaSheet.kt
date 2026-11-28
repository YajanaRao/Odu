package com.yajana.odu.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.yajana.odu.R
import com.yajana.odu.data.FontScaleRange
import com.yajana.odu.data.LineSpacing
import com.yajana.odu.data.PageMargin
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.ViewMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val title = stringResource(R.string.text_settings)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Aa",
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.semantics {
                heading()
                contentDescription = title
            },
        )
        SectionLabel(stringResource(R.string.view_mode))
        ChoiceRow(
            options = listOf(ViewMode.Reflow to stringResource(R.string.reflow), ViewMode.Page to stringResource(R.string.original_page)),
            selected = mode,
            onSelect = onMode,
        )
        FontSize(fontScale, onFont)
        SectionLabel(stringResource(R.string.theme))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeChip(ReaderTheme.System, theme, Color(0xFF1F3A4D), stringResource(R.string.theme_system), onTheme)
            ThemeChip(ReaderTheme.Light, theme, Color(0xFFF7F5F2), stringResource(R.string.theme_light), onTheme)
            ThemeChip(ReaderTheme.Dark, theme, Color(0xFF121416), stringResource(R.string.theme_dark), onTheme)
            ThemeChip(ReaderTheme.Sepia, theme, Color(0xFFF4ECD8), stringResource(R.string.theme_sepia), onTheme)
        }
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

@Composable
private fun FontSize(scale: Float, onFont: (Float) -> Unit) {
    val label = stringResource(R.string.font_size)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: scale
    LaunchedEffect(scale) {
        val held = dragging ?: return@LaunchedEffect
        if (kotlin.math.abs(scale - held) < 0.001f) dragging = null
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(label)
            Text(
                text = stringResource(R.string.font_size_value, (shown * 100).roundToInt()),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AaMark(MaterialTheme.typography.labelLarge)
            Slider(
                value = shown,
                onValueChange = {
                    dragging = it
                    onFont(it)
                },
                onValueChangeFinished = {
                    val held = dragging ?: return@Slider
                    if (kotlin.math.abs(scale - held) < 0.001f) dragging = null
                },
                valueRange = FontScaleRange,
                steps = 7,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = label },
            )
            AaMark(MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun AaMark(style: TextStyle) {
    Text(
        text = "A",
        modifier = Modifier.clearAndSetSemantics {},
        style = style.copy(fontFamily = FontFamily.Serif),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ThemeChip(
    theme: ReaderTheme,
    selected: ReaderTheme,
    swatch: Color,
    label: String,
    onTheme: (ReaderTheme) -> Unit,
) {
    FilterChip(
        selected = theme == selected,
        onClick = { onTheme(theme) },
        label = { Text(label) },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {},
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
}
