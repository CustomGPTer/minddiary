// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(26.dp)

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().background(p.bg), content = content)
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, closeIcon: ImageVector? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(closeIcon ?: Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = p.ink)
            }
        }
        // Two lines if needed, so a long title is never cut off on a narrow phone or with large text.
        Text(title, style = Type.bar, color = p.ink, modifier = Modifier.weight(1f).padding(vertical = 6.dp), textAlign = TextAlign.Center, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Row(Modifier.width(48.dp), horizontalArrangement = Arrangement.End, content = actions)
    }
}

@Composable
fun CalmCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: Color? = null,
    color: Color? = null,
    padding: PaddingValues = PaddingValues(20.dp),
    /** For a card that's one of several answers: whether it's the one chosen, for screen readers. */
    selected: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.985f else 1f, tween(140), label = "press")
    Column(
        modifier
            .scale(s)
            .clip(CardShape)
            .background(color ?: p.surface)
            .border(BorderStroke(if (border != null) 1.5.dp else 1.dp, border ?: p.line), CardShape)
            .then(if (onClick == null) Modifier else if (selected != null) Modifier.selectable(selected, interactionSource = src, indication = null, role = Role.RadioButton, onClick = onClick) else Modifier.clickable(interactionSource = src, indication = null, onClick = onClick))
            .padding(padding),
        content = content,
    )
}

/** How long, in milliseconds, a second tap counts as part of the first. Tests turn it off, as they tap faster than a person. */
internal var tapGap = 350L

/**
 * A quick double tap does a thing once. A page can still be touched while it's closing, and the next one while it's opening,
 * so without this the second tap would land on whatever had just come up, such as the next question.
 */
internal object Taps {
    private var at = Long.MIN_VALUE / 2
    private fun now() = System.nanoTime() / 1_000_000
    /** Something has just opened, closed or been done. */
    fun moved() { at = now() }
    private val settling get() = now() - at in 0 until tapGap
    /** Put round the whole app: while things are settling, touches go nowhere. */
    val guard = Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) { val e = awaitPointerEvent(PointerEventPass.Initial); if (settling) e.changes.forEach { it.consume() } } } }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, color: Color? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "press")
    val bg by animateColorAsState(if (enabled) (color ?: p.ink) else p.inset, label = "bg")
    Row(
        modifier.scale(s).heightIn(min = 58.dp).clip(CircleShape).background(bg)
            .clickable(enabled = enabled, interactionSource = src, indication = null, role = Role.Button, onClick = { Taps.moved(); onClick() })
            .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (enabled) p.onInk else p.inkFaint, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = Type.button, color = if (enabled) p.onInk else p.inkFaint, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.heightIn(min = 54.dp).clip(CircleShape).border(1.5.dp, p.line, CircleShape).clickable(role = Role.Button, onClick = { Taps.moved(); onClick() }).padding(horizontal = 22.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Type.button.copy(fontSize = Type.button.fontSize * 0.94f), color = p.ink, textAlign = TextAlign.Center)
    }
}

@Composable
fun TextButtonCalm(text: String, modifier: Modifier = Modifier, color: Color? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, style = Type.button.copy(fontSize = Type.button.fontSize * 0.94f), color = color ?: p.inkSoft)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = Type.label, color = p.inkSoft, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun IconBubble(icon: ImageVector, size: Dp = 48.dp, tint: Color? = null, bg: Color? = null) {
    val p = LocalPalette.current
    Box(Modifier.size(size).clip(CircleShape).background(bg ?: p.inset), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint ?: p.ink, modifier = Modifier.size(size * 0.46f))
    }
}

@Composable
fun SelectChip(text: String, selected: Boolean, modifier: Modifier = Modifier, tint: Color? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = tint ?: p.ink
    val bg by animateColorAsState(if (selected) c else p.surface, tween(180), label = "chip")
    // Text on a coloured chip is whichever of white or dark reads more clearly on that colour.
    val fg by animateColorAsState(if (selected) (if (tint != null) readableOn(c) else p.onInk) else p.ink, tween(180), label = "chipfg")
    Row(
        modifier.height(44.dp).clip(CircleShape).background(bg)
            .border(1.dp, if (selected) c else p.line, CircleShape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() }).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) { Icon(Icons.Outlined.Check, null, tint = fg, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = Type.smallMedium.copy(fontSize = Type.smallMedium.fontSize * 1.05f), color = fg)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
fun ListRow(icon: ImageVector?, title: String, sub: String? = null, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(18.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyMedium, color = p.ink)
            if (sub != null) Text(sub, style = Type.small, color = p.inkSoft)
        }
        if (trailing != null) trailing() else if (onClick != null) Icon(Icons.Outlined.ChevronRight, null, tint = p.inkSoft)
    }
}

@Composable
fun Divider() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(p.line))
}

/** A row with a switch. The whole row turns it on or off, and a screen reader hears its name and state together. */
@Composable
fun SwitchRow(icon: ImageVector?, title: String, sub: String?, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().then(modifier).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(18.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyMedium, color = p.ink)
            if (sub != null) Text(sub, style = Type.small, color = p.inkSoft)
        }
        Spacer(Modifier.width(10.dp))
        CalmSwitch(on, null)
    }
}

@Composable
fun CalmSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    val p = LocalPalette.current
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = p.onInk, checkedTrackColor = p.ink, checkedBorderColor = p.ink,
            uncheckedThumbColor = p.inkSoft, uncheckedTrackColor = p.inset, uncheckedBorderColor = p.inkFaint,
        ),
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LevelSlider(value: Float, color: Color, onChange: (Float) -> Unit, steps: Int = 9, range: ClosedFloatingPointRange<Float> = 0f..10f) {
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val colors = SliderDefaults.colors(
        thumbColor = color, activeTrackColor = color, inactiveTrackColor = p.inset,
        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
    )
    Slider(
        value = value,
        onValueChange = {
            if (Math.round(it) != Math.round(value)) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onChange(it)
        },
        valueRange = range, steps = steps,
        colors = colors,
        thumb = {
            Box(Modifier.size(30.dp).clip(CircleShape).background(color).border(3.dp, p.surface, CircleShape))
        },
        track = { st ->
            SliderDefaults.Track(sliderState = st, colors = colors, drawStopIndicator = null, thumbTrackGapSize = 0.dp, modifier = Modifier.height(10.dp))
        },
    )
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(p.inset).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val bg by animateColorAsState(if (i == selected) p.surface else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).height(42.dp).clip(CircleShape).background(bg).selectable(i == selected, role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { FitText(o, Type.smallMedium, if (i == selected) p.ink else p.inkSoft, Modifier.padding(horizontal = 4.dp)) }
        }
    }
}

@Composable
fun Pill(text: String, color: Color? = null) {
    val p = LocalPalette.current
    Box(Modifier.clip(CircleShape).background(color?.copy(alpha = 0.14f) ?: p.inset).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Text(text, style = Type.small.copy(fontSize = Type.small.fontSize * 0.92f), color = color ?: p.inkSoft)
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

/** One line that shrinks to fit a narrow phone or large text, so a word is never cut off. Takes the same height either way. */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val line = with(androidx.compose.ui.platform.LocalDensity.current) { (if (style.lineHeight.isSp) style.lineHeight else style.fontSize * 1.3f).toDp() }
    Box(modifier.height(line), contentAlignment = Alignment.CenterStart) {
        androidx.compose.foundation.text.BasicText(
            text, style = style.copy(color = color), maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = style.fontSize * 0.55f, maxFontSize = style.fontSize),
        )
    }
}
