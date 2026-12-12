package com.beatlab.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.beatlab.app.R
import com.beatlab.app.audio.AudioDecoder
import com.beatlab.app.model.BUILTIN_PREFIX
import com.beatlab.app.model.Project
import com.beatlab.app.model.UserSound
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.components.AppIcons
import com.beatlab.app.ui.components.Dot
import com.beatlab.app.ui.theme.BL

/** File types offered by the picker. */
val AUDIO_MIME_TYPES = arrayOf("audio/*", "application/ogg")

// ---------------------------------------------------------------------------------------
// 12 Pad sound sheet (long-press a pad)
// ---------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PadSoundSheet(studio: StudioViewModel, project: Project, slot: Int, onDismiss: () -> Unit) {
    val names = stringArrayResource(R.array.sound_names).toList()
    val library by studio.librarySounds.collectAsState()
    val state by studio.state.collectAsState()
    val current = project.sounds[slot].source
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            studio.importSound(uri, slot)
            onDismiss()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = BL.Surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.pad_sheet_title, slot + 1), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                Text(stringResource(R.string.pad_sheet_current, studio.slotName(project, slot, names)), fontSize = 12.sp, color = BL.Muted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(BL.Lime)
                        .clickable(enabled = !state.importing, role = Role.Button) { picker.launch(AUDIO_MIME_TYPES) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.importing) CircularProgressIndicator(color = BL.OnLime, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else Text(stringResource(R.string.import_from_file), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
                }
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, BL.OutlineStrong, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { studio.assignSlot(slot, null); onDismiss() },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.restore_original), fontSize = 14.sp, color = BL.Text) }
            }

            Text(stringResource(R.string.my_sounds), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
            if (library.isEmpty()) {
                Text(stringResource(R.string.my_sounds_empty), fontSize = 12.sp, color = BL.Disabled)
            }
            library.forEach { s ->
                val sel = current == s.id
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(BL.SurfaceDim)
                        .border(1.dp, if (sel) BL.Lime else BL.Outline, RoundedCornerShape(12.dp))
                        .clickable(role = Role.RadioButton) { studio.assignSlot(slot, s.id) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (sel) BL.Lime else BL.Disabled, CircleShape), contentAlignment = Alignment.Center) {
                        if (sel) Box(Modifier.size(8.dp).clip(CircleShape).background(BL.Lime))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontSize = 14.sp, color = BL.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.seconds_format, s.seconds), fontSize = 11.sp, color = BL.Muted)
                    }
                }
            }

            Text(stringResource(R.string.builtin_sounds), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
            KitGrid(names, selected = when {
                current == null -> slot
                current.startsWith(BUILTIN_PREFIX) -> current.removePrefix(BUILTIN_PREFIX).toIntOrNull() ?: -1
                else -> -1
            }) { studio.assignSlot(slot, "$BUILTIN_PREFIX$it") }
        }
    }
}

/** 4-column grid of the built-in sounds. [selected] is highlighted; -1 for none. */
@Composable
fun KitGrid(names: List<String>, selected: Int, showDots: Boolean = false, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0 until 4) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 4) {
                    val i = row * 4 + col
                    val sel = i == selected
                    Row(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) BL.Lime else if (showDots) BL.Surface else BL.SurfaceVariant)
                            .clickable(role = Role.Button) { onPick(i) }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, if (showDots) Alignment.Start else Alignment.CenterHorizontally),
                    ) {
                        if (showDots) Dot(BL.SoundColors[i])
                        Text(names[i], fontSize = 12.sp, color = if (sel) BL.OnLime else BL.Text, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}

/** Picks one of the 16 pads, showing what each one plays now. */
@Composable
fun PadPickerDialog(studio: StudioViewModel, project: Project, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val names = stringArrayResource(R.array.sound_names).toList()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BL.Surface,
        title = { Text(stringResource(R.string.pick_pad_title), color = BL.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until 4) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until 4) {
                            val slot = row * 4 + col
                            Column(
                                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(10.dp)).background(BL.Cell)
                                    .clickable(role = Role.Button) { onPick(slot) }.padding(6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("${slot + 1}", fontSize = 10.sp, color = BL.Muted)
                                Text(studio.slotName(project, slot, names), fontSize = 11.sp, color = BL.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = BL.Lime) } },
    )
}

// ---------------------------------------------------------------------------------------
// 13 Sounds screen: my sounds, built-in kit, where to get samples
// ---------------------------------------------------------------------------------------

private data class SampleSite(val name: Int, val url: String, val domain: Int, val how: Int, val tags: List<Pair<Int, Int>>, val caution: Boolean = false)

private const val TAG_OK = 0
private const val TAG_INFO = 1
private const val TAG_WARN = 2

