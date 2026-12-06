package com.atian.handpanmr.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.ScrollIndicator
import com.pico.spatial.ui.design.ScrollIndicatorDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.AttachmentPanelStyle
import com.pico.spatial.ui.foundation.customscoll.rememberSpatialScrollBehavior
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight

private val ink = Color(0xFF111315)
private val glassTint = Color(0xCCF3F6F7)
private val controlFill = Color(0x66FFFFFF)
private val selectedFill = Color(0xFFD6DEE3)
private val ruleColor = Color(0x24131518)
private val controlShape = RoundedCornerShape(14.dp)
private val glassRadius = 26.dp
private val glassShape = RoundedCornerShape(glassRadius)

internal val glassPanelStyle = AttachmentPanelStyle(
    backgroundMaterial = Material.Regular,
    cornerRadius = glassRadius,
    highlight = MaterialHighlight.Hidden,
)

@Composable
internal fun GlassPanel(
    modifier: Modifier,
    notice: String?,
    expanded: Boolean,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier.clip(glassShape).background(glassTint)
            .border(1.dp, Color(0xB3FFFFFF), glassShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("浮音", modifier = Modifier.weight(1f), color = ink,
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            actions()
        }
        if (notice != null) Text(notice, color = ink, fontSize = 12.sp)
        if (expanded) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(ruleColor))
            content()
        }
    }
}

@Composable
internal fun GlassAction(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        modifier = modifier,
        size = ButtonDefaults.Min,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) selectedFill else controlFill,
            contentColor = ink,
        ),
    ) {
        Text(label, color = ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun PlacementControls(
    preset: PanPlacement,
    isDragging: Boolean,
    onPreset: (PanPlacement) -> Unit,
    onNudgeDepth: (Float) -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PanPlacement.entries.forEach { item ->
                GlassAction(item.title, Modifier.weight(1f), selected = preset == item) { onPreset(item) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassAction("拉近", Modifier.weight(1f)) { onNudgeDepth(0.025f) }
            GlassAction("推远", Modifier.weight(1f)) { onNudgeDepth(-0.025f) }
            GlassAction("复位", Modifier.weight(1f), onClick = onReset)
        }
        Text(if (isDragging) "松手固定" else "捏住盘沿的把手拖动", color = ink, fontSize = 12.sp)
    }
}

@Composable
internal fun DesignControls(
    layout: PanLayout,
    onLayout: (PanLayout) -> Unit,
    skin: PanSkin,
    onSkin: (PanSkin) -> Unit,
    notation: PanNotation,
    onNotation: (PanNotation) -> Unit,
    trailEnabled: Boolean,
    onTrailToggle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PanLayout.entries.forEach { item ->
                GlassAction(item.title, selected = layout == item) { onLayout(item) }
            }
        }
        PanSkin.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { item ->
                    GlassAction(item.title, Modifier.weight(1f), selected = skin == item) { onSkin(item) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PanNotation.entries.forEach { option ->
                GlassAction(option.title, Modifier.weight(1f), selected = notation == option) { onNotation(option) }
            }
        }
        GlassAction(
            if (trailEnabled) "指尖轨迹 · 开" else "指尖轨迹 · 关",
            modifier = Modifier.fillMaxWidth(),
            selected = trailEnabled,
            onClick = onTrailToggle,
        )
    }
}

@Composable
internal fun PracticePanel(
    practice: Practice,
    step: Int,
    notation: PanNotation,
    onFreePlay: () -> Unit,
    onSeek: (Int) -> Unit,
) {
    val total = practice.steps.size
    val start = scorePageStart(step, total)
    val end = (start + NOTES_PER_SCORE_PAGE).coerceAtMost(total)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(practice.title.removeSurrounding("《", "》"), modifier = Modifier.weight(1f),
                color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            GlassAction("自由演奏", onClick = onFreePlay)
        }
        for ((barIndex, bar) in practice.steps.subList(start, end).chunked(4).withIndex()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                bar.forEachIndexed { index, entry ->
                    val current = start + barIndex * 4 + index == step
                    Box(
                        Modifier.weight(1f)
                            .background(if (current) selectedFill else controlFill, controlShape)
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val weight = if (current) FontWeight.SemiBold else FontWeight.Normal
                        if (notation == PanNotation.NUMBERED) {
                            NumberedScoreNote(numberedNotes[entry.note], weight)
                        } else {
                            Text(noteNames[entry.note], color = ink, fontSize = 14.sp, fontWeight = weight)
                        }
                    }
                }
                repeat(4 - bar.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (start > 0 || end < total || step >= total) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (start > 0) GlassAction("上一段") { onSeek(start - NOTES_PER_SCORE_PAGE) }
                if (end < total) GlassAction("下一段") { onSeek(end) }
                if (step >= total) GlassAction("重弹") { onSeek(0) }
            }
        }
    }
}

@Composable
private fun NumberedScoreNote(note: NumberedNote, weight: FontWeight) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (note.label.startsWith("♭")) Text("♭", color = ink, fontSize = 12.sp, fontWeight = weight)
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            Text(note.label.removePrefix("♭"), color = ink, fontSize = 14.sp, fontWeight = weight)
            if (note.octave != 0) {
                val alignment = if (note.octave > 0) Alignment.TopCenter else Alignment.BottomCenter
                Box(Modifier.align(alignment).size(2.dp).background(ink, CircleShape))
            }
        }
    }
}

@Composable
internal fun ScoreLibrary(scores: List<Practice>, selected: Practice, onSelect: (Practice) -> Unit) {
    val scroll = rememberScrollState()
    val context = LocalContext.current
    val scrollBehavior = rememberSpatialScrollBehavior()
    Box(Modifier.fillMaxWidth().heightIn(max = 184.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .pointerInput(context, scroll) {
                    detectSpatialDragGesture(context) { drag ->
                        scroll.dispatchRawDelta(-drag.dragAmount.y)
                    }
                }
                .verticalScroll(scroll, flingBehavior = scrollBehavior)
                .padding(end = 12.dp),
        ) {
            for (score in scores) {
                val isSelected = selected == score
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        .clip(controlShape)
                        .background(if (isSelected) selectedFill else Color.Transparent)
                        .clickable(role = Role.Button) { onSelect(score) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(score.title.removeSurrounding("《", "》"), color = ink, fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        ScrollIndicator(
            state = scroll,
            orientation = Orientation.Vertical,
            colors = ScrollIndicatorDefaults.scrollIndicatorColors().copy(
                indicatorColor = Color(0x99111315),
                trackColor = Color.Transparent,
                scrollMarksColor = Color.Transparent,
                backgroundColor = Color.Transparent,
            ),
        )
    }
}
