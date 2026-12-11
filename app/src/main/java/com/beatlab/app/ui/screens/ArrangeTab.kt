package com.beatlab.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.beatlab.app.audio.ExportFormat
import com.beatlab.app.model.Project
import com.beatlab.app.studio.StudioState
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.components.Card
import com.beatlab.app.ui.components.PrimaryButton
import com.beatlab.app.ui.components.SecondaryButton
import com.beatlab.app.ui.components.Segmented
import com.beatlab.app.ui.components.Toggle
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont

@Composable
fun ArrangeTab(nav: NavHostController, studio: StudioViewModel, state: StudioState, project: Project) {
    val letters = stringArrayResource(R.array.pattern_letters)
    val patternNames = stringArrayResource(R.array.pattern_names)
    val context = LocalContext.current
    val currentBar by produceState(-1, state.playing, state.songMode) {
        if (!state.playing || !state.songMode) { value = -1; return@produceState }
        while (true) {
            withFrameNanos { }
            value = studio.currentBar()
        }
    }
    val secs = project.durationSeconds()


    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StudioHeader(nav, stringResource(R.string.arrange_title), stringResource(R.string.arrange_subtitle, project.songLength, secs / 60, secs % 60))

        Text(stringResource(R.string.arrange_help), fontSize = 13.sp, color = BL.Muted, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 3) {
                val sel = state.arrangeBrush == i
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (sel) BL.PatternColors[i] else BL.PatternColors[i].copy(alpha = 0.25f))
                        .border(2.dp, if (sel) BL.Text else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable(role = Role.RadioButton) { studio.setArrangeBrush(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(patternNames[i], fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (sel) BL.OnLime else BL.Text) }
            }
            val erase = state.arrangeBrush == -1
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, if (erase) BL.Text else BL.OutlineStrong, RoundedCornerShape(12.dp))
                    .clickable(role = Role.RadioButton) { studio.setArrangeBrush(-1) }
                    .semantics { contentDescription = context.getString(R.string.cd_eraser) },
                contentAlignment = Alignment.Center,
            ) { Text("⌫", fontSize = 16.sp, color = if (erase) BL.Text else BL.Muted) }
        }

        Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.timeline), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.song_play), fontSize = 12.sp, color = BL.Muted)
                    Toggle(state.songMode, stringResource(R.string.song_play)) { studio.setSongMode(!state.songMode) }
                }
                for (row in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 8) {
                            val bar = row * 8 + col
                            val p = project.song[bar]
                            val playingHere = bar == currentBar
                            Column(
                                Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (p >= 0) BL.PatternColors[p] else BL.SurfaceDim)
                                    .border(2.dp, if (playingHere) BL.Text else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button) { studio.paintBar(bar) }
                                    .semantics { contentDescription = context.getString(R.string.cd_bar, bar + 1) }
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("${bar + 1}", fontSize = 9.sp, fontFamily = NumberFont, color = if (p >= 0) BL.OnLime else BL.Disabled)
                                if (p >= 0) Text(letters[p], fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
                            }
                        }
                    }
                }
                if (project.songLength > 0) {
                    Text(
                        stringResource(R.string.clear_song), fontSize = 12.sp, color = BL.Muted,
                        modifier = Modifier.clickable(role = Role.Button) { studio.clearSong() }.padding(vertical = 8.dp),
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.export_title), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                Text(
                    if (project.songLength > 0) stringResource(R.string.export_song, project.songLength) else stringResource(R.string.export_loop),
                    fontSize = 12.sp, color = BL.Muted,
                )
                Segmented(listOf("WAV", "MIDI"), state.exportFormat.ordinal, Modifier.fillMaxWidth(), 38.dp) {
                    studio.setExportFormat(ExportFormat.entries[it])
                }
                if (state.exportFormat == ExportFormat.WAV) {
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { studio.toggleStems() }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.stems), fontSize = 13.sp, color = BL.Text)
                            Text(stringResource(R.string.stems_desc), fontSize = 11.sp, color = BL.Muted)
                        }
                        Checkbox(
                            checked = state.stems, onCheckedChange = { studio.toggleStems() },
                            colors = CheckboxDefaults.colors(checkedColor = BL.Lime, checkmarkColor = BL.OnLime),
                        )
                    }
                }
                if (state.exporting) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = BL.Lime, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.exporting), fontSize = 13.sp, color = BL.Muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(stringResource(R.string.save_device), Modifier.weight(1f), enabled = !state.exporting) {
                        studio.export(thenShare = false) { }
                    }
                    PrimaryButton(stringResource(R.string.share), Modifier.weight(1f), enabled = !state.exporting, height = 52.dp) {
                        studio.export(thenShare = true) { intent -> context.startActivity(intent) }
                    }
                }
            }
        }
    }
}
