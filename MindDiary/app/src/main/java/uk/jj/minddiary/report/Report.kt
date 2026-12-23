// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import uk.jj.minddiary.data.Entry
import uk.jj.minddiary.data.Kind
import uk.jj.minddiary.data.Measure
import uk.jj.minddiary.data.Mood
import uk.jj.minddiary.data.Outcome
import uk.jj.minddiary.logic.Body
import uk.jj.minddiary.logic.Insights
import uk.jj.minddiary.logic.Measures
import uk.jj.minddiary.logic.Patterns
import uk.jj.minddiary.logic.Traps
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Somewhere to draw pages: a real PDF, or pictures for the preview. */
interface PageSink {
    fun begin(number: Int): Canvas
    fun end()
}

class PdfSink : PageSink {
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    override fun begin(number: Int): Canvas {
        val p = doc.startPage(PdfDocument.PageInfo.Builder(Report.W, Report.H, number).create())
        page = p
        return p.canvas
    }
    override fun end() { page?.let { doc.finishPage(it) }; page = null }
    fun bytes(): ByteArray = ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
}

/**
 * Draws pages as pictures. With [only] set, just that page (counting from 1) is kept as a picture and the
 * others are counted without keeping them, so a long report never needs a picture of every page at once.
 */
class BitmapSink(private val scale: Float = 2f, private val only: Int? = null) : PageSink {
    val pages = mutableListOf<Bitmap>()
    var count = 0; private set
    private val scratch by lazy { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }
    override fun begin(number: Int): Canvas {
        count = number
        if (only != null && number != only) return Canvas(scratch)
        val b = Bitmap.createBitmap((Report.W * scale).toInt(), (Report.H * scale).toInt(), Bitmap.Config.ARGB_8888)
        pages += b
        return Canvas(b).apply { drawColor(Color.WHITE); scale(scale, scale) }
    }
    override fun end() {}
}

data class ReportOptions(
    val days: Int?,
    val name: String = "",
    val questions: String = "",
    val includeSituations: Boolean = true,
    val includeQuick: Boolean = false,
    val excluded: Set<Long> = emptySet(),
)

data class ReportData(
    val entries: List<Entry>,
    val moods: List<Mood>,
    val measures: List<Measure>,
    val appTitle: String = "Mind Diary",
)

/** An A4 summary for a therapist: plain language, every number from the person's own diary, personal details only as chosen. */
class Report(private val serif: Typeface, private val sans: Typeface, private val sansBold: Typeface, private val butterfly: Bitmap? = null, private val zone: ZoneId = ZoneId.systemDefault()) {

