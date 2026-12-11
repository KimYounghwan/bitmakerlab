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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavHostController
import com.beatlab.app.R
import com.beatlab.app.learn.LearnViewModel
import com.beatlab.app.learn.MISSION_STEPS
import com.beatlab.app.learn.MissionStatus
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.Routes
import com.beatlab.app.ui.components.AppIcons
import com.beatlab.app.ui.components.IconSquareButton
import com.beatlab.app.ui.components.PrimaryButton
import com.beatlab.app.ui.components.ProgressBar
import com.beatlab.app.ui.components.SecondaryButton
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont

// ---------------------------------------------------------------------------------------
// 07 Course map
// ---------------------------------------------------------------------------------------

@Composable
fun LearnScreen(nav: NavHostController, learn: LearnViewModel) {
    val course by learn.course.collectAsState()
    val progress by learn.progress.collectAsState()
    val courseNames = stringArrayResource(R.array.course_names)
    val courseSubs = stringArrayResource(R.array.course_subtitles)
    val list = learn.allMissions.filter { it.course == course }
    val done = list.count { progress.results.containsKey(it.id) }
    val unlocked = learn.courseUnlocked(course)
    val indents = listOf(0, 56, 112, 112, 56, 0)

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nav_learn), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                Pill(AppIcons.Flame, stringResource(R.string.streak_format, learn.streak()), Color(0xFFFF8A5C))
                Box(Modifier.width(8.dp))
                Pill(AppIcons.Star, stringResource(R.string.xp_format, progress.xp), BL.Gold)
            }
            // Hands-on tool guides, for people who have never used a sequencer or pads.
            Text(stringResource(R.string.tools_title), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGuideCard(
                    stringResource(R.string.tool_seq_title), stringResource(R.string.tool_seq_desc),
                    "seq" in progress.guides, Modifier.weight(1f),
                ) { nav.navigate(Routes.studio(0, "seq")) }
                ToolGuideCard(
                    stringResource(R.string.tool_pads_title), stringResource(R.string.tool_pads_desc),
                    "pads" in progress.guides, Modifier.weight(1f),
                ) { nav.navigate(Routes.studio(1, "pads")) }
            }
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(BL.Surface).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 3) {
                    val sel = c == course
                    Column(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(11.dp)).background(if (sel) BL.Lime else Color.Transparent)
                            .clickable(role = Role.Tab) { learn.selectCourse(c) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(courseNames[c], fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (sel) BL.OnLime else BL.Muted)
                        Text(courseSubs[c], fontSize = 11.sp, color = if (sel) BL.OnLime.copy(alpha = 0.8f) else BL.Muted.copy(alpha = 0.8f))
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BL.Surface).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row {
                    Text(stringResource(R.string.course_title, courseNames[course], courseSubs[course]), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.course_count, done, list.size), fontSize = 12.sp, color = BL.Muted, fontFamily = NumberFont)
                }
                ProgressBar(done / list.size.coerceAtLeast(1).toFloat(), Modifier.fillMaxWidth())
                val badge = list.lastOrNull()?.badge.orEmpty()
                Text(
                    if (unlocked) stringResource(R.string.course_note_open, badge) else stringResource(R.string.course_note_locked, courseNames[(course - 1).coerceAtLeast(0)]),
                    fontSize = 12.sp, color = BL.Muted,
                )
            }

            list.forEachIndexed { i, m ->
                val status = learn.status(m)
                val result = progress.results[m.id]
                Row(
                    Modifier.padding(start = indents[i % indents.size].dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val (bg, fg) = when {
                        status == MissionStatus.DONE -> BL.Lime to BL.OnLime
                        status == MissionStatus.CURRENT -> BL.Text to BL.OnLime
                        m.boss -> BL.GoldDim to BL.Gold
                        else -> BL.Cell to BL.Disabled
                    }
                    val ring = when {
                        status == MissionStatus.CURRENT -> BL.Lime
                        m.boss -> BL.Gold
                        else -> Color.Transparent
                    }
                    val cd = stringResource(
                        when (status) { MissionStatus.DONE -> R.string.cd_mission_done; MissionStatus.CURRENT -> R.string.cd_mission_start; else -> R.string.cd_mission_locked },
                        m.title,
                    )
                    Box(
                        Modifier.size(60.dp)
                            .shadow(if (status == MissionStatus.CURRENT) 10.dp else 0.dp, CircleShape, ambientColor = BL.Lime, spotColor = BL.Lime)
                            .clip(CircleShape).background(bg).border(3.dp, ring, CircleShape)
                            .clickable(enabled = status != MissionStatus.LOCKED, role = Role.Button) { nav.navigate(Routes.mission(m.id)) }
                            .semantics { contentDescription = cd },
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = when {
                            status == MissionStatus.DONE -> AppIcons.Check
                            status == MissionStatus.CURRENT -> AppIcons.Play
                            m.boss -> AppIcons.Trophy
                            else -> AppIcons.Lock
                        }
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val tag = if (m.boss) stringResource(R.string.boss_mission) else stringResource(R.string.mission_n, m.order)
                        Text(
                            if (status == MissionStatus.CURRENT) stringResource(R.string.in_progress_format, tag) else tag,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            color = when { status == MissionStatus.CURRENT -> BL.Lime; m.boss -> BL.Gold; else -> BL.Muted },
                        )
                        Text(m.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (status == MissionStatus.LOCKED && !m.boss) BL.Muted else BL.Text)
                        Text(
                            if (result != null) "★".repeat(result.stars) + "☆".repeat(3 - result.stars) + "  " + m.desc
                            else stringResource(R.string.mission_reward, m.desc, m.xp),
                            fontSize = 12.sp, color = BL.Muted,
                        )
                    }
                }
            }
        }
        MainBottomNav(nav, 2)
    }
}

