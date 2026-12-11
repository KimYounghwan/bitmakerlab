package com.beatlab.app.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.beatlab.app.R
import com.beatlab.app.learn.LearnViewModel
import com.beatlab.app.model.Genre
import com.beatlab.app.model.ProjectSummary
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.Routes
import com.beatlab.app.ui.components.AppIcons
import com.beatlab.app.ui.components.IconSquareButton
import com.beatlab.app.ui.components.Chip
import com.beatlab.app.ui.goMain
import com.beatlab.app.ui.theme.BL
import com.beatlab.app.ui.theme.NumberFont

@Composable
fun MainBottomNav(nav: NavHostController, selected: Int) {
    val items: List<Pair<ImageVector, Int>> = listOf(
        AppIcons.Home to R.string.nav_home,
        AppIcons.Grid to R.string.nav_studio,
        AppIcons.School to R.string.nav_learn,
        AppIcons.Music to R.string.nav_sounds,
        AppIcons.Person to R.string.nav_my_beats,
    )
    Row(
        Modifier.fillMaxWidth().height(72.dp).background(BL.SurfaceDim).border(BorderStroke(1.dp, BL.Outline)),
    ) {
        items.forEachIndexed { i, (icon, label) ->
            val color = if (i == selected) BL.Lime else BL.Muted
            Column(
                Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) { if (i != selected) nav.goMain(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                Text(stringResource(label), fontSize = 11.sp, color = color, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun HomeScreen(nav: NavHostController, studio: StudioViewModel, learn: LearnViewModel) {
    val projects by studio.projectsFlow().collectAsState()
    val progress by learn.progress.collectAsState()
    val genres = stringArrayResource(R.array.genre_names)

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append("BEAT")
                        withStyle(SpanStyle(color = BL.Lime)) { append("LAB") }
                    },
                    fontFamily = NumberFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = BL.Text, letterSpacing = 1.sp,
                    modifier = Modifier.weight(1f),
                )
                IconSquareButton(AppIcons.School, stringResource(R.string.cd_tutorial)) { nav.goMain(2) }
            }
            Text(stringResource(R.string.home_title), fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, color = BL.Text)

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BL.Lime)
                    .clickable(role = Role.Button) {
                        studio.newProject(null)
                        nav.navigate(Routes.studio(0))
                    }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_new_beat), color = BL.OnLime, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.home_new_beat_sub), color = BL.OnLime, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Icon(AppIcons.Plus, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(28.dp))
            }

            if ("seq" !in progress.guides || "pads" !in progress.guides) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BL.Lime.copy(alpha = 0.10f))
                        .border(1.dp, BL.Lime.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) {
                            if ("seq" !in progress.guides) nav.navigate(Routes.studio(0, "seq")) else nav.navigate(Routes.studio(1, "pads"))
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(AppIcons.Bulb, contentDescription = null, tint = BL.Lime, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_guide_title), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                        Text(
                            stringResource(if ("seq" !in progress.guides) R.string.home_guide_seq else R.string.home_guide_pads),
                            fontSize = 12.sp, color = BL.Muted,
                        )
                    }
                }
            }

            learn.nextMission()?.let { m ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(BL.Surface)
                        .border(1.dp, BL.Outline, RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { nav.navigate(Routes.mission(m.id)) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).background(BL.Text), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Play, contentDescription = null, tint = BL.OnLime, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.home_next_mission), fontSize = 12.sp, color = BL.Lime, fontWeight = FontWeight.Bold)
                        Text(m.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text)
                    }
                    Text(stringResource(R.string.xp_format, progress.xp), fontSize = 12.sp, color = BL.Gold, fontFamily = NumberFont)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.home_templates), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Muted)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Genre.entries.forEach { g ->
                        Chip(genres[g.ordinal], trailing = g.bpm.toInt().toString()) {
                            studio.newProject(g)
                            nav.navigate(Routes.studio(0))
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_recent), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = BL.Muted, modifier = Modifier.weight(1f))
                    if (projects.isNotEmpty()) {
                        TextButton(onClick = { nav.goMain(4) }) { Text(stringResource(R.string.see_all), color = BL.Lime, fontSize = 13.sp) }
                    }
                }
                if (projects.isEmpty()) {
                    Text(stringResource(R.string.home_no_projects), fontSize = 13.sp, color = BL.Muted)
                }
                projects.take(3).forEach { p -> ProjectRow(p, onOpen = { studio.openProject(p.id); nav.navigate(Routes.studio(0)) }) }
            }
        }
        MainBottomNav(nav, 0)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectRow(p: ProjectSummary, onOpen: () -> Unit, onLongPress: (() -> Unit)? = null) {
    val bars = remember(p.id) { List(5) { i -> 8 + ((p.id.hashCode() shr (i * 3)) and 0xF) } }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BL.Surface)
            .border(1.dp, BL.Outline, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(BL.SurfaceVariant).padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { h -> Box(Modifier.width(4.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(BL.Lime)) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BL.Text, maxLines = 1)
            Text(
                stringResource(R.string.project_meta, p.bpm.toInt(), p.key, p.seconds / 60, p.seconds % 60),
                fontSize = 12.sp, color = BL.Muted, fontFamily = NumberFont,
            )
        }
        Text(
            DateUtils.getRelativeTimeSpanString(p.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
            fontSize = 12.sp, color = BL.Muted,
        )
    }
}

@Composable
fun MyBeatsScreen(nav: NavHostController, studio: StudioViewModel) {
    val projects by studio.projectsFlow().collectAsState()
    var toDelete by remember { mutableStateOf<ProjectSummary?>(null) }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.nav_my_beats), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text)
            Text(stringResource(R.string.my_beats_help), fontSize = 12.sp, color = BL.Muted)
            if (projects.isEmpty()) Text(stringResource(R.string.home_no_projects), fontSize = 13.sp, color = BL.Muted)
            projects.forEach { p ->
                ProjectRow(p, onOpen = { studio.openProject(p.id); nav.navigate(Routes.studio(0)) }, onLongPress = { toDelete = p })
            }
        }
        MainBottomNav(nav, 4)
    }
    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_message, p.name)) },
            confirmButton = { TextButton(onClick = { studio.deleteProject(p.id); toDelete = null }) { Text(stringResource(R.string.delete), color = BL.Orange) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
            containerColor = BL.Surface,
        )
    }
}

/** Audition all 16 built-in sounds. */
@Composable
fun SoundsScreen(nav: NavHostController, studio: StudioViewModel) {
    val names = stringArrayResource(R.array.sound_names)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.nav_sounds), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BL.Text)
            Text(stringResource(R.string.sounds_help), fontSize = 12.sp, color = BL.Muted)
            LazyVerticalGrid(columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(names.indices.toList()) { i ->
                    Row(
                        Modifier
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(BL.Surface)
                            .clickable(role = Role.Button) { studio.audition(i) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(BL.SoundColors[i]))
                        Text(names[i], fontSize = 14.sp, color = BL.Text, modifier = Modifier.weight(1f))
                        Icon(AppIcons.Play, contentDescription = null, tint = BL.Muted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        MainBottomNav(nav, 3)
    }
}