    companion object {
        const val W = 595
        const val H = 842
        const val M = 48f
        private val INK = 0xFF221C28.toInt()
        private val SOFT = 0xFF675F6C.toInt()
        private val FAINT = 0xFF9B939F.toInt()
        private val LINE = 0xFFE3DAD1.toInt()
        private val TINT = 0xFFF6F1EC.toInt()
        private val ACCENT = 0xFF3B8180.toInt()
        private val LOW = 0xFF4F7F5F.toInt()
        private val MID = 0xFFAE7B22.toInt()
        private val HIGH = 0xFFB4523C.toInt()
        val dayF: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)
        val whenF: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.UK)
        val shortF: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
    }

    private lateinit var sink: PageSink
    private lateinit var c: Canvas
    private var y = 0f
    private var page = 0
    private var footer = ""

    private fun paint(tf: Typeface, size: Float, colour: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = size; color = colour }
    private fun line() = Paint().apply { color = LINE; strokeWidth = 0.6f }

    private fun newPage() {
        if (page > 0) { drawFooter(); sink.end() }
        page++
        c = sink.begin(page)
        y = M
        if (page > 1) { c.drawText(footer, M, M - 14, paint(sans, 8.5f, FAINT)); y = M + 6 }
    }

    private fun drawFooter() {
        val p = paint(sans, 8f, FAINT)
        c.drawLine(M, H - 40f, W - M, H - 40f, line())
        c.drawText("Self-reported in a self-help CBT diary. Not a diagnosis or a clinical record.", M, H - 26f, p)
        val n = "Page $page"
        c.drawText(n, W - M - p.measureText(n), H - 26f, p)
    }

    private fun need(h: Float) { if (y + h > H - 56f) newPage() }

    private fun layout(s: String, p: TextPaint, width: Float) =
        StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt().coerceAtLeast(10)).setLineSpacing(0f, 1.18f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

    private fun text(s: String, p: TextPaint, width: Float = W - 2 * M, x: Float = M, gapAfter: Float = 6f): Float {
        val l = layout(s, p, width)
        val bottom = H - 56f
        if (y + l.height <= bottom || l.lineCount <= 1) {
            need(l.height.toFloat())
            c.save(); c.translate(x, y); l.draw(c); c.restore()
            y += l.height + gapAfter
            return l.height.toFloat()
        }
        // Too long for the space left: carry on over the page, a line at a time, so nothing is cut off.
        var line = 0
        while (line < l.lineCount) {
            if (y + (l.getLineBottom(line) - l.getLineTop(line)) > bottom) newPage()
            val top = l.getLineTop(line)
            var last = line
            while (last + 1 < l.lineCount && y + (l.getLineBottom(last + 1) - top) <= bottom) last++
            val h = (l.getLineBottom(last) - top).toFloat()
            c.save(); c.translate(x, y - top); c.clipRect(0f, top.toFloat(), width, top + h); l.draw(c); c.restore()
            y += h
            line = last + 1
            if (line < l.lineCount) newPage()
        }
        y += gapAfter
        return l.height.toFloat()
    }

    /** A section heading. keep is the room the content right after it needs, so a heading is never left alone at the foot of a page. */
    private fun heading(s: String, sub: String? = null, keep: Float = 40f) {
        need((if (sub != null) 70f else 50f) + keep)
        y += 10f
        text(s, paint(serif, 15f), gapAfter = 2f)
        sub?.let { text(it, paint(sans, 9f, SOFT), gapAfter = 4f) }
        c.drawLine(M, y, W - M, y, line())
        y += 10f
    }

    private fun table(header: List<String>, widths: List<Float>, rows: List<List<String>>, colours: List<List<Int?>>? = null) {
        val total = W - 2 * M
        val hp = paint(sansBold, 8.5f, SOFT)
        val bp = paint(sans, 9f, INK)
        fun rowHeight(cells: List<String>, p: TextPaint) = cells.mapIndexed { i, s ->
            StaticLayout.Builder.obtain(s, 0, s.length, p, (widths[i] * total - 8).toInt().coerceAtLeast(10)).setLineSpacing(0f, 1.12f).build().height
        }.max() + 9f
        fun drawRow(cells: List<String>, p: TextPaint, bg: Int?, cols: List<Int?>?, isHeader: Boolean = false) {
            val h = rowHeight(cells, p)
            if (!isHeader && y + h > H - 56f) { newPage(); drawRow(header, hp, TINT, null, true) }
            need(h)
            if (bg != null) c.drawRect(M, y, W - M, y + h, Paint().apply { color = bg })
            var x = M
            cells.forEachIndexed { i, s ->
                val pp = if (cols?.getOrNull(i) != null) TextPaint(p).apply { color = cols[i]!! } else p
                val l = StaticLayout.Builder.obtain(s, 0, s.length, pp, (widths[i] * total - 8).toInt().coerceAtLeast(10)).setLineSpacing(0f, 1.12f).build()
                c.save(); c.translate(x + 4, y + 4.5f); l.draw(c); c.restore()
                x += widths[i] * total
            }
            y += h
            c.drawLine(M, y, W - M, y, Paint().apply { color = LINE; strokeWidth = 0.5f })
        }
        need(40f)
        drawRow(header, hp, TINT, null, true)
        rows.forEachIndexed { r, cells -> drawRow(cells, bp, null, colours?.getOrNull(r)) }
        y += 10f
    }

    private fun d(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
    private fun f1(v: Float) = Insights.fmt1(v)
    private fun level(v: Float) = if (v <= 3f) LOW else if (v <= 6f) MID else HIGH

    fun pdf(data: ReportData, o: ReportOptions, now: Long): ByteArray = PdfSink().also { render(it, data, o, now) }.bytes()

    fun render(target: PageSink, data: ReportData, o: ReportOptions, now: Long) {
        sink = target
        page = 0
        val today = d(now)
        // "All" starts at the earliest thing of any kind: an entry, a "right now" rating or a questionnaire.
        val start = if (o.days != null) today.minusDays(o.days.toLong() - 1)
            else (data.entries.map { it.time } + data.moods.map { it.time } + data.measures.map { it.time }).minOrNull()?.let { d(it) } ?: today
        fun inPeriod(t: Long) = !d(t).isBefore(start) && t <= now
        // Every part of the report, numbers and charts included, comes only from the entries the person chose.
        // An entry left out adds nothing anywhere: not its words, its feelings, its ratings or its dates.
        val entries = data.entries.filter { inPeriod(it.time) }.sortedBy { it.time }
            .filter { it.id !in o.excluded && (o.includeQuick || it.kind != Kind.QUICK) }
        val all = entries
        val moods = data.moods.filter { inPeriod(it.time) }
        val measures = data.measures.filter { inPeriod(it.time) }.sortedBy { it.time }
        footer = "CBT diary summary" + (if (o.name.isNotBlank()) " · ${o.name.trim()}" else "") + " · ${start.format(dayF)} to ${today.format(dayF)}"
        newPage()

        // Header band
        c.drawRect(0f, 0f, W.toFloat(), 150f, Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), 150f, 0xFFCFE9E3.toInt(), 0xFFF9E7DA.toInt(), Shader.TileMode.CLAMP) })
        c.drawRect(0f, 110f, W.toFloat(), 150f, Paint().apply { shader = LinearGradient(0f, 110f, 0f, 150f, 0x00FFFFFF, Color.WHITE, Shader.TileMode.CLAMP) })
        butterfly?.let { b -> val w = 96f; val h = w * b.height / b.width; c.drawBitmap(b, null, RectF(W - M - w, 34f, W - M, 34f + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) }
        c.drawText("CBT diary summary", M, 64f, paint(serif, 26f))
        val sub = (if (o.name.isNotBlank()) "${o.name.trim()} · " else "") + "${start.format(dayF)} to ${today.format(dayF)}"
        c.drawText(sub, M, 84f, paint(sans, 10.5f, 0xFF3E3744.toInt()))
        c.drawText("Prepared ${today.format(dayF)} from ${data.appTitle}", M, 99f, paint(sans, 8.5f, 0xFF4A4350.toInt()))
        y = 160f

        text(
            "This summary comes from a self-help CBT thought diary. Feelings are rated 0 (none) to 10 (overwhelming), before and, after a full thought record, again afterwards. " +
                "Predictions are fears written down at the time and checked later against what really happened. It's meant to support a conversation in therapy, not replace one.",
            paint(sans, 9.5f, SOFT), gapAfter = 12f,
        )

        // Key numbers
        val s = Insights.summary(all, now, zone)
        val records = all.count { it.kind == Kind.RECORD }; val deeps = all.count { it.kind == Kind.DEEP }; val quicks = all.count { it.kind == Kind.QUICK }
        val r = Patterns.reality(all)
        val (planned, done) = Patterns.actions(all)
        val tiles = listOf(
            "${all.size}" to ((if (all.size == 1) "entry" else "entries") + " ($deeps full, ${Insights.plural(records, "record")}, $quicks quick)"),
            (s.avgShift?.let { f1(kotlin.math.abs(it)) } ?: "—") to (if ((s.avgShift ?: 0f) >= 0f) "average fall in feelings after a full thought record, in points" else "average rise in feelings after a full thought record, in points"),
            (r?.let { "${it.didntHappen}/${it.checked}" } ?: "—") to "fears checked that didn't happen as feared",
            (if (planned > 0) "$done/$planned" else "—") to "planned helpful actions done",
        )
        need(76f)
        val tw = (W - 2 * M - 3 * 10f) / 4
        tiles.forEachIndexed { i, (v, l) ->
            val x = M + i * (tw + 10f)
            c.drawRoundRect(RectF(x, y, x + tw, y + 70f), 10f, 10f, Paint().apply { color = TINT })
            c.drawText(v, x + 10f, y + 28f, paint(serif, 18f, ACCENT))
            val lay = layout(l, paint(sans, 7.8f, SOFT), tw - 20f)
            c.save(); c.translate(x + 10f, y + 36f); lay.draw(c); c.restore()
        }
        y += 84f

        if (o.questions.isNotBlank()) {
            heading("Things I'd like to talk about")
            text(o.questions.trim(), paint(sans, 10f), gapAfter = 10f)
        }

        if (r != null) {
            heading("Fears and what really happened", "${r.didntHappen} of ${r.checked} checked fears didn't happen or were better than feared. They felt ${r.avgLikelihood}% likely on average; ${r.actualRate}% came true (partly counts as half).")
            val checked = all.filter { it.prediction?.checked == true }
            if (checked.isNotEmpty()) table(
                listOf("Written", "The fear", "Felt likely", "Expected", "What happened", "Really", "Coped"),
                listOf(0.11f, 0.33f, 0.1f, 0.1f, 0.16f, 0.1f, 0.1f),
                checked.map { e -> val p = e.prediction!!
                    listOf(d(e.time).format(shortF), short(p.text), "${p.likelihood}%", "${p.badness}/10", p.outcome!!.label,
                        if (p.outcome == Outcome.NO) "—" else p.actualBadness?.let { "$it/10" } ?: "—", p.coped?.let { "$it/10" } ?: "—")
                },
                checked.map { e -> val good = e.prediction!!.outcome == Outcome.NO || e.prediction.outcome == Outcome.BETTER
                    listOf(null, null, null, null, if (good) LOW else MID, null, null) },
            )
        }

        val deep = all.filter { it.kind == Kind.DEEP && it.shift != null }
        if (deep.isNotEmpty()) {
            heading("Feelings before and after", "Average of each full thought record's feelings, before writing (pale) and after (solid).", keep = 140f)
            val list = deep.takeLast(14)
            need(130f)
            val ch = 100f; val top = y
            for (k in 0..2) c.drawLine(M, top + ch * k / 2, W - M, top + ch * k / 2, line())
            val slot = (W - 2 * M) / list.size
            val bw = (slot * 0.3f).coerceAtMost(12f)
            list.forEachIndexed { i, e ->
                val b = e.feelings.map { it.before }.average().toFloat(); val a = e.feelings.mapNotNull { it.after }.average().toFloat()
                val x = M + slot * i + slot / 2
                c.drawRoundRect(RectF(x - bw - 1, top + ch * (1 - b / 10f), x - 1, top + ch), 3f, 3f, Paint().apply { color = 0x55B4523C })
                c.drawRoundRect(RectF(x + 1, top + ch * (1 - a / 10f), x + bw + 1, top + ch), 3f, 3f, Paint().apply { color = level(a) })
                val lp = paint(sans, 6.5f, FAINT); val lbl = d(e.time).format(shortF)
                c.drawText(lbl, x - lp.measureText(lbl) / 2, top + ch + 10f, lp)
            }
            y = top + ch + 18f
            text("Average ${f1(deep.map { e -> e.feelings.map { it.before }.average() }.average().toFloat())} before, ${f1(deep.map { e -> e.feelings.mapNotNull { it.after }.average() }.average().toFloat())} after.", paint(sans, 9.5f), gapAfter = 8f)
        }

        val byDay = Patterns.moodByDay(moods, zone)
        if (byDay.size >= 2) {
            heading("\"Right now\" ratings", "How strong difficult feelings were when the person checked in (0 to 10), averaged per day.", keep = 120f)
            need(110f)
            val ch = 80f; val top = y
            for (k in 0..2) c.drawLine(M, top + ch * k / 2, W - M, top + ch * k / 2, line())
            val step = (W - 2 * M) / (byDay.size - 1)
            val path = Path()
            byDay.forEachIndexed { i, (_, v) -> val x = M + step * i; val yy = top + ch * (1 - v / 10f); if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy) }
            c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT; style = Paint.Style.STROKE; strokeWidth = 2f })
            byDay.forEachIndexed { i, (_, v) -> c.drawCircle(M + step * i, top + ch * (1 - v / 10f), 2.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = level(v) }) }
            val lp = paint(sans, 7f, FAINT)
            c.drawText(byDay.first().first.format(shortF), M, top + ch + 11f, lp)
            val last = byDay.last().first.format(shortF); c.drawText(last, W - M - lp.measureText(last), top + ch + 11f, lp)
            y = top + ch + 20f
            text("Average ${f1(byDay.map { it.second }.average().toFloat())} out of 10 across ${byDay.size} days.", paint(sans, 9.5f), gapAfter = 8f)
        } else if (byDay.size == 1) {
            heading("\"Right now\" ratings", "How strong difficult feelings were when the person checked in (0 to 10).")
            text("${f1(byDay.first().second)} out of 10 on ${byDay.first().first.format(dayF)}, the only day with a rating in this period.", paint(sans, 9.5f), gapAfter = 8f)
        }

        if (measures.isNotEmpty()) {
            heading("Questionnaires", "PHQ-9 (mood, 0 to 27) and GAD-7 (anxiety, 0 to 21), self-completed.")
            // One row for every time the questions were answered, even twice on one day.
            val times = measures.map { it.time }.distinct().sorted()
            val sameDay = times.groupBy { d(it) }.filterValues { it.size > 1 }.keys
            val timeF = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK)
            table(
                listOf("Date", "PHQ-9", "GAD-7", "PHQ-9 item 9"),
                listOf(0.22f, 0.3f, 0.3f, 0.18f),
                times.map { t ->
                    val ph = measures.lastOrNull { it.time == t && it.kind == Measures.PHQ9 }
                    val ga = measures.lastOrNull { it.time == t && it.kind == Measures.GAD7 }
                    val dt = d(t)
                    listOf(if (dt in sameDay) Instant.ofEpochMilli(t).atZone(zone).format(timeF) else dt.format(dayF),
                        ph?.let { "${it.score} · ${Measures.band(Measures.PHQ9, it.score).name}" } ?: "—",
                        ga?.let { "${it.score} · ${Measures.band(Measures.GAD7, it.score).name}" } ?: "—",
                        ph?.answers?.getOrNull(8)?.let { Measures.answers[it] } ?: "—")
                },
                times.map { t ->
                    val ph = measures.lastOrNull { it.time == t && it.kind == Measures.PHQ9 }
                    listOf(null, null, null, if ((ph?.answers?.getOrNull(8) ?: 0) > 0) HIGH else null)
                },
            )
        }

        val feel = Insights.topFeelings(all, 6)
        val traps = Insights.topTraps(all, 6)
        val ctx = Patterns.byContext(all).take(5)
        val body = Patterns.topBody(all, 5)
        if (feel.isNotEmpty() || traps.isNotEmpty()) {
            heading("Patterns")
            if (feel.isNotEmpty()) text("Feelings named most: " + feel.joinToString { "${it.first} (${it.second})" }, paint(sans, 9.5f))
            if (traps.isNotEmpty()) text("Thinking traps spotted most: " + traps.joinToString { "${Traps.name(it.first)} (${it.second})" }, paint(sans, 9.5f))
            if (ctx.isNotEmpty() && o.includeSituations) text("Where or who: " + ctx.joinToString { "${it.first} (${it.second})" }, paint(sans, 9.5f))
            if (body.isNotEmpty()) text("Where it's felt in the body: " + body.joinToString { "${Body.name(it.first)} (${it.second})" }, paint(sans, 9.5f))
            if (all.size < 8) text("Based on ${all.size} entries, so these are early hints.", paint(sans, 8.5f, FAINT))
            y += 6f
        }

        if (entries.isNotEmpty()) {
            heading("Diary entries", keep = 110f, sub = "In the person's own words." + if (!o.includeSituations) " Situation details left out by choice." else "")
            entries.forEach { entry(it, o) }
        }
        drawFooter(); sink.end()
    }

    private fun label(s: String) = text(s.uppercase(), paint(sansBold, 7.5f, SOFT), gapAfter = 1f)

    /** A table cell kept to a size that always fits on a page; the full words are in the entry itself. */
    private fun short(s: String, maxLines: Int = 8, maxChars: Int = 400): String {
        val lines = s.trim().lines()
        var out = lines.take(maxLines).joinToString("\n")
        if (out.length > maxChars) out = out.take(maxChars).trimEnd()
        return if (out.length < s.trim().length) "$out…" else out
    }

    private fun entry(e: Entry, o: ReportOptions) {
        need(90f)
        c.drawRect(M, y, W - M, y + 20f, Paint().apply { color = TINT })
        c.drawText("${Instant.ofEpochMilli(e.time).atZone(zone).format(whenF)} · ${e.kind.label}", M + 6f, y + 13.5f, paint(sansBold, 9f))
        y += 26f
        val body = paint(sans, 9.5f)
        if (o.includeSituations && e.situation.isNotBlank()) { label("Situation"); text(e.situation + if (e.where.isNotEmpty()) "  (${e.where.joinToString()})" else "", body) }
        if (e.thoughts.isNotBlank()) {
            label("Thoughts")
            text(e.thoughts, body)
            if (e.hotThought.isNotBlank() && e.hotThought != e.thoughts) text("Hot thought: \"${e.hotThought}\"", paint(serif, 10f))
            if (e.beliefBefore != null) text("Believed ${e.beliefBefore}%" + (e.beliefAfter?.let { " at first, $it% after working it through" } ?: ""), paint(sans, 8.5f, SOFT))
        }
        if (e.feelings.isNotEmpty()) { label("Feelings"); text(e.feelings.joinToString("   ") { f -> "${f.word} ${f.before}" + (f.after?.takeIf { it != f.before }?.let { " → $it" } ?: "") }, body) }
        if (e.body.isNotEmpty() || e.sensations.isNotEmpty()) { label("Body"); text((e.body.map { Body.name(it) } + e.sensations).joinToString(", "), body) }
        if (e.urges.isNotEmpty() || e.did.isNotBlank() || e.helpful.isNotBlank()) {
            label("Behaviour")
            if (e.urges.isNotEmpty()) text("Felt like: " + e.urges.joinToString(", ").lowercase(), body)
            if (e.did.isNotBlank()) text("Did: ${e.did}", body)
            if (e.helpful.isNotBlank()) text("Helpful thing to add: ${e.helpful}" + if (e.helpfulDoneAt > 0) " (done)" else "", body)
        }
        if (e.traps.isNotEmpty()) { label("Thinking traps"); text(e.traps.joinToString { Traps.name(it) }, body) }
        if (e.evidenceFor.isNotEmpty()) { label("Evidence for"); text(e.evidenceFor.joinToString("\n") { "• $it" }, body) }
        if (e.evidenceAgainst.isNotEmpty()) { label("Evidence against"); text(e.evidenceAgainst.joinToString("\n") { "• $it" }, body) }
        if (e.balanced.isNotBlank()) { label("Balanced thought"); text(e.balanced, paint(serif, 10.5f)) }
        e.prediction?.let { p ->
            label("Prediction")
            text("${p.text} (felt ${p.likelihood}% likely, ${p.badness}/10 bad)" +
                (p.outcome?.let { o2 -> ". Checked: ${o2.label}" + (p.actualBadness?.let { ", really $it/10" } ?: "") + (p.coped?.let { ", coped $it/10" } ?: "") + (if (p.note.isNotBlank()) ". ${p.note}" else "") } ?: ". Not checked yet."), body)
        }
        y += 8f
        c.drawLine(M, y, W - M, y, line())
        y += 10f
    }
}
