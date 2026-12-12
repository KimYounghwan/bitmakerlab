package com.beatlab.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavHostController
import com.beatlab.app.learn.GuideKind
import com.beatlab.app.learn.GuideTarget
import com.beatlab.app.learn.Guides
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import com.beatlab.app.R
import com.beatlab.app.learn.LearnViewModel
import com.beatlab.app.model.Project
import com.beatlab.app.studio.StudioState
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.Routes
import com.beatlab.app.ui.components.AppIcons
import com.beatlab.app.ui.components.Card
import com.beatlab.app.ui.components.Dot
import com.beatlab.app.ui.components.IconSquareButton
import com.beatlab.app.ui.components.Knob
import com.beatlab.app.ui.components.StudioTabs
import com.beatlab.app.ui.goMain
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont
import kotlin.math.roundToInt

@Composable
fun StudioScreen(nav: NavHostController, studio: StudioViewModel, learn: LearnViewModel, initialTab: Int, guideArg: String? = null) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val state by studio.state.collectAsState()
    val progress by learn.progress.collectAsState()
    val message by studio.messages.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val targets = remember { TutorialTargets() }
    var tutorialOpen by rememberSaveable { mutableStateOf(!progress.tutorialDone && guideArg.isNullOrEmpty()) }
    var offersDismissed by rememberSaveable { mutableStateOf(setOf<String>()) }
    var contentOrigin by remember { mutableStateOf(Offset.Zero) }

    // A guide requested from the learn screen.
    LaunchedEffect(guideArg) {
        GuideKind.fromId(guideArg)?.let { kind ->
            tab = kind.tab
            studio.startGuide(kind)
        }
    }
    val guide = state.guide
    val guideSteps = guide?.let { Guides.steps(it) }
    val guideStep = guideSteps?.getOrNull(state.guideStep)
    LaunchedEffect(guide, state.guideStep) {
        if (guide != null && guideStep != null) {
            if (tab != guide.tab && guideStep.target != GuideTarget.TABS) tab = guide.tab
            delay(150)
            targets.bringIntoView(guideStep.target)
        }
    }
    val startGuide: (GuideKind) -> Unit = { kind ->
        tutorialOpen = false
        tab = kind.tab
        studio.startGuide(kind)
    }
    val offer: (GuideKind) -> Boolean = { kind ->
        guide == null && !tutorialOpen && kind.id !in progress.guides && kind.id !in offersDismissed
    }
    val dismissOffer: (GuideKind) -> Unit = { kind -> offersDismissed = offersDismissed + kind.id }

    LaunchedEffect(Unit) {
        studio.ensureProject()
        studio.syncEngine()
    }
    // Audio stops when the app goes to the background: keep the transport UI in step.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { studio.stop() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { studio.syncEngine() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            studio.consumeMessage()
        }
    }

    val project = state.project
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).onGloballyPositioned { contentOrigin = it.boundsInRoot().topLeft }) {
                if (project != null) {
                    val guideUi = GuideUi(startGuide, offer, dismissOffer)
                    when (tab) {
                        0 -> SequencerTab(nav, studio, state, project, targets, guideUi)
                        1 -> PadsTab(nav, studio, state, project, targets, guideUi)
                        2 -> MixerTab(nav, studio, state, project)
                        else -> ArrangeTab(nav, studio, state, project)
                    }
                }
                if (guide != null && guideStep != null && tab == guide.tab && guideStep.target != GuideTarget.TABS) {
                    GuideHighlight(targets.rects[guideStep.target] ?: Rect.Zero, contentOrigin)
                }
            }
            if (guide != null && guideSteps != null && guideStep != null) {
                val done = studio.guideContext()?.let { guideStep.done(it) } ?: false
                GuidePanel(
                    kind = guide, index = state.guideStep, steps = guideSteps, taskDone = done,
                    onPrev = { studio.guidePrev() },
                    onNext = {
                        val wasLast = state.guideStep == guideSteps.lastIndex
                        studio.guideNext()
                        // After the sequencer guide, go straight on to the pads guide if it is new.
                        if (wasLast && guide == GuideKind.SEQUENCER && GuideKind.PADS.id !in progress.guides) startGuide(GuideKind.PADS)
                    },
                    onClose = { studio.closeGuide() },
                )
            }
            Box(Modifier.guideTarget(targets, GuideTarget.TABS)) {
                StudioTabs(tab) { tab = it }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
        if (tutorialOpen && tab == 0 && project != null) {
            TutorialOverlay(
                targets = targets,
                onSkip = { learn.setTutorialDone(); tutorialOpen = false },
                onFinish = {
                    learn.setTutorialDone()
                    startGuide(GuideKind.SEQUENCER)
                },
            )
        }
    }
}

/** Callbacks the studio tabs use to start or offer a guide. */
class GuideUi(
    val start: (GuideKind) -> Unit,
    val shouldOffer: (GuideKind) -> Boolean,
    val dismiss: (GuideKind) -> Unit,
)

@Composable
fun GuideButton(onClick: () -> Unit) {
    IconSquareButton(AppIcons.Bulb, stringResource(R.string.guide_button), tint = BL.Lime, onClick = onClick)
}

