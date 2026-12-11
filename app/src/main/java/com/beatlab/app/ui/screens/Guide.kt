package com.beatlab.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatlab.app.R
import com.beatlab.app.learn.GuideKind
import com.beatlab.app.learn.GuideStep
import com.beatlab.app.learn.GuideTarget
import com.beatlab.app.ui.components.AppIcons
import com.beatlab.app.ui.theme.BL

/** Where each guide target sits on screen, plus a requester to scroll it into view. */
@OptIn(ExperimentalFoundationApi::class)
class TutorialTargets {
    val rects = mutableStateMapOf<GuideTarget, Rect>()
    val requesters: Map<GuideTarget, BringIntoViewRequester> = GuideTarget.entries.associateWith { BringIntoViewRequester() }

    val transport: Rect get() = rects[GuideTarget.TRANSPORT] ?: Rect.Zero
    val grid: Rect get() = rects[GuideTarget.GRID] ?: Rect.Zero
    val labels: Rect get() = rects[GuideTarget.LABELS] ?: Rect.Zero
    val tabs: Rect get() = rects[GuideTarget.TABS] ?: Rect.Zero

    suspend fun bringIntoView(target: GuideTarget) {
        if (target != GuideTarget.NONE && target != GuideTarget.TABS) requesters[target]?.bringIntoView()
    }
}

/** Marks a composable as a guide target: records its bounds and lets the guide scroll to it. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.guideTarget(targets: TutorialTargets, target: GuideTarget): Modifier =
    this
        .bringIntoViewRequester(targets.requesters.getValue(target))
        .onGloballyPositioned { targets.rects[target] = it.boundsInRoot() }

/** Pulsing outline around the current target. Draws only: touches pass through to the studio. */
@Composable
fun GuideHighlight(rect: Rect, origin: Offset) {
    if (rect.width <= 0f) return
    val transition = rememberInfiniteTransition(label = "guide")
    val alpha by transition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "alpha")
    Canvas(Modifier.fillMaxSize()) {
        val pad = 4.dp.toPx()
        val r = rect.translate(-origin).inflate(pad)
        drawRoundRect(
            BL.Lime.copy(alpha = alpha), topLeft = r.topLeft, size = Size(r.width, r.height),
            cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(3.dp.toPx()),
        )
    }
}

/** Lesson card docked above the studio tabs. The studio stays fully usable while it is open. */
@Composable
fun GuidePanel(
    kind: GuideKind,
    index: Int,
    steps: List<GuideStep>,
    taskDone: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val step = steps[index]
    val last = index == steps.lastIndex
    Column(
        Modifier
            .fillMaxWidth()
            .background(BL.SurfaceDim)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(BL.Text).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        if (kind == GuideKind.SEQUENCER) R.string.guide_seq_counter else R.string.guide_pad_counter,
                        index + 1, steps.size,
                    ),
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A6300), modifier = Modifier.weight(1f),
                )
                val closeLabel = stringResource(R.string.guide_close)
                Box(
                    Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = closeLabel, onClick = onClose)
                        .semantics { contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Close, contentDescription = null, tint = Color(0xFF555A66), modifier = Modifier.size(18.dp)) }
            }
            Column(Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(step.title), fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
                Text(stringResource(step.body), fontSize = 13.sp, lineHeight = 20.sp, color = Color(0xFF3A3F4A))
            }
            if (step.task != null) {
                val doneText = stringResource(R.string.guide_task_done)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (taskDone) BL.Lime else Color(0xFFE6E8EC))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (taskDone) BL.OnLime else Color.Transparent)
                            .border(2.dp, if (taskDone) BL.OnLime else Color(0xFF9AA0AE), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (taskDone) Icon(AppIcons.Check, contentDescription = null, tint = BL.Lime, modifier = Modifier.size(12.dp)) }
                    Text(
                        if (taskDone) "$doneText ${stringResource(step.task)}" else stringResource(R.string.guide_try, stringResource(step.task)),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.OnLime,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    steps.indices.forEach { i ->
                        Box(
                            Modifier.width(if (i == index) 16.dp else 6.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (i <= index) BL.OnLime else Color(0xFFC9CCD3)),
                        )
                    }
                }
                if (index > 0) {
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFC9CCD3), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button, onClick = onPrev).padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.prev), fontSize = 14.sp, color = BL.OnLime) }
                    Box(Modifier.width(8.dp))
                }
                val ready = step.task == null || taskDone
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (ready) BL.OnLime else Color(0xFFC9CCD3))
                        .clickable(role = Role.Button, onClick = onNext).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(
                            when {
                                last -> R.string.guide_finish
                                ready -> R.string.next
                                else -> R.string.guide_skip_step
                            },
                        ),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (ready) BL.Lime else BL.OnLime,
                    )
                }
            }
        }
    }
}

/** Small banner offering a guide the first time a tool is opened. */
@Composable
fun GuideOffer(text: String, onStart: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clip(RoundedCornerShape(14.dp))
            .background(BL.Lime.copy(alpha = 0.12f)).border(1.dp, BL.Lime.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Bulb, contentDescription = null, tint = BL.Lime, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 13.sp, color = BL.Text, modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 12.dp))
        Box(
            Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(BL.Lime)
                .clickable(role = Role.Button, onClick = onStart).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.guide_start), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BL.OnLime) }
        val later = stringResource(R.string.guide_later)
        Box(
            Modifier.size(44.dp).clickable(role = Role.Button, onClickLabel = later, onClick = onDismiss).semantics { contentDescription = later },
            contentAlignment = Alignment.Center,
        ) { Icon(AppIcons.Close, contentDescription = null, tint = BL.Muted, modifier = Modifier.size(16.dp)) }
    }
}
