package com.beatlab.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatlab.app.R
import com.beatlab.app.ui.theme.BL
import kotlin.math.roundToInt

private data class TutorialStep(val title: Int, val body: Int, val target: (TutorialTargets) -> Rect)

/** First-run coach marks over the sequencer: spotlight + explanation card. */
@Composable
fun TutorialOverlay(targets: TutorialTargets, onSkip: () -> Unit, onFinish: () -> Unit) {
    val steps = remember {
        listOf(
            TutorialStep(R.string.tut1_title, R.string.tut1_body) { it.transport },
            TutorialStep(R.string.tut2_title, R.string.tut2_body) { it.grid },
            TutorialStep(R.string.tut3_title, R.string.tut3_body) { it.labels },
            TutorialStep(R.string.tut4_title, R.string.tut4_body) { it.tabs },
        )
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val step = steps[index]
    val spot = step.target(targets).translate(-origin).inflate(with(density) { 6.dp.toPx() })

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            // Swallow touches so the studio underneath is not edited during the tour.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        val heightPx = with(density) { maxHeight.toPx() }
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(Color(0xC708090C))
            if (spot.width > 0) {
                val r = CornerRadius(18.dp.toPx())
                drawRoundRect(Color.Black, spot.topLeft, Size(spot.width, spot.height), r, blendMode = BlendMode.Clear)
                drawRoundRect(BL.Lime, spot.topLeft, Size(spot.width, spot.height), r, style = Stroke(2.dp.toPx()))
            }
        }
        // Card below the spotlight if there is room, else above it.
        val cardHeightPx = with(density) { 290.dp.toPx() }
        val margin = with(density) { 16.dp.toPx() }
        val y = if (spot.bottom + margin + cardHeightPx < heightPx) spot.bottom + margin
        else (spot.top - margin - cardHeightPx).coerceAtLeast(margin)

        Column(
            Modifier
                .offset { IntOffset(0, y.roundToInt()) }
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(BL.Text)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.tut_counter, index + 1, steps.size), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A6300), modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.skip), fontSize = 13.sp, color = Color(0xFF555A66),
                    modifier = Modifier.clickable(role = Role.Button, onClick = onSkip).padding(vertical = 6.dp, horizontal = 4.dp),
                )
            }
            Text(stringResource(step.title), fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, color = BL.OnLime)
            Text(stringResource(step.body), fontSize = 14.sp, lineHeight = 22.sp, color = Color(0xFF3A3F4A))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.indices.forEach { i ->
                        Box(Modifier.width(if (i == index) 20.dp else 8.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (i == index) BL.OnLime else Color(0xFFC9CCD3)))
                    }
                }
                if (index > 0) {
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFC9CCD3), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { index-- }.padding(horizontal = 16.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) { Text(stringResource(R.string.prev), fontSize = 14.sp, color = BL.OnLime) }
                    Box(Modifier.size(8.dp))
                }
                val last = index == steps.lastIndex
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(BL.OnLime)
                        .clickable(role = Role.Button) { if (last) onFinish() else index++ }.padding(horizontal = 18.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    Text(stringResource(if (last) R.string.tut_start_mission else R.string.next), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (last) BL.Lime else BL.Text)
                }
            }
        }
    }
}