/** Header shared by the studio tabs. */
@Composable
fun StudioHeader(nav: NavHostController, title: String, subtitle: String?, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconSquareButton(AppIcons.Back, stringResource(R.string.cd_back)) {
            if (!nav.popBackStack()) nav.navigate(Routes.HOME)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = BL.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = BL.Muted, maxLines = 1)
        }
        trailing()
    }
}

/** Current playhead step, read from the engine once per frame while playing. */
@Composable
fun rememberPlayhead(studio: StudioViewModel, playing: Boolean): Int {
    val step by produceState(-1, playing) {
        if (!playing) { value = -1; return@produceState }
        while (true) {
            withFrameNanos { }
            value = studio.currentStep()
        }
    }
    return step
}

@Composable
fun TransportCard(studio: StudioViewModel, state: StudioState, project: Project, modifier: Modifier = Modifier, targets: TutorialTargets? = null) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BL.Surface).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val playLabel = stringResource(if (state.playing) R.string.cd_stop else R.string.cd_play)
        Box(
            Modifier.then(if (targets != null) Modifier.guideTarget(targets, GuideTarget.PLAY) else Modifier)
                .size(52.dp).clip(CircleShape).background(BL.Lime)
                .clickable(role = Role.Button, onClickLabel = playLabel) { studio.togglePlay() }
                .semantics { contentDescription = playLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (state.playing) AppIcons.Pause else AppIcons.Play, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(22.dp))
        }
        val recLabel = stringResource(R.string.cd_record)
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (state.recording) BL.Orange.copy(alpha = 0.2f) else Color.Transparent)
                .border(1.dp, if (state.recording) BL.Orange else BL.OutlineStrong, CircleShape)
                .clickable(role = Role.Switch, onClickLabel = recLabel) { studio.toggleRecord() }
                .semantics { contentDescription = recLabel; stateDescription = if (state.recording) "on" else "off" },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(BL.Orange))
        }
        Box(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StepButton("−", stringResource(R.string.cd_bpm_down)) { studio.setBpm(project.bpm - 1) }
            Column(Modifier.width(58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(project.bpm.roundToInt().toString(), fontFamily = NumberFont, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                Text("BPM", fontSize = 10.sp, color = BL.Muted, letterSpacing = 1.sp)
            }
            StepButton("+", stringResource(R.string.cd_bpm_up)) { studio.setBpm(project.bpm + 1) }
        }
        IconSquareButton(
            AppIcons.Metronome, stringResource(R.string.cd_metronome),
            tint = if (state.metronome) BL.Lime else BL.Muted, background = BL.SurfaceVariant,
        ) { studio.toggleMetronome() }
    }
}

@Composable
private fun StepButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 36.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).background(BL.SurfaceVariant)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 18.sp, color = BL.Text) }
}

