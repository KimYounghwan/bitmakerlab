package com.beatlab.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatlab.app.R
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont

@Composable
fun IconSquareButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = BL.Text,
    background: Color = BL.Surface,
    size: Dp = 44.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) tint else BL.Disabled, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 56.dp, onClick: () -> Unit) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) BL.Lime else BL.SurfaceVariant)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) BL.OnLime else BL.Muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 52.dp, onClick: () -> Unit) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, BL.OutlineStrong, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) BL.Text else BL.Disabled, fontSize = 15.sp)
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, modifier: Modifier = Modifier, trailing: String? = null, onClick: () -> Unit) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) BL.Lime else BL.Surface)
            .border(1.dp, if (selected) BL.Lime else BL.Outline, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, color = if (selected) BL.OnLime else BL.Text, fontSize = 14.sp)
        if (trailing != null) Text(trailing, color = if (selected) BL.OnLime else BL.Muted, fontSize = 14.sp, fontFamily = NumberFont)
    }
}

/** Segmented control: selected item filled with lime. */
@Composable
fun Segmented(items: List<String>, selected: Int, modifier: Modifier = Modifier, height: Dp = 40.dp, onSelect: (Int) -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(BL.Surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (sel) BL.Lime else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (sel) BL.OnLime else BL.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(BL.Surface)
            .padding(padding),
    ) { content() }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = BL.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
}

/** Circular knob drawn as an arc; drag up/down to change. */
@Composable
fun Knob(label: String, valueText: String, fraction: Float, modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
    val current by rememberUpdatedState(fraction)
    val change by rememberUpdatedState(onChange)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .size(52.dp)
                .semantics { contentDescription = "$label $valueText" }
                .pointerInput(Unit) {
                    var f = current
                    detectVerticalDragGestures(onDragStart = { f = current }) { pointer, drag ->
                        pointer.consume()
                        f = (f - drag / 300f).coerceIn(0f, 1f)
                        change(f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                drawArc(BL.SurfaceVariant, -90f, 360f, false, style = Stroke(stroke))
                drawArc(BL.Lime, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(valueText, fontSize = 12.sp, fontFamily = NumberFont, color = BL.Text)
        }
        Text(label, fontSize = 11.sp, color = BL.Muted)
    }
}

@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = BL.Text)
            Text(valueText, fontSize = 12.sp, color = BL.Muted, fontFamily = NumberFont)
        }
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = BL.Text, activeTrackColor = BL.Lime, inactiveTrackColor = BL.SurfaceVariant),
            modifier = Modifier.heightIn(min = 44.dp),
        )
    }
}

/** Small switch matching the mockup's effect toggles. */
@Composable
fun Toggle(on: Boolean, description: String, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(width = 52.dp, height = 44.dp)
            .clickable(role = Role.Switch, onClickLabel = description, onClick = onToggle)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 36.dp, height = 20.dp).clip(RoundedCornerShape(10.dp)).background(if (on) BL.Lime else Color(0xFF2C2F38))) {
            Box(
                Modifier
                    .padding(start = if (on) 18.dp else 2.dp, top = 2.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (on) BL.OnLime else BL.Disabled),
            )
        }
    }
}

/** Vertical fader: drag anywhere on it. */
@Composable
fun Fader(value: Float, meter: Float, description: String, modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    Box(
        modifier
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectDragGestures { pointer, _ ->
                    pointer.consume()
                    change((1f - pointer.position.y / size.height).coerceIn(0f, 1f))
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f - 5.dp.toPx()
            val trackW = 4.dp.toPx()
            drawRoundRect(BL.SurfaceVariant, topLeft = Offset(cx - trackW / 2, 0f), size = androidx.compose.ui.geometry.Size(trackW, size.height))
            val mx = cx + 10.dp.toPx()
            val mW = 5.dp.toPx()
            drawRoundRect(BL.SurfaceVariant, topLeft = Offset(mx, 0f), size = androidx.compose.ui.geometry.Size(mW, size.height))
            val mh = size.height * meter.coerceIn(0f, 1f)
            val meterColor = when {
                meter > 0.9f -> BL.Orange
                meter > 0.75f -> BL.Gold
                else -> BL.Lime
            }
            drawRoundRect(meterColor, topLeft = Offset(mx, size.height - mh), size = androidx.compose.ui.geometry.Size(mW, mh))
            val thumbH = 18.dp.toPx()
            val thumbW = 28.dp.toPx()
            val y = (size.height - thumbH) * (1f - value)
            drawRoundRect(
                BL.Text, topLeft = Offset(cx - thumbW / 2, y), size = androidx.compose.ui.geometry.Size(thumbW, thumbH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()),
            )
        }
    }
}

/** Studio bottom tabs: sequencer, pads, mixer, arrange. */
@Composable
fun StudioTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(R.string.tab_sequencer, R.string.tab_pads, R.string.tab_mixer, R.string.tab_arrange)
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(BL.SurfaceDim)
            .border(BorderStroke(1.dp, BL.Outline)),
    ) {
        labels.forEachIndexed { i, res ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(res), fontSize = 13.sp,
                    color = if (i == selected) BL.Lime else BL.Muted,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun RowScope.Spacer1() = androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))

@Composable
fun Dot(color: Color, size: Dp = 6.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp, color: Color = BL.Lime) {
    Box(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(BL.SurfaceVariant)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(RoundedCornerShape(height / 2)).background(color))
    }
}

@Composable
fun Spacer(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))

@Composable
fun HSpacer(w: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.width(w))