@Composable
private fun ToolGuideCard(title: String, desc: String, done: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(BL.Surface)
            .border(1.dp, if (done) BL.Outline else BL.Lime.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (done) AppIcons.Check else AppIcons.Bulb, contentDescription = null, tint = BL.Lime, modifier = Modifier.size(18.dp))
            Text(
                stringResource(if (done) R.string.tool_done else R.string.tool_new), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = if (done) BL.Muted else BL.Lime, modifier = Modifier.padding(start = 6.dp),
            )
        }
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text)
        Text(desc, fontSize = 12.sp, lineHeight = 17.sp, color = BL.Muted)
    }
}

@Composable
private fun Pill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(BL.Surface).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ---------------------------------------------------------------------------------------
// 08 Mission
// ---------------------------------------------------------------------------------------

@Composable
fun MissionScreen(nav: NavHostController, learn: LearnViewModel, studio: StudioViewModel, id: String) {
    LaunchedEffect(id) { learn.start(id) }
    DisposableEffect(Unit) { onDispose { learn.stopPreview() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { learn.stopPreview() }
    val session by learn.session.collectAsState()
    val conditions by learn.conditions.collectAsState()
    val s = session ?: return
    if (s.mission.id != id) return
    val m = s.mission
    val names = stringArrayResource(R.array.sound_names)
    val result = learn.result()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconSquareButton(AppIcons.Close, stringResource(R.string.cd_exit_mission)) { nav.popBackStack() }
                val (doneCount, totalCount) = when (m.type) {
                    "pattern" -> (result?.correct ?: 0) to (result?.total ?: 1)
                    "bpm" -> s.heardTempos.size to m.tempos.size
                    else -> conditions.count { it } to conditions.size.coerceAtLeast(1)
                }
                ProgressBar(doneCount / totalCount.coerceAtLeast(1).toFloat(), Modifier.weight(1f), height = 12.dp)
                Text("$doneCount/$totalCount", fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = NumberFont, color = BL.Text)
            }

            // Coach bubble
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(BL.Lime), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Headphones, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(24.dp))
                }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
                        .background(BL.Surface).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tag = if (m.boss) stringResource(R.string.boss_mission) else stringResource(R.string.mission_n, m.order)
                    Text(stringResource(R.string.mission_tag, tag, m.title), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BL.Lime)
                    Text(m.coach, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                    if (s.hintVisible) Text(m.hint, fontSize = 13.sp, lineHeight = 20.sp, color = BL.Gold)
                }
            }

            when (m.type) {
                "pattern", "bpm" -> {
                    // Checklist per track
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (m.type == "pattern") {
                            m.tracks.forEachIndexed { r, t ->
                                val ok = result?.rowsOk?.getOrNull(r) == true
                                CheckRow(stringResource(R.string.track_target, names[t.sound], t.target.joinToString(" · ") { "${it + 1}" }), ok)
                            }
                        } else {
                            m.tempos.forEach { tempo -> CheckRow(stringResource(R.string.listen_at, tempo), tempo in s.heardTempos) }
                        }
                    }
                    MissionGrid(learn, s.grid, m, names.toList(), editable = m.type == "pattern")
                    if (m.type == "bpm") {
                        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            m.tempos.forEach { tempo ->
                                val sel = s.tempo == tempo
                                Box(
                                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (sel) BL.Lime else BL.Surface)
                                        .clickable(role = Role.RadioButton) { learn.setTempo(tempo) },
                                    contentAlignment = Alignment.Center,
                                ) { Text("$tempo BPM", fontFamily = NumberFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (sel) BL.OnLime else BL.Text) }
                            }
                        }
                    }
                }
                else -> {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        m.conditions.forEachIndexed { i, c -> CheckRow(c.label, conditions.getOrNull(i) == true) }
                        Box(Modifier.height(6.dp))
                        SecondaryButton(stringResource(R.string.open_studio), Modifier.fillMaxWidth()) {
                            studio.ensureProject()
                            nav.navigate(Routes.studio(0))
                        }
                        Text(stringResource(R.string.studio_mission_help), fontSize = 12.sp, color = BL.Muted)
                    }
                }
            }
        }

        // Bottom actions
        val canComplete = learn.canComplete()
        if (canComplete) {
            Text(
                stringResource(R.string.mission_ready), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Lime,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                    .background(BL.Lime.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconSquareButton(AppIcons.Bulb, stringResource(R.string.cd_hint), tint = BL.Gold, background = BL.Surface, size = 56.dp) { learn.showHint() }
            if (m.type != "studio") {
                IconSquareButton(
                    if (s.playing) AppIcons.Pause else AppIcons.Play, stringResource(R.string.cd_preview),
                    background = BL.Surface, size = 56.dp,
                ) { learn.togglePreview() }
            }
            if (canComplete) {
                PrimaryButton(stringResource(R.string.mission_complete), Modifier.weight(1f)) {
                    if (learn.complete() != null) nav.navigate(Routes.CLEAR) { popUpTo(Routes.LEARN) }
                }
            } else {
                val text = when (m.type) {
                    "pattern" -> if ((result?.wrong ?: 0) > 0) stringResource(R.string.remove_wrong, result?.wrong ?: 0) else stringResource(R.string.cells_left, result?.remaining ?: 0)
                    "bpm" -> stringResource(R.string.listen_both)
                    else -> stringResource(R.string.conditions_left, conditions.count { !it })
                }
                Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(16.dp)).background(BL.SurfaceVariant), contentAlignment = Alignment.Center) {
                    Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
                }
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, ok: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(BL.SurfaceDim).padding(horizontal = 12.dp)
            .semantics { stateDescription = if (ok) "done" else "todo" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(if (ok) BL.Lime else Color.Transparent).border(2.dp, if (ok) BL.Lime else Color(0xFF3A3D47), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (ok) Icon(AppIcons.Check, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(12.dp)) }
        Text(label, fontSize = 14.sp, color = if (ok) BL.Muted else BL.Text)
    }
}

@Composable
private fun MissionGrid(learn: LearnViewModel, grid: List<List<Boolean>>, m: com.beatlab.app.model.Mission, names: List<String>, editable: Boolean) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(start = 66.dp)) {
            for (i in 0 until MISSION_STEPS) {
                Text("${i + 1}", fontSize = 10.sp, color = BL.Disabled, fontFamily = NumberFont, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        m.tracks.forEachIndexed { r, t ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(width = 58.dp, height = 52.dp).clip(RoundedCornerShape(10.dp)).background(BL.Surface), contentAlignment = Alignment.Center) {
                    Text(names[t.sound], fontSize = 13.sp, color = BL.Text, maxLines = 1)
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until MISSION_STEPS) {
                        val want = i in t.target
                        val on = grid.getOrNull(r)?.getOrNull(i) == true
                        val bg = when {
                            on && want -> BL.Lime
                            on -> BL.Orange
                            i % 4 == 0 -> Color(0xFF23262F)
                            else -> Color(0xFF1A1C23)
                        }
                        val cd = stringResource(R.string.cd_step, names[t.sound], i + 1)
                        Box(
                            Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(9.dp)).background(bg)
                                .then(if (want && !on && editable) Modifier.dashedBorder() else Modifier)
                                .clickable(enabled = editable, role = Role.Button) { learn.toggle(r, i) }
                                .semantics { contentDescription = cd; stateDescription = if (on) "on" else "off" },
                        )
                    }
                }
            }
        }
        if (editable) {
            Row(Modifier.padding(start = 66.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(12.dp).dashedBorder(3.dp))
                    Text(stringResource(R.string.legend_target), fontSize = 11.sp, color = BL.Muted)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(BL.Orange))
                    Text(stringResource(R.string.legend_wrong), fontSize = 11.sp, color = BL.Muted)
                }
            }
        }
    }
}