fun cellColor(velocity: Int, step: Int): Color = when {
    velocity > 100 -> BL.Lime
    velocity > 70 -> BL.Lime.copy(alpha = 0.72f)
    velocity > 0 -> BL.Lime.copy(alpha = 0.45f)
    step % 4 == 0 -> BL.CellBeat
    else -> BL.Cell
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SequencerTab(nav: NavHostController, studio: StudioViewModel, state: StudioState, project: Project, targets: TutorialTargets, guideUi: GuideUi) {
    val names = stringArrayResource(R.array.sound_names)
    val patternNames = stringArrayResource(R.array.pattern_letters)
    val playhead = rememberPlayhead(studio, state.playing)
    var soundPickerFor by remember { mutableStateOf<Int?>(null) }
    val pattern = project.patterns[state.editPattern]
    val slotNames = (0 until 16).map { studio.slotName(project, it, names.toList()) }

    LaunchedEffect(playhead) {
        if (playhead >= 0 && state.playing && !state.songMode) studio.setPage(playhead / 8)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StudioHeader(
            nav, project.name,
            stringResource(R.string.seq_subtitle, patternNames[state.editPattern], project.key),
        ) {
            GuideButton { guideUi.start(GuideKind.SEQUENCER) }
            IconSquareButton(AppIcons.Undo, stringResource(R.string.cd_undo), enabled = state.canUndo) { studio.undo() }
            IconSquareButton(AppIcons.Redo, stringResource(R.string.cd_redo), enabled = state.canRedo) { studio.redo() }
        }
        if (guideUi.shouldOffer(GuideKind.SEQUENCER)) {
            GuideOffer(stringResource(R.string.guide_offer_seq), { guideUi.start(GuideKind.SEQUENCER) }, { guideUi.dismiss(GuideKind.SEQUENCER) })
        }
        TransportCard(
            studio, state, project,
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).guideTarget(targets, GuideTarget.TRANSPORT),
            targets,
        )

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(stringResource(R.string.seq_title), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
            for (i in 0 until 3) {
                val sel = i == state.editPattern
                Box(
                    Modifier.size(width = 40.dp, height = 34.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (sel) BL.PatternColors[i] else BL.Surface)
                        .clickable(role = Role.Tab, onClickLabel = stringResource(R.string.cd_pattern, patternNames[i])) { studio.selectPattern(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(patternNames[i], fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (sel) BL.OnLime else BL.Muted) }
            }
            Box(Modifier.width(6.dp))
            Row(Modifier.guideTarget(targets, GuideTarget.PAGES).clip(RoundedCornerShape(10.dp)).background(BL.Surface).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("1–8", "9–16").forEachIndexed { i, label ->
                    val sel = i == state.page
                    Box(
                        Modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).background(if (sel) BL.Lime else Color.Transparent)
                            .clickable(role = Role.Tab) { studio.setPage(i) }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontSize = 12.sp, fontFamily = NumberFont, color = if (sel) BL.OnLime else BL.Muted) }
                }
            }
        }

        // Step grid
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Beat ruler: 4 steps = 1 beat, so each page shows two beats.
            Column(Modifier.padding(start = 66.dp).guideTarget(targets, GuideTarget.BEAT_HEADER), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (b in 0 until 2) {
                        val beat = state.page * 2 + b + 1
                        Text(
                            stringResource(R.string.beat_label, beat), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = BL.Muted, modifier = Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(BL.Surface).padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                Row {
                    for (i in 0 until 8) {
                        val idx = state.page * 8 + i
                        Text(
                            "${idx + 1}", fontSize = 10.sp, fontFamily = NumberFont,
                            fontWeight = if (idx % 4 == 0) FontWeight.Bold else FontWeight.Normal,
                            color = when { idx == playhead -> BL.Lime; idx % 4 == 0 -> BL.Text; else -> BL.Disabled },
                            modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
            Row(Modifier.guideTarget(targets, GuideTarget.GRID), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.guideTarget(targets, GuideTarget.LABELS), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    project.tracks.forEachIndexed { t, track ->
                        val sel = t == state.selectedTrack
                        Row(
                            Modifier.size(width = 58.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).background(BL.Surface)
                                .border(1.dp, if (sel) BL.Lime else BL.Outline, RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = { studio.selectTrack(t); studio.audition(track.sound) },
                                    onLongClick = { soundPickerFor = t },
                                    onLongClickLabel = stringResource(R.string.cd_change_sound),
                                )
                                .padding(horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Dot(if (track.mute) BL.Disabled else BL.SoundColors[track.sound])
                            Text(slotNames[track.sound], fontSize = 11.sp, color = BL.Text, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (t in 0 until 6) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until 8) {
                                val idx = state.page * 8 + i
                                val v = pattern.velocity(t, idx)
                                val cd = stringResource(R.string.cd_step, slotNames[project.tracks[t].sound], idx + 1)
                                Box(
                                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp))
                                        .background(cellColor(v, idx))
                                        .border(2.dp, if (idx == playhead) BL.Text else Color.Transparent, RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = { studio.toggleStep(t, idx) },
                                            onLongClick = { studio.cycleVelocity(t, idx) },
                                        )
                                        .semantics { contentDescription = cd; stateDescription = if (v > 0) "on" else "off" },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Track settings
        val t = state.selectedTrack
        val track = project.tracks[t]
        Card(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp).guideTarget(targets, GuideTarget.SETTINGS).fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.track_settings, slotNames[track.sound]), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.seq_gesture_hint), fontSize = 11.sp, color = BL.Muted)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Knob(stringResource(R.string.knob_volume), "${(track.volume * 100).roundToInt()}", track.volume) { studio.setTrackVolume(t, it) }
                    Knob(stringResource(R.string.knob_pitch), "${track.pitch.roundToInt()}", (track.pitch + 12f) / 24f) { studio.setTrackPitch(t, it * 24f - 12f) }
                    Knob(stringResource(R.string.knob_swing), "${(project.swing * 100).roundToInt()}%", (project.swing - 0.5f) / 0.25f) { studio.setSwing(0.5f + it * 0.25f) }
                    Knob(stringResource(R.string.knob_decay), "${(track.decay * 100).roundToInt()}%", (track.decay - 0.05f) / 0.95f) { studio.setTrackDecay(t, 0.05f + it * 0.95f) }
                }
            }
        }
    }

    soundPickerFor?.let { trackIdx ->
        SoundPickerDialog(
            names = slotNames,
            selected = project.tracks[trackIdx].sound,
            onPick = { studio.setTrackSound(trackIdx, it) },
            onDismiss = { soundPickerFor = null },
        )
    }
}

@Composable
fun SoundPickerDialog(names: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BL.Surface,
        title = { Text(stringResource(R.string.pick_sound), color = BL.Text) },
        text = {
            LazyVerticalGrid(modifier = Modifier.height(380.dp), columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(names.indices.toList()) { i ->
                    val sel = i == selected
                    Row(
                        Modifier.height(44.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) BL.Lime else BL.SurfaceVariant)
                            .clickable(role = Role.RadioButton) { onPick(i) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Dot(BL.SoundColors[i])
                        Text(names[i], fontSize = 13.sp, color = if (sel) BL.OnLime else BL.Text, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done), color = BL.Lime) } },
    )
}
