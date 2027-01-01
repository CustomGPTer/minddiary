// SPDX-License-Identifier: GPL-3.0-only
// Mind Diary – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.minddiary.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Seals the data file. On a phone this uses a key held in the Android Keystore, which never leaves the phone. */
interface Sealer {
    fun seal(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray
}

class KeystoreSealer : Sealer {
    private val alias = "minddiary_data_key"

    /** Opening never makes a key: a new one would take the place of the one that opens the diary, for good. */
    private fun key(make: Boolean): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        if (!make || ks.containsAlias(alias)) throw java.security.UnrecoverableKeyException()
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    override fun seal(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(make = true))
        val iv = c.iv
        return byteArrayOf(iv.size.toByte()) + iv + c.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray {
        val n = sealed[0].toInt()
        val iv = sealed.copyOfRange(1, 1 + n)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(make = false), GCMParameterSpec(128, iv))
        return c.doFinal(sealed, 1 + n, sealed.size - 1 - n)
    }
}

/** Everything lives in one private, encrypted file. First byte: 'E' sealed, 'P' plain (tests only). */
class Store(private val file: File, private val sealer: Sealer?) {

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "minddiary-store").apply { isDaemon = true } }
    private val order = Any()

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    private val _moods = MutableStateFlow<List<Mood>>(emptyList())
    private val _settings = MutableStateFlow(Settings())
    private val _cards = MutableStateFlow<List<Card>>(emptyList())
    private val _wins = MutableStateFlow<List<Win>>(emptyList())
    val cards: StateFlow<List<Card>> = _cards.asStateFlow()
    val wins: StateFlow<List<Win>> = _wins.asStateFlow()
    private val _measures = MutableStateFlow<List<Measure>>(emptyList())
    val measures: StateFlow<List<Measure>> = _measures.asStateFlow()
    private val _revision = MutableStateFlow(0L)
    private val _openFailed = MutableStateFlow(false)
    /** True when the diary file is there but could not be read. Nothing is written until it is read or the person starts again. */
    val openFailed: StateFlow<Boolean> = _openFailed.asStateFlow()
    private val _writeFailed = MutableStateFlow(false)
    /** True when the last change could not be written to storage (it is kept in memory and goes into the next write). */
    val writeFailed: StateFlow<Boolean> = _writeFailed.asStateFlow()
    @Volatile private var lastWriteOk = true
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    val moods: StateFlow<List<Mood>> = _moods.asStateFlow()
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val revision: StateFlow<Long> = _revision.asStateFlow()

    init { load() }

    /** Copies of this same file, kept because it couldn't be opened. */
    private fun copies(raw: ByteArray) = file.parentFile?.listFiles().orEmpty().filter { it.name.startsWith(file.name + ".unreadable-") && it.length() == raw.size.toLong() && it.readBytes().contentEquals(raw) }

    private fun load() {
        if (!file.exists()) {
            // A write cut short before its last step leaves the previous good file aside: use it.
            val aside = File(file.parentFile, file.name + ".old")
            if (aside.exists()) runCatching { aside.renameTo(file) }
            if (!file.exists()) return
        }
        runCatching {
            val raw = file.readBytes()
            val body = when (raw.firstOrNull()) {
                'E'.code.toByte() -> sealer!!.open(raw.copyOfRange(1, raw.size))
                else -> raw.copyOfRange(1, raw.size)
            }
            loadFrom(JSONObject(String(body, Charsets.UTF_8)))
            _openFailed.value = false
            // It opened, so a copy kept while it wouldn't isn't needed.
            runCatching { copies(raw).forEach { it.delete() } }
        }.onFailure {
            // An existing diary that cannot be read right now is not a new diary: say so, write nothing,
            // and keep one copy of the file so nothing is lost whatever happens next.
            _openFailed.value = true
            // One copy is enough: trying again doesn't make another of the same file.
            runCatching {
                if (copies(file.readBytes()).isEmpty()) file.copyTo(File(file.parentFile, file.name + ".unreadable-" + System.currentTimeMillis()))
            }
        }
    }

    /** Tries reading the diary again after it could not be opened. True when it opened. */
    fun retryOpen(): Boolean { load(); return !_openFailed.value }

    /**
     * Starts a fresh diary after the old one could not be opened, at the person's request.
     * The unreadable file stays beside it as a copy; nothing is deleted.
     */
    fun startAfresh() {
        runCatching { file.renameTo(File(file.parentFile, file.name + ".unreadable-" + System.currentTimeMillis())) }
        _entries.value = emptyList(); _moods.value = emptyList(); _cards.value = emptyList(); _wins.value = emptyList(); _measures.value = emptyList()
        _settings.value = Settings()
        _openFailed.value = false
    }

    private fun loadFrom(o: JSONObject) {
        val entries = o.optJSONArray("entries").objects().map { Entry.fromJson(it) }.sortedByDescending { it.time }
        val moods = o.optJSONArray("moods").objects().map { Mood.fromJson(it) }.sortedByDescending { it.time }
        val settings = o.optJSONObject("settings")?.let { Settings.fromJson(it) }
        val cards = o.optJSONArray("cards").objects().map { Card.fromJson(it) }.sortedByDescending { it.created }
        val wins = o.optJSONArray("wins").objects().map { Win.fromJson(it) }.sortedByDescending { it.time }
        _entries.value = entries; _moods.value = moods; settings?.let { _settings.value = it }
        _cards.value = cards; _wins.value = wins
        _measures.value = o.optJSONArray("measures").objects().map { Measure.fromJson(it) }.sortedByDescending { it.time }
    }

    private fun snapshot(): ByteArray {
        val o = JSONObject()
        o.put("version", 1)
        o.put("entries", JSONArray().apply { _entries.value.forEach { put(it.toJson()) } })
        o.put("moods", JSONArray().apply { _moods.value.forEach { put(it.toJson()) } })
        o.put("settings", _settings.value.toJson())
        o.put("cards", JSONArray().apply { _cards.value.forEach { put(it.toJson()) } })
        o.put("wins", JSONArray().apply { _wins.value.forEach { put(it.toJson()) } })
        o.put("measures", JSONArray().apply { _measures.value.forEach { put(it.toJson()) } })
        return o.toString().toByteArray(Charsets.UTF_8)
    }

    /** Everything as plain JSON, for a password-locked backup. This phone's lock and icon choices are left out. */
    fun exportJson(): ByteArray {
        val o = JSONObject(String(snapshot(), Charsets.UTF_8))
        o.put("app", "minddiary"); o.put("exportedAt", System.currentTimeMillis())
        o.optJSONObject("settings")?.let { st -> st.put("pinHash", ""); st.put("pinSalt", ""); st.put("lockEnabled", false); st.put("lockBiometric", false) }
        return o.toString().toByteArray(Charsets.UTF_8)
    }

    /** Replaces everything with a backup. This phone's lock, icon, name and reminder choices stay. False if it isn't a Mind Diary backup. */
    fun importJson(bytes: ByteArray): Boolean {
        val o = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull() ?: return false
        if (o.optString("app") != "minddiary" || !o.has("entries")) return false
        // Checked in full before anything here is replaced: a backup that is not what it should be changes nothing.
        if (!validBackup(o)) return false
        val before = snapshot()
        val here = _settings.value
        if (runCatching { loadFrom(o) }.isFailure) { loadFrom(JSONObject(String(before, Charsets.UTF_8))); return false }
        _settings.update { it.copy(onboarded = true, lockEnabled = here.lockEnabled, lockBiometric = here.lockBiometric, pinHash = here.pinHash, pinSalt = here.pinSalt,
            pinLength = here.pinLength, launcherIcon = here.launcherIcon, launcherName = here.launcherName, appTitle = here.appTitle, reminders = here.reminders, screenPrivacy = here.screenPrivacy) }
        undoBytes = before
        persist()
        return true
    }

    /** True when a decoded backup has the shape this version writes, with every value in range. */
    internal fun validBackup(o: JSONObject): Boolean = runCatching {
        if (o.optInt("version", 1) > 1) return false
        for (key in listOf("entries", "moods", "cards", "wins", "measures")) {
            if (o.has(key) && o.opt(key) !is JSONArray) return false
        }
        if (o.has("settings") && o.opt("settings") !is JSONObject) return false
        fun ids(key: String): Boolean {
            val a = o.optJSONArray(key) ?: return true
            val seen = HashSet<Long>()
            for (i in 0 until a.length()) {
                val e = a.opt(i) as? JSONObject ?: return false
                if (!e.has("id") || !seen.add(e.optLong("id"))) return false
            }
            return true
        }
        if (!listOf("entries", "moods", "cards", "wins", "measures").all { ids(it) }) return false
        val entries = o.optJSONArray("entries").objects().map { Entry.fromJson(it) }
        for (e in entries) {
            if (e.feelings.any { it.before !in 0..10 || (it.after != null && it.after !in 0..10) }) return false
            if ((e.beliefBefore ?: 0) !in 0..100 || (e.beliefAfter ?: 0) !in 0..100) return false
        }
        if (o.optJSONArray("moods").objects().map { Mood.fromJson(it) }.any { it.level !in 0..10 }) return false
        for (m in o.optJSONArray("measures").objects().map { Measure.fromJson(it) }) {
            val count = when (m.kind) { "phq9" -> 9; "gad7" -> 7; else -> return false }
            if (m.answers.size != count || m.answers.any { it !in 0..3 }) return false
            if (m.difficulty != null && m.difficulty !in 0..3) return false
        }
        o.optJSONObject("settings")?.let { st ->
            val accent = st.optInt("accent", 0)
            if (accent < 0 || accent >= uk.jj.minddiary.ui.Accents.size) return false
        }
        true
    }.getOrDefault(false)

    private var undoBytes: ByteArray? = null

    /** Puts things back as they were before the last restore. */
    fun undoImport(): Boolean {
        val b = undoBytes ?: return false
        undoBytes = null
        loadFrom(JSONObject(String(b, Charsets.UTF_8)))
        persist()
        return true
    }

    private fun persist() {
        // A diary that could not be opened is never written over.
        if (_openFailed.value) { lastWriteOk = false; _writeFailed.value = true; return }
        // Copied and put in line in one go: a reminder can be saving from another thread, and an older copy must never be written last.
        synchronized(order) {
            val bytes = snapshot()
            _revision.value = _revision.value + 1
            io.execute {
                val ok = writeNow(bytes)
                lastWriteOk = ok
                _writeFailed.value = !ok
            }
        }
    }

    /**
     * Writes the diary. The new file is written and flushed to the disk in full first, then put in place in
     * one step; the last good file is only set aside once the new one is complete, and comes back if
     * anything fails. True when the new file is in place.
     */
    @Synchronized
    private fun writeNow(plain: ByteArray): Boolean {
        val sealer = sealer
        val out = if (sealer == null) byteArrayOf('P'.code.toByte()) + plain
        else {
            // Never fall back to writing the diary unencrypted. If sealing fails, try once more, then keep the last good file;
            // everything stays in memory and goes into the next write.
            val sealed = runCatching { sealer.seal(plain) }.recoverCatching { sealer.seal(plain) }.getOrNull() ?: return false
            byteArrayOf('E'.code.toByte()) + sealed
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        return runCatching {
            java.io.FileOutputStream(tmp).use { it.write(out); it.fd.sync() }
            if (tmp.length() != out.size.toLong()) { tmp.delete(); return false }
            if (tmp.renameTo(file)) return true
            // Rename over the old file refused: move the old one aside, put the new one in, and undo if that fails.
            val aside = File(file.parentFile, file.name + ".old")
            aside.delete()
            if (file.exists() && !file.renameTo(aside)) { tmp.delete(); return false }
            if (tmp.renameTo(file)) { aside.delete(); true }
            else { aside.renameTo(file); tmp.delete(); false }
        }.getOrElse { tmp.delete(); false }
    }

    private val draft = File(file.parentFile, file.name + ".draft")

    /** Keeps what's half-written while the app is out of sight, encrypted like the diary, in case Android closes the app. */
    fun keepDraft(text: String?) {
        runCatching {
            if (text == null || _openFailed.value) draft.delete()
            else { val b = text.toByteArray(Charsets.UTF_8); draft.writeBytes(if (sealer == null) byteArrayOf('P'.code.toByte()) + b else byteArrayOf('E'.code.toByte()) + sealer.seal(b)) }
        }.onFailure { draft.delete() }
    }

    /** What was half-written, once. */
    fun takeDraft(): String? = runCatching {
        if (!draft.exists()) null
        else { val raw = draft.readBytes(); val b = raw.copyOfRange(1, raw.size); String(if (raw[0] == 'E'.code.toByte()) sealer!!.open(b) else b, Charsets.UTF_8) }
    }.getOrNull().also { draft.delete() }

    /** Waits for pending writes. True when everything so far reached storage. */
    fun flush(): Boolean { io.submit {}.get(); return lastWriteOk && !_openFailed.value }

    private val lastId = java.util.concurrent.atomic.AtomicLong(0)

    /** A new id, never the same as one given before (two asked for in the same moment still differ). */
    fun nextId(): Long {
        val fresh = System.currentTimeMillis() * 1000 + (Math.random() * 999).toLong()
        return lastId.updateAndGet { maxOf(it + 1, fresh) }
    }

    fun saveEntry(e: Entry) {
        val before = _entries.value.firstOrNull { it.id == e.id }
        _entries.update { l -> (l.filterNot { it.id == e.id } + e).sortedByDescending { it.time } }
        // A balanced thought becomes a coping card, unless the person has turned that off or removed it before.
        // A card the person has reworded is theirs: it only follows the entry while it still says what the entry said.
        val s = _settings.value
        val existing = _cards.value.firstOrNull { it.entryId == e.id }
        val untouched = existing != null && before != null && existing.text == before.balanced
        if (e.balanced.isNotBlank() && s.autoCards && e.id !in s.hiddenCardEntries) {
            if (existing == null) _cards.update { l -> (l + Card(nextId(), e.balanced, System.currentTimeMillis(), e.id)).sortedByDescending { it.created } }
            else if (untouched && existing.text != e.balanced) _cards.update { l -> l.map { if (it.id == existing.id) it.copy(text = e.balanced) else it } }
        } else if (e.balanced.isBlank() && untouched) {
            // The balanced thought was cleared: the card made from it goes too.
            _cards.update { l -> l.filterNot { it.id == existing!!.id } }
        }
        persist()
    }

    fun saveCard(c: Card) { _cards.update { l -> (l.filterNot { it.id == c.id } + c).sortedByDescending { it.created } }; persist() }
    fun deleteCard(id: Long) {
        val gone = _cards.value.firstOrNull { it.id == id }
        _cards.update { l -> l.filterNot { it.id == id } }
        if (gone != null && gone.entryId != 0L) _settings.update { it.copy(hiddenCardEntries = (it.hiddenCardEntries + gone.entryId).distinct()) }
        persist()
    }
    fun saveWin(w: Win) { _wins.update { l -> (l.filterNot { it.id == w.id } + w).sortedByDescending { it.time } }; persist() }
    fun saveMeasure(m: Measure) { _measures.update { l -> (l.filterNot { it.id == m.id } + m).sortedByDescending { it.time } }; persist() }
    /** Saves several questionnaires in one write, so a pair is never half saved. */
    fun saveMeasures(list: List<Measure>) {
        val ids = list.map { it.id }.toSet()
        _measures.update { l -> (l.filterNot { it.id in ids } + list).sortedByDescending { it.time } }
        persist()
    }
    fun deleteMeasure(id: Long) { _measures.update { l -> l.filterNot { it.id == id } }; persist() }
    fun markLesson(id: String) { _settings.update { if (id in it.lessonsRead) it else it.copy(lessonsRead = it.lessonsRead + id) }; persist() }
    fun deleteWin(id: Long) { _wins.update { l -> l.filterNot { it.id == id } }; persist() }

    fun deleteEntry(id: Long): Entry? {
        val gone = _entries.value.firstOrNull { it.id == id }
        _entries.update { l -> l.filterNot { it.id == id } }
        // A card made from the entry, still in the entry's words, is part of the entry and goes with it.
        // A card the person reworded is kept as their own, no longer tied to the entry.
        if (gone != null) _cards.update { l ->
            l.mapNotNull { c ->
                when {
                    c.entryId != id -> c
                    c.text == gone.balanced -> null
                    else -> c.copy(entryId = 0)
                }
            }
        }
        persist()
        return gone
    }

    fun saveMood(m: Mood) { _moods.update { l -> (l.filterNot { it.id == m.id } + m).sortedByDescending { it.time } }; persist() }
    fun deleteMood(id: Long) { _moods.update { l -> l.filterNot { it.id == id } }; persist() }

    fun updateSettings(f: (Settings) -> Settings) { _settings.update(f); persist() }

    /** Deletes every entry, rating, card, win and questionnaire. Lock, name, icon and preferences stay as they are. */
    fun clearAll() {
        _entries.value = emptyList(); _moods.value = emptyList(); _cards.value = emptyList(); _wins.value = emptyList(); _measures.value = emptyList()
        _settings.update { Settings(onboarded = true, theme = it.theme, accent = it.accent, reduceMotion = it.reduceMotion, launcherIcon = it.launcherIcon, launcherName = it.launcherName,
            appTitle = it.appTitle, name = it.name, autoCards = it.autoCards, lessonsRead = it.lessonsRead,
            reminders = it.reminders, measuresOn = it.measuresOn, lockEnabled = it.lockEnabled, lockBiometric = it.lockBiometric, pinHash = it.pinHash, pinSalt = it.pinSalt, pinLength = it.pinLength, screenPrivacy = it.screenPrivacy) }
        undoBytes = null
        // Copies of an older diary that couldn't be opened are the person's writing too, so they go as well.
        file.parentFile?.listFiles()?.filter { it.name.startsWith(file.name + ".unreadable-") }?.forEach { runCatching { it.delete() } }
        draft.delete()
        persist()
    }

    companion object {
        fun open(context: Context, sealer: Sealer? = KeystoreSealer()): Store = Store(File(context.filesDir, "minddiary.dat"), sealer)
    }
}
