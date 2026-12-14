package org.example.mobile.core.domain

import org.example.mobile.core.domain.call.CallSettings
import org.example.mobile.core.domain.call.NumberEntry
import org.example.mobile.core.domain.call.ReportCategory
import org.example.mobile.core.domain.call.ScreeningEvent
import org.example.mobile.core.domain.incident.Incident
import org.example.mobile.core.domain.incident.IncidentType

interface CallProtectionStore {
    fun settings(): CallSettings
    fun saveSettings(value: CallSettings)
    fun blocked(): List<NumberEntry>
    fun allowed(): List<NumberEntry>
    fun block(key: String, label: String)
    fun allow(key: String, label: String)
    fun remove(key: String)
    fun history(): List<ScreeningEvent>
    fun clearHistory()
    fun report(key: String, category: ReportCategory)
    fun reportCount(): Int
    fun clearAll()
}

interface IncidentStore {
    fun list(): List<Incident>
    fun create(type: IncidentType, note: String): Incident
    fun update(incident: Incident)
    fun delete(id: String)
    fun clearAll()
}
