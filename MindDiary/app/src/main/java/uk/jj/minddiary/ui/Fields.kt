// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 56.dp,
    single: Boolean = false,
    tag: String? = null,
) {
    val p = LocalPalette.current
    OutlinedTextField(
        value, onChange,
        modifier = modifier.fillMaxWidth().heightIn(min = minHeight).then(if (tag != null) Modifier.testTag(tag) else Modifier),
        singleLine = single,
        shape = RoundedCornerShape(20.dp),
        textStyle = Type.body.copy(color = p.ink),
        placeholder = { Text(placeholder, style = Type.body, color = p.inkFaint) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = p.accent, unfocusedBorderColor = p.line, cursorColor = p.accent,
            focusedContainerColor = p.surface, unfocusedContainerColor = p.surface,
        ),
    )
}

@Composable
fun StepHeader(title: String, sub: String? = null) {
    val p = LocalPalette.current
    Text(title, style = Type.title, color = p.ink)
    if (sub != null) { Gap(6.dp); Text(sub, style = Type.body, color = p.inkSoft) }
    Gap(18.dp)
}

/** A gentle note that slides in, such as "That sounds like a thought". */
@Composable
fun Nudge(visible: Boolean, text: String, action: String? = null, onAction: () -> Unit = {}) {
    val p = LocalPalette.current
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(p.accentSoft).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Lightbulb, null, tint = p.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = Type.small, color = p.ink, modifier = Modifier.weight(1f))
            if (action != null) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.clip(CircleShape).background(p.accent).clickable(onClick = onAction).padding(horizontal = 12.dp, vertical = 7.dp)) {
                    Text(action, style = Type.smallMedium, color = p.onInk)
                }
            }
        }
    }
}

/** The thought being worked on, set apart like a quotation. */
@Composable
fun QuoteCard(text: String, label: String = "The thought") {
    val p = LocalPalette.current
    if (text.isBlank()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.inset).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FormatQuote, null, tint = p.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(label.uppercase(), style = Type.label, color = p.inkSoft)
        }
        Gap(6.dp)
        Text(text, style = Type.heading.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = p.ink)
    }
}

/** A short list the person builds up line by line. */
@Composable
fun ListEditor(items: List<String>, onChange: (List<String>) -> Unit, placeholder: String, tag: String, accent: Color, text: String, onText: (String) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        items.forEachIndexed { i, s ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(p.surface).border(1.dp, p.line, RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(12.dp))
                Text(s, style = Type.body, color = p.ink, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { onChange(items.filterIndexed { j, _ -> j != i }) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, "Remove", tint = p.inkSoft, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(text, onText, placeholder, Modifier.weight(1f), tag = tag)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(if (text.isNotBlank()) p.ink else p.inset).testTag("${tag}_add")
                    .clickable(enabled = text.isNotBlank()) { onChange(items + text.trim()); onText("") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Add, "Add", tint = if (text.isNotBlank()) p.onInk else p.inkFaint) }
        }
    }
}

/** A labelled 0–10 or 0–100 slider with the number shown large. */
@Composable
fun RatingRow(label: String, value: Int, max: Int, color: Color, suffix: String = if (max == 10) "/10" else "", before: Int? = null, beforeWord: String = "was", onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = Type.bodyMedium, color = p.ink, modifier = Modifier.weight(1f))
            if (before != null) { Text("$beforeWord $before" + (if (suffix == "%") suffix else ""), style = Type.small, color = p.inkFaint); Spacer(Modifier.width(10.dp)) }
            Text("$value$suffix", style = Type.heading, color = color, textAlign = TextAlign.End)
        }
        LevelSlider(value.toFloat(), color, { onChange(Math.round(it)) }, steps = if (max == 10) 9 else 19, range = 0f..max.toFloat())
    }
}
