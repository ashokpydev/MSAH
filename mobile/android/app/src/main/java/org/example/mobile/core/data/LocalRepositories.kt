package org.example.mobile.core.data

import android.content.Context
import org.example.mobile.core.domain.CallProtectionStore
import org.example.mobile.core.domain.IncidentStore
import org.example.mobile.core.domain.ScreeningOutcome
import org.example.mobile.core.domain.ScreeningReason
import org.example.mobile.core.domain.call.CallRules
import org.example.mobile.core.domain.call.CallSettings
import org.example.mobile.core.domain.call.NumberEntry
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.core.domain.call.ScreeningEvent
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentStatus
import org.example.mobile.core.domain.incident.IncidentType
import org.example.mobile.core.domain.incident.RecoveryStep
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local call-protection data: block/allow lists, settings, screening history and
 * user reports. Everything is encrypted at rest and never leaves the device.
 * History keeps masked numbers only and is bounded (CALL-008).
 */
class CallProtectionRepository(context: Context) : CallProtectionStore {
    private val store = SecureStore(context, "call_protection")
    private val lock = Any()

    override fun settings(): CallSettings = synchronized(lock) {
        val json = store.getString(KEY_SETTINGS)?.let(::JSONObject) ?: return CallSettings()
        CallSettings(
            screeningEnabled = json.optBoolean("screening", true),
            autoBlockEnabled = json.optBoolean("auto_block", false),
        )
    }

    override fun saveSettings(value: CallSettings) = synchronized(lock) {
        store.putString(
            KEY_SETTINGS,
            JSONObject().put("screening", value.screeningEnabled).put("auto_block", value.autoBlockEnabled)
                .toString(),
        )
    }

    override fun blocked(): List<NumberEntry> = readEntries(KEY_BLOCKED)

    override fun allowed(): List<NumberEntry> = readEntries(KEY_ALLOWED)

    /** A number lives on at most one list; adding to one removes it from the other. */
    override fun block(key: String, label: String) = synchronized(lock) {
        writeEntries(KEY_ALLOWED, readEntries(KEY_ALLOWED).filterNot { it.key == key })
        writeEntries(
            KEY_BLOCKED,
            readEntries(KEY_BLOCKED).filterNot { it.key == key } +
                NumberEntry(key, label.take(40), System.currentTimeMillis()),
        )
    }

    override fun allow(key: String, label: String) = synchronized(lock) {
        writeEntries(KEY_BLOCKED, readEntries(KEY_BLOCKED).filterNot { it.key == key })
        writeEntries(
            KEY_ALLOWED,
            readEntries(KEY_ALLOWED).filterNot { it.key == key } +
                NumberEntry(key, label.take(40), System.currentTimeMillis()),
        )
    }

    override fun remove(key: String) = synchronized(lock) {
        writeEntries(KEY_BLOCKED, readEntries(KEY_BLOCKED).filterNot { it.key == key })
        writeEntries(KEY_ALLOWED, readEntries(KEY_ALLOWED).filterNot { it.key == key })
    }

    fun rules(): CallRules = CallRules(
        settings = settings(),
        blocked = blocked().map { it.key }.toSet(),
        allowed = allowed().map { it.key }.toSet(),
    )