private fun Modifier.dashedBorder(radius: androidx.compose.ui.unit.Dp = 9.dp): Modifier = this.drawBehind {
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
        width = 2.dp.toPx(),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
    )
    drawRoundRect(BL.Lime, style = stroke, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius.toPx()))
}

// ---------------------------------------------------------------------------------------
// 09 Clear
// ---------------------------------------------------------------------------------------

@Composable
fun ClearScreen(nav: NavHostController, learn: LearnViewModel, studio: StudioViewModel) {
    val clear by learn.lastClear.collectAsState()
    val progress by learn.progress.collectAsState()
    val r = clear ?: return
    val m = r.mission
    val courseList = learn.allMissions.filter { it.course == m.course }
    val done = courseList.count { progress.results.containsKey(it.id) }
    val next = learn.nextMission()
    val courseNames = stringArrayResource(R.array.course_names)
    val newProjectName = stringResource(R.string.mission_project_name, m.title)

    Column(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF1E2510), BL.Bg), radius = 900f, center = androidx.compose.ui.geometry.Offset(540f, 380f)))
            .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 3) {
                Icon(
                    AppIcons.Star, contentDescription = null,
                    tint = if (i < r.stars) BL.Gold else Color(0xFF3A3D47),
                    modifier = Modifier.size(if (i == 1) 88.dp else 64.dp),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val tag = if (m.boss) stringResource(R.string.boss_mission) else stringResource(R.string.mission_n, m.order)
            Text(stringResource(R.string.cleared_tag, tag), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.Lime)
            Text(stringResource(R.string.cleared_title, m.title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BL.Text, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(stringResource(R.string.stars_got, r.stars), fontSize = 14.sp, color = BL.Muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBox("+${r.xpGained}", "XP", BL.Gold, Modifier.weight(1f))
            StatBox("${r.accuracy}%", stringResource(R.string.accuracy), BL.Text, Modifier.weight(1f))
            StatBox("%d:%02d".format(r.seconds / 60, r.seconds % 60), stringResource(R.string.time_taken), BL.Text, Modifier.weight(1f))
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(BL.Surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row {
                Text(stringResource(R.string.course_progress, courseNames[m.course]), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.Text, modifier = Modifier.weight(1f))
                Text("$done / ${courseList.size}", fontSize = 13.sp, color = BL.Muted, fontFamily = NumberFont)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                courseList.forEach { cm ->
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (progress.results.containsKey(cm.id)) BL.Lime else Color(0xFF3A3D47)))
                }
            }
            if (m.boss && m.badge != null) {
                Text(stringResource(R.string.badge_earned, m.badge), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Gold)
            } else if (next != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (next.boss) BL.GoldDim else BL.SurfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(if (next.boss) AppIcons.Trophy else AppIcons.Play, contentDescription = null, tint = if (next.boss) BL.Gold else BL.Text, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(stringResource(if (next.boss) R.string.next_boss else R.string.next_mission, next.title), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                        if (next.boss && next.badge != null) Text(stringResource(R.string.next_boss_reward, next.badge), fontSize = 12.sp, color = BL.Muted)
                    }
                }
            }
        }
        Box(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(stringResource(R.string.next_mission_button), Modifier.fillMaxWidth()) {
                if (next != null) nav.navigate(Routes.mission(next.id)) { popUpTo(Routes.LEARN) }
                else nav.navigate(Routes.LEARN) { popUpTo(Routes.LEARN) { inclusive = true } }
            }
            if (m.type != "studio") {
                SecondaryButton(stringResource(R.string.save_as_beat), Modifier.fillMaxWidth()) {
                    learn.missionAsProject(newProjectName)?.let { studio.adoptProject(it) }
                    nav.navigate(Routes.studio(0)) { popUpTo(Routes.HOME) }
                }
            }
        }
    }
}

@Composable
private fun StatBox(value: String, label: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(BL.Surface).padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, fontFamily = NumberFont, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 12.sp, color = BL.Muted)
    }
}
