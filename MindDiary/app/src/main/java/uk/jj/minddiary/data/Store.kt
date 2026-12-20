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

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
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
        c.init(Cipher.ENCRYPT_MODE, key())
        val iv = c.iv
        return byteArrayOf(iv.size.toByte()) + iv + c.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray {
        val n = sealed[0].toInt()
        val iv = sealed.copyOfRange(1, 1 + n)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return c.doFinal(sealed, 1 + n, sealed.size - 1 - n)
    }
}

/** Everything lives in one private, encrypted file. First byte: 'E' sealed, 'P' plain (tests only). */
class Store(private val file: File, private val sealer: Sealer?) {

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "minddiary-store").apply { isDaemon = true } }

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
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    val moods: StateFlow<List<Mood>> = _moods.asStateFlow()
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val revision: StateFlow<Long> = _revision.asStateFlow()

    init { load() }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val raw = file.readBytes()
            val body = when (raw.firstOrNull()) {
                'E'.code.toByte() -> sealer!!.open(raw.copyOfRange(1, raw.size))
                else -> raw.copyOfRange(1, raw.size)
            }
            loadFrom(JSONObject(String(body, Charsets.UTF_8)))
        }.onFailure {
            // Keep a copy of anything that could not be read rather than overwrite it.
            runCatching { file.copyTo(File(file.parentFile, file.name + ".unreadable-" + System.currentTimeMillis())) }
        }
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
        val before = snapshot()
        val here = _settings.value
        if (runCatching { loadFrom(o) }.isFailure) { loadFrom(JSONObject(String(before, Charsets.UTF_8))); return false }
        _settings.update { it.copy(onboarded = true, lockEnabled = here.lockEnabled, lockBiometric = here.lockBiometric, pinHash = here.pinHash, pinSalt = here.pinSalt,
            pinLength = here.pinLength, launcherIcon = here.launcherIcon, launcherName = here.launcherName, reminders = here.reminders, screenPrivacy = here.screenPrivacy) }
        undoBytes = before
        persist()
        return true
    }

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
        val bytes = snapshot()
        _revision.value = _revision.value + 1
        io.execute { writeNow(bytes) }
    }

    @Synchronized
    private fun writeNow(plain: ByteArray) {
        val sealer = sealer
        val out = if (sealer == null) byteArrayOf('P'.code.toByte()) + plain
        else {
            // Never fall back to writing the diary unencrypted. If sealing fails, try once more, then keep the last good file;
            // everything stays in memory and goes into the next write.
            val sealed = runCatching { sealer.seal(plain) }.recoverCatching { sealer.seal(plain) }.getOrNull() ?: return
            byteArrayOf('E'.code.toByte()) + sealed
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            tmp.writeBytes(out)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    /** Waits for pending writes. */
    fun flush() { io.submit {}.get() }

    fun nextId(): Long = System.currentTimeMillis() * 1000 + (Math.random() * 999).toLong()

    fun saveEntry(e: Entry) {
        _entries.update { l -> (l.filterNot { it.id == e.id } + e).sortedByDescending { it.time } }
        // A balanced thought becomes a coping card, unless the person has turned that off or removed it before.
        val s = _settings.value
        if (e.balanced.isNotBlank() && s.autoCards && e.id !in s.hiddenCardEntries) {
            val existing = _cards.value.firstOrNull { it.entryId == e.id }
            if (existing == null) _cards.update { l -> (l + Card(nextId(), e.balanced, System.currentTimeMillis(), e.id)).sortedByDescending { it.created } }
            else if (existing.text != e.balanced) _cards.update { l -> l.map { if (it.id == existing.id) it.copy(text = e.balanced) else it } }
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
    fun deleteMeasure(id: Long) { _measures.update { l -> l.filterNot { it.id == id } }; persist() }
    fun markLesson(id: String) { _settings.update { if (id in it.lessonsRead) it else it.copy(lessonsRead = it.lessonsRead + id) }; persist() }
    fun deleteWin(id: Long) { _wins.update { l -> l.filterNot { it.id == id } }; persist() }

    fun deleteEntry(id: Long): Entry? {
        val gone = _entries.value.firstOrNull { it.id == id }
        _entries.update { l -> l.filterNot { it.id == id } }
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
        persist()
    }

    companion object {
        fun open(context: Context, sealer: Sealer? = KeystoreSealer()): Store = Store(File(context.filesDir, "minddiary.dat"), sealer)
    }
}