private val SITES = listOf(
    SampleSite(R.string.site_freesound, "https://freesound.org", R.string.site_freesound_domain, R.string.site_freesound_how,
        listOf(R.string.tag_cc0 to TAG_OK, R.string.tag_ccby to TAG_INFO, R.string.tag_ccnc to TAG_WARN)),
    SampleSite(R.string.site_bandlab, "https://www.bandlab.com/sounds", R.string.site_bandlab_domain, R.string.site_bandlab_how,
        listOf(R.string.tag_royalty_free to TAG_OK, R.string.tag_free to TAG_INFO)),
    SampleSite(R.string.site_splice, "https://splice.com/sounds", R.string.site_splice_domain, R.string.site_splice_how,
        listOf(R.string.tag_royalty_free to TAG_OK, R.string.tag_commercial to TAG_OK, R.string.tag_paid to TAG_INFO)),
    SampleSite(R.string.site_loopcloud, "https://www.loopcloud.com", R.string.site_loopcloud_domain, R.string.site_loopcloud_how,
        listOf(R.string.tag_royalty_free to TAG_OK, R.string.tag_paid to TAG_INFO)),
    SampleSite(R.string.site_drumkits, "https://www.reddit.com/r/Drumkits", R.string.site_drumkits_domain, R.string.site_drumkits_how,
        listOf(R.string.tag_caution to TAG_WARN), caution = true),
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SoundsScreen(nav: NavHostController, studio: StudioViewModel) {
    val names = stringArrayResource(R.array.sound_names).toList()
    val library by studio.librarySounds.collectAsState()
    val state by studio.state.collectAsState()
    val message by studio.messages.collectAsState()
    val uri = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    var padPickFor by remember { mutableStateOf<UserSound?>(null) }
    var deleteFor by remember { mutableStateOf<UserSound?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) studio.importSound(u, null)
    }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); studio.consumeMessage() }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.nav_sounds), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                    Text(stringResource(R.string.sounds_subtitle), fontSize = 12.sp, color = BL.Muted)
                }

                // My sounds
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BL.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.my_sounds), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                        Row(
                            Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(BL.Lime)
                                .clickable(enabled = !state.importing, role = Role.Button) { picker.launch(AUDIO_MIME_TYPES) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.importing) {
                                CircularProgressIndicator(color = BL.OnLime, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Text(stringResource(R.string.importing), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
                            } else {
                                Icon(AppIcons.Plus, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(16.dp))
                                Text(stringResource(R.string.import_file), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
                            }
                        }
                    }
                    if (library.isEmpty()) Text(stringResource(R.string.my_sounds_empty), fontSize = 12.sp, color = BL.Disabled)
                    library.forEach { s ->
                        val used = studio.padsUsing(s.id)
                        Row(
                            Modifier.fillMaxWidth().border(width = 0.dp, color = Color.Transparent)
                                .combinedClickable(onClick = { studio.previewSound(s.id) }, onLongClick = { deleteFor = s }, onLongClickLabel = stringResource(R.string.delete))
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val listen = stringResource(R.string.cd_preview_sound, s.name)
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(BL.SurfaceVariant)
                                    .clickable(role = Role.Button, onClickLabel = listen) { studio.previewSound(s.id) }
                                    .semantics { contentDescription = listen },
                                contentAlignment = Alignment.Center,
                            ) { Icon(AppIcons.Play, contentDescription = null, tint = BL.Text, modifier = Modifier.size(16.dp)) }
                            Column(Modifier.weight(1f)) {
                                Text(s.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = BL.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (used.isEmpty()) stringResource(R.string.sound_meta_unused, s.seconds)
                                    else stringResource(R.string.sound_meta_used, s.seconds, used.joinToString(", ")),
                                    fontSize = 12.sp, color = BL.Muted,
                                )
                            }
                            Box(
                                Modifier.height(36.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, BL.OutlineStrong, RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) { padPickFor = s }.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(stringResource(R.string.put_on_pad), fontSize = 12.sp, color = BL.Text) }
                        }
                    }
                    Text(stringResource(R.string.import_formats, AudioDecoder.MAX_SECONDS), fontSize = 11.sp, color = BL.Disabled)
                }

                // Built-in kit
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.builtin_kit), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
                    KitGrid(names, selected = -1, showDots = true) { studio.audition(it) }
                }

                // Where to get samples
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.get_samples), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
                    Text(stringResource(R.string.get_samples_help), fontSize = 12.sp, lineHeight = 18.sp, color = BL.Muted)
                    SITES.forEach { site ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BL.Surface)
                                .border(1.dp, if (site.caution) BL.Orange.copy(alpha = 0.5f) else BL.Outline, RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_site)) { uri.openUri(site.url) }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(site.name), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                                Text(stringResource(site.domain), fontSize = 12.sp, color = BL.Lime, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(AppIcons.External, contentDescription = null, tint = BL.Muted, modifier = Modifier.size(16.dp))
                            }
                            Text(stringResource(site.how), fontSize = 12.sp, color = BL.Muted)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                site.tags.forEach { (label, kind) ->
                                    val (bg, fg) = when (kind) {
                                        TAG_OK -> BL.Lime.copy(alpha = 0.14f) to BL.Lime
                                        TAG_WARN -> BL.Orange.copy(alpha = 0.14f) to Color(0xFFFF8A5C)
                                        else -> BL.SurfaceVariant to BL.Muted
                                    }
                                    Text(
                                        stringResource(label), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg,
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            MainBottomNav(nav, 3)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }

    padPickFor?.let { s ->
        studio.ensureProject()
        val p = state.project
        if (p != null) {
            PadPickerDialog(studio, p, onPick = { slot -> studio.assignSlot(slot, s.id); padPickFor = null }, onDismiss = { padPickFor = null })
        }
    }
    deleteFor?.let { s ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            containerColor = BL.Surface,
            title = { Text(stringResource(R.string.delete_sound_title)) },
            text = { Text(stringResource(R.string.delete_sound_message, s.name)) },
            confirmButton = { TextButton(onClick = { studio.deleteSound(s.id); deleteFor = null }) { Text(stringResource(R.string.delete), color = BL.Orange) } },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
