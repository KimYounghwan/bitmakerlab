package com.beatlab.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.PointerEventPass
import com.beatlab.app.ui.components.AppIcons
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.beatlab.app.learn.GuideKind
import com.beatlab.app.learn.GuideTarget
import com.beatlab.app.R
import com.beatlab.app.model.Project
import com.beatlab.app.studio.StudioState
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.components.Card
import com.beatlab.app.ui.components.Dot
import com.beatlab.app.ui.components.LabeledSlider
import com.beatlab.app.ui.components.Segmented
import com.beatlab.app.ui.theme.BL
import kotlin.math.roundToInt

@Composable
fun PadsTab(nav: NavHostController, studio: StudioViewModel, state: StudioState, project: Project, targets: TutorialTargets, guideUi: GuideUi) {
    val names = stringArrayResource(R.array.sound_names)
    val sel = state.selectedPad
    val edit = project.sounds[sel]
    val peaks = remember(sel, edit.source) { studio.peaks(sel, 48) }
    // Output latency, refreshed once a second (display only; no timing depends on this).
    val latency by produceState(0) {
        while (true) {
            value = studio.latencyMs()
            delay(1000)
        }
    }
    var latencyWarningDismissed by rememberSaveable { mutableStateOf(false) }
    var soundSheetFor by remember { mutableStateOf<Int?>(null) }
    val slotNames = (0 until 16).map { studio.slotName(project, it, names.toList()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StudioHeader(
            nav, stringResource(R.string.pads_title),
            if (latency > 0) stringResource(R.string.pads_kit_latency, latency) else stringResource(R.string.pads_kit),
        ) {
            GuideButton { guideUi.start(GuideKind.PADS) }
        }
        if (guideUi.shouldOffer(GuideKind.PADS)) {
            GuideOffer(stringResource(R.string.guide_offer_pads), { guideUi.start(GuideKind.PADS) }, { guideUi.dismiss(GuideKind.PADS) })
        }
        if (latency >= HIGH_LATENCY_MS && !latencyWarningDismissed) {
            LatencyWarning(latency) { latencyWarningDismissed = true }
        }
        TransportCard(studio, state, project, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).guideTarget(targets, GuideTarget.TRANSPORT), targets)

        Segmented(
            items = listOf("A", "B", "C", "D").map { stringResource(R.string.bank_format, it) },
            selected = state.bank,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).guideTarget(targets, GuideTarget.BANKS).fillMaxWidth(),
        ) { studio.selectBank(it) }

        if (state.sixteenLevels) {
            Text(
                stringResource(R.string.sixteen_levels_hint, names[sel]),
                fontSize = 12.sp, color = BL.Lime, modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
        }

        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).guideTarget(targets, GuideTarget.PADS), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0 until 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (col in 0 until 4) {
                        val i = row * 4 + col
                        if (state.sixteenLevels) {
                            Pad(
                                label = stringResource(R.string.level_format, i - 8), color = BL.SoundColors[sel], selected = false,
                                modifier = Modifier.weight(1f),
                                onDown = { studio.levelDown(i) }, onUp = {},
                            )
                        } else {
                            Pad(
                                label = slotNames[i], color = BL.SoundColors[i], selected = i == sel,
                                modifier = Modifier.weight(1f),
                                onDown = { studio.padDown(i, 0.9f) }, onUp = { studio.padUp(i) },
                                // Long-press changes the pad's sound (not while note repeat holds the pad).
                                onLongPress = if (state.noteRepeat) null else ({ soundSheetFor = i }),
                            )
                        }
                    }
                }
            }
        }

        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).guideTarget(targets, GuideTarget.TOGGLES).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleChip(stringResource(R.string.note_repeat), state.noteRepeat, Modifier.weight(1f)) { studio.toggleNoteRepeat() }
            ToggleChip(stringResource(R.string.quantize), state.quantize, Modifier.weight(1f)) { studio.toggleQuantize() }
            ToggleChip(stringResource(R.string.sixteen_levels), state.sixteenLevels, Modifier.weight(1f)) { studio.toggleSixteenLevels() }
        }

        Card(Modifier.padding(16.dp).guideTarget(targets, GuideTarget.SAMPLE).fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.sample_edit, slotNames[sel]), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                    ToggleChip(stringResource(R.string.reverse), edit.reversed, Modifier) {
                        studio.updateSound(sel, "reverse") { it.copy(reversed = !it.reversed) }
                    }
                }
                Waveform(peaks, edit.trimStart, edit.trimEnd, BL.SoundColors[sel])
                LabeledSlider(stringResource(R.string.trim_start), "${(edit.trimStart * 100).roundToInt()}%", edit.trimStart, 0f..0.95f) { v ->
                    studio.updateSound(sel, "trim") { it.copy(trimStart = v.coerceAtMost(it.trimEnd - 0.05f)) }
                }
                LabeledSlider(stringResource(R.string.trim_end), "${(edit.trimEnd * 100).roundToInt()}%", edit.trimEnd, 0.05f..1f) { v ->
                    studio.updateSound(sel, "trim") { it.copy(trimEnd = v.coerceAtLeast(it.trimStart + 0.05f)) }
                }
                Text(stringResource(R.string.pad_long_press_hint), fontSize = 11.sp, color = BL.Disabled)
                LabeledSlider(stringResource(R.string.gain), stringResource(R.string.db_format, edit.gainDb), edit.gainDb, -24f..12f) { v ->
                    studio.updateSound(sel, "gain") { it.copy(gainDb = (v * 2).roundToInt() / 2f) }
                }
            }
        }
    }

    soundSheetFor?.let { slot -> PadSoundSheet(studio, project, slot) { soundSheetFor = null } }
}