    override fun history(): List<ScreeningEvent> = synchronized(lock) {
        val array = store.getString(KEY_HISTORY)?.let(::JSONArray) ?: return emptyList()
        val cutoff = System.currentTimeMillis() - HISTORY_RETENTION_MS
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val event = ScreeningEvent(
                maskedNumber = item.optString("number"),
                outcome = enumOrNull<ScreeningOutcome>(item.optString("outcome")) ?: return@mapNotNull null,
                reason = enumOrNull<ScreeningReason>(item.optString("reason")) ?: return@mapNotNull null,
                at = item.optLong("at"),
            )
            event.takeIf { it.at >= cutoff }
        }.sortedByDescending { it.at }
    }

    fun recordScreening(event: ScreeningEvent) = synchronized(lock) {
        val events = (listOf(event) + history()).take(MAX_HISTORY)
        val array = JSONArray()
        events.forEach {
            array.put(
                JSONObject().put("number", it.maskedNumber).put("outcome", it.outcome.name)
                    .put("reason", it.reason.name).put("at", it.at),
            )
        }
        store.putString(KEY_HISTORY, array.toString())
    }

    override fun clearHistory() = synchronized(lock) { store.putString(KEY_HISTORY, "[]") }

    /** CALL-007: kept locally until an authenticated reporting endpoint is approved. */
    override fun report(key: String, category: ReportCategory) = synchronized(lock) {
        val array = store.getString(KEY_REPORTS)?.let(::JSONArray) ?: JSONArray()
        array.put(JSONObject().put("key", key).put("category", category.name).put("at", System.currentTimeMillis()))
        store.putString(KEY_REPORTS, array.toString())
    }

    override fun reportCount(): Int = synchronized(lock) {
        store.getString(KEY_REPORTS)?.let(::JSONArray)?.length() ?: 0
    }

    override fun clearAll() = synchronized(lock) { store.clear() }

    private fun readEntries(name: String): List<NumberEntry> = synchronized(lock) {
        val array = store.getString(name)?.let(::JSONArray) ?: return emptyList()
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let {
                NumberEntry(it.optString("key"), it.optString("label"), it.optLong("at"))
            }
        }.filter { it.key.isNotEmpty() }
    }

    private fun writeEntries(name: String, entries: List<NumberEntry>) {
        val array = JSONArray()
        entries.take(MAX_LIST).forEach {
            array.put(JSONObject().put("key", it.key).put("label", it.label).put("at", it.addedAt))
        }
        store.putString(name, array.toString())
    }

    private companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_BLOCKED = "blocked"
        const val KEY_ALLOWED = "allowed"
        const val KEY_HISTORY = "history"
        const val KEY_REPORTS = "reports"
        const val MAX_HISTORY = 200
        const val MAX_LIST = 500
        const val HISTORY_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
    }
}

/** Local incident records (INC-001, INC-008). */
class IncidentRepository(context: Context) : IncidentStore {
    private val store = SecureStore(context, "incidents")
    private val lock = Any()

    override fun list(): List<Incident> = synchronized(lock) {
        val array = store.getString(KEY)?.let(::JSONArray) ?: return emptyList()
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val steps = item.optJSONArray("steps") ?: JSONArray()
            Incident(
                id = item.optString("id"),
                type = enumOrNull<IncidentType>(item.optString("type")) ?: IncidentType.OTHER,
                note = item.optString("note"),
                createdAt = item.optLong("created"),
                status = enumOrNull<IncidentStatus>(item.optString("status")) ?: IncidentStatus.OPEN,
                completedSteps = (0 until steps.length())
                    .mapNotNull { enumOrNull<RecoveryStep>(steps.optString(it)) }.toSet(),
            )
        }.sortedByDescending { it.createdAt }
    }

    override fun create(type: IncidentType, note: String): Incident = synchronized(lock) {
        val incident = Incident(
            id = UUID.randomUUID().toString(),
            type = type,
            note = note.take(1000),
            createdAt = System.currentTimeMillis(),
            status = IncidentStatus.OPEN,
            completedSteps = emptySet(),
        )
        save(listOf(incident) + list())
        incident
    }

    override fun update(incident: Incident) = synchronized(lock) {
        save(list().map { if (it.id == incident.id) incident else it })
    }

    override fun delete(id: String) = synchronized(lock) { save(list().filterNot { it.id == id }) }

    override fun clearAll() = synchronized(lock) { store.clear() }

    private fun save(items: List<Incident>) {
        val array = JSONArray()
        items.take(100).forEach { incident ->
            array.put(
                JSONObject()
                    .put("id", incident.id)
                    .put("type", incident.type.name)
                    .put("note", incident.note)
                    .put("created", incident.createdAt)
                    .put("status", incident.status.name)
                    .put("steps", JSONArray(incident.completedSteps.map { it.name })),
            )
        }
        store.putString(KEY, array.toString())
    }

    private companion object {
        const val KEY = "items"
    }
}

internal inline fun <reified T : Enum<T>> enumOrNull(value: String?): T? =
    enumValues<T>().firstOrNull { it.name == value }
