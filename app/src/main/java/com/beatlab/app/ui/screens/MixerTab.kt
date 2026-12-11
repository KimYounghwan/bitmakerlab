package com.beatlab.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.beatlab.app.R
import com.beatlab.app.audio.NativeEngine
import com.beatlab.app.model.Project
import com.beatlab.app.studio.StudioState
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.components.Card
import com.beatlab.app.ui.components.Fader
import com.beatlab.app.ui.components.LabeledSlider
import com.beatlab.app.ui.components.Toggle
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont
import kotlin.math.log10
import kotlin.math.roundToInt

private fun dbText(v: Float): String = if (v <= 0.0001f) "−∞" else "%.1f".format(20f * log10(v))

@Composable
fun MixerTab(nav: NavHostController, studio: StudioViewModel, state: StudioState, project: Project) {
    val names = stringArrayResource(R.array.sound_names)
    val meters by produceState(FloatArray(NativeEngine.METERS)) {
        while (true) {
            withFrameNanos { }
            val m = FloatArray(NativeEngine.METERS)
            studio.meters(m)
            value = m
        }
    }
    val t = state.selectedTrack
    val track = project.tracks[t]

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StudioHeader(nav, stringResource(R.string.mixer_title), stringResource(R.string.mixer_subtitle))

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)
                .clip(RoundedCornerShape(16.dp)).background(BL.Surface).padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            project.tracks.forEachIndexed { i, tr ->
                Strip(
                    name = names[tr.sound], selected = i == t, mute = tr.mute, solo = tr.solo, value = tr.volume, meter = meters[i],
                    modifier = Modifier.weight(1f),
                    onSelect = { studio.selectTrack(i) },
                    onMute = { studio.toggleMute(i) }, onSolo = { studio.toggleSolo(i) },
                    onChange = { studio.setTrackVolume(i, it) },
                )
            }
            Strip(
                name = stringResource(R.string.master), selected = false, mute = null, solo = null,
                value = project.masterVolume, meter = meters[NativeEngine.METERS - 1], modifier = Modifier.weight(1f),
                onSelect = {}, onMute = {}, onSolo = {}, onChange = { studio.setMasterVolume(it) },
            )
        }

        Text(
            stringResource(R.string.fx_title, names[track.sound]), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FxCard(
                stringResource(R.string.fx_lowcut), track.lowCut > 0f,
                if (track.lowCut > 0f) "${track.lowCut.roundToInt()}Hz" else stringResource(R.string.off),
                onToggle = { studio.setTrackLowCut(t, if (track.lowCut > 0f) 0f else 120f) },
            ) {
                LabeledSlider(stringResource(R.string.fx_frequency), "${track.lowCut.roundToInt()}Hz", track.lowCut, 0f..1000f) { studio.setTrackLowCut(t, it) }
            }
            FxCard(
                stringResource(R.string.fx_reverb), track.reverb > 0f,
                stringResource(R.string.fx_mix_format, (track.reverb * 100).roundToInt()),
                onToggle = { studio.setTrackReverb(t, if (track.reverb > 0f) 0f else 0.25f) },
            ) {
                LabeledSlider(stringResource(R.string.fx_send), "${(track.reverb * 100).roundToInt()}%", track.reverb, 0f..1f) { studio.setTrackReverb(t, it) }
            }
            FxCard(
                stringResource(R.string.fx_saturation), track.drive > 0f,
                if (track.drive > 0f) "${(track.drive * 100).roundToInt()}%" else stringResource(R.string.off),
                onToggle = { studio.setTrackDrive(t, if (track.drive > 0f) 0f else 0.3f) },
            ) {
                LabeledSlider(stringResource(R.string.fx_amount), "${(track.drive * 100).roundToInt()}%", track.drive, 0f..1f) { studio.setTrackDrive(t, it) }
            }
            Card(Modifier.fillMaxWidth()) {
                LabeledSlider(stringResource(R.string.pan), panText(track.pan), track.pan, -1f..1f) { studio.setTrackPan(t, it) }
            }
            Text(stringResource(R.string.master), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.padding(top = 8.dp))
            FxCard(stringResource(R.string.fx_compressor), project.compressor, stringResource(R.string.compressor_desc), onToggle = { studio.toggleCompressor() }) {}
        }
        Box(Modifier.height(16.dp))
    }
}

private fun panText(p: Float): String = when {
    p < -0.02f -> "L${(-p * 100).roundToInt()}"
    p > 0.02f -> "R${(p * 100).roundToInt()}"
    else -> "C"
}

@Composable
private fun Strip(
    name: String, selected: Boolean, mute: Boolean?, solo: Boolean?, value: Float, meter: Float,
    modifier: Modifier, onSelect: () -> Unit, onMute: () -> Unit, onSolo: () -> Unit, onChange: (Float) -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            name, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (selected) BL.Lime else if (mute == null) BL.Text else BL.Muted,
            modifier = Modifier.clickable(role = Role.Tab, onClick = onSelect).padding(vertical = 6.dp),
        )
        if (mute != null && solo != null) {
            MiniButton("M", stringResource(R.string.cd_mute, name), mute, BL.Orange, onMute)
            MiniButton("S", stringResource(R.string.cd_solo, name), solo, BL.Gold, onSolo)
        } else {
            Box(Modifier.height(66.dp))
        }
        Fader(value, meter, stringResource(R.string.cd_fader, name), Modifier.fillMaxWidth().height(200.dp), onChange)
        Text(dbText(value), fontSize = 10.sp, color = BL.Muted, fontFamily = NumberFont)
    }
}

@Composable
private fun MiniButton(text: String, description: String, on: Boolean, onColor: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(6.dp)).background(if (on) onColor else BL.SurfaceVariant)
            .clickable(role = Role.Switch, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (on) BL.OnLime else BL.Muted) }
}

@Composable
private fun FxCard(title: String, on: Boolean, value: String, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BL.Surface).padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Toggle(on, title, onToggle)
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BL.Text, modifier = Modifier.weight(1f))
            Text(value, fontSize = 12.sp, color = BL.Muted, fontFamily = NumberFont)
        }
        if (on) Box(Modifier.padding(start = 10.dp, bottom = 6.dp)) { content() }
    }
}