private const val HIGH_LATENCY_MS = 60
private const val LONG_PRESS_MS = 550L

@Composable
private fun LatencyWarning(latency: Int, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(RoundedCornerShape(14.dp)).background(BL.Orange.copy(alpha = 0.12f))
            .border(1.dp, BL.Orange.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(AppIcons.Headphones, contentDescription = null, tint = Color(0xFFFF8A5C), modifier = Modifier.padding(top = 2.dp).size(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(R.string.latency_warn_title, latency), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.Text)
            Text(stringResource(R.string.latency_warn_body), fontSize = 12.sp, lineHeight = 18.sp, color = BL.Muted)
        }
        val close = stringResource(R.string.latency_warn_close)
        Box(
            Modifier.size(44.dp).clickable(role = Role.Button, onClickLabel = close, onClick = onDismiss).semantics { contentDescription = close },
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Close, contentDescription = null, tint = BL.Muted, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun ToggleChip(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(BL.Surface)
            .border(1.dp, if (on) BL.Lime else BL.Outline, RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 13.sp, color = if (on) BL.Lime else BL.Text, fontWeight = FontWeight.Medium, maxLines = 1) }
}

/** A drum pad that sounds on touch-down (not on release) and supports multi-touch. */
@Composable
fun Pad(label: String, color: Color, selected: Boolean, modifier: Modifier, onDown: () -> Unit, onUp: () -> Unit, onLongPress: (() -> Unit)? = null) {
    var pressed by remember { mutableStateOf(false) }
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    val longPress by rememberUpdatedState(onLongPress)
    Column(
        modifier
            .aspectRatio(1f)
            .shadow(if (pressed) 16.dp else 0.dp, RoundedCornerShape(14.dp), ambientColor = color, spotColor = color)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) color else BL.Cell)
            .border(2.dp, if (selected) color else BL.Outline, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                // React on the raw touch-down in the Initial pass: no tap detection, no waiting for parents.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down()
                    pressed = true
                    val released = withTimeoutOrNull(LONG_PRESS_MS) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                        true
                    }
                    if (released == null) {
                        longPress?.invoke()
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                    pressed = false
                    up()
                }
            }
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick { onDown(); onUp(); true }
            }
            .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Dot(color, 8.dp)
        Text(label, fontSize = 12.sp, color = if (pressed) BL.OnLime else BL.Text, fontWeight = FontWeight.Medium, lineHeight = 14.sp)
    }
}

@Composable
fun Waveform(peaks: FloatArray, start: Float, end: Float, color: Color) {
    Canvas(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp)).background(BL.SurfaceDim)) {
        if (peaks.isEmpty()) return@Canvas
        val n = peaks.size
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (n + 1)) / n
        val maxPeak = peaks.maxOrNull()?.takeIf { it > 0f } ?: 1f
        for (i in 0 until n) {
            val f = i / n.toFloat()
            val h = (peaks[i] / maxPeak) * (size.height - 8.dp.toPx()) + 2.dp.toPx()
            val inRange = f >= start && f <= end
            drawRoundRect(
                if (inRange) color else Color(0xFF3A3D47),
                topLeft = Offset(gap + i * (w + gap), (size.height - h) / 2f),
                size = Size(w, h), cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
        val sx = start * size.width
        val ex = end * size.width
        drawRect(BL.Text, topLeft = Offset(sx - 1.5f, 0f), size = Size(3.dp.toPx(), size.height))
        drawRect(BL.Text, topLeft = Offset(ex - 3.dp.toPx(), 0f), size = Size(3.dp.toPx(), size.height))
    }
}

