package com.mkx.hrttracker.wear

import com.mkx.hrttracker.widget.WidgetDoseRow
import com.mkx.hrttracker.widget.WidgetDoseStatus
import com.mkx.hrttracker.widget.WidgetSnapshotRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WearSnapshotSinkTest {
    @Test
    fun toWearDoseSnapshot_excludesManualRows() {
        val snapshot = snapshot(
            rows = listOf(
                row(groupUuid = "group", isManual = false),
                row(groupUuid = null, isManual = true),
            )
        )

        assertEquals(1, snapshot.toWearDoseSnapshot().rows.size)
    }

    @Test
    fun toWearDoseSnapshot_redactsMedicationDetailsWhenSettingIsEnabled() {
        val snapshot = snapshot(
            hideMedicationDetails = true,
            rows = listOf(row(groupUuid = "group", isManual = false)),
        )

        val row = snapshot.toWearDoseSnapshot().rows.single()

        assertEquals("Evening", row.groupName)
        assertTrue(row.medicationName.isEmpty())
        assertTrue(row.routeLabel.isEmpty())
        assertTrue(row.doseText.isEmpty())
    }

    private fun snapshot(
        hideMedicationDetails: Boolean = false,
        rows: List<WidgetDoseRow>,
    ): WidgetSnapshotRecord = WidgetSnapshotRecord(
        schemaVersion = 1,
        zoneId = "UTC",
        anchorDateEpochDay = 1L,
        doneCount = 0,
        totalCount = 1,
        manualCount = 0,
        hasActiveGroups = true,
        hideMedicationDetails = hideMedicationDetails,
        adaptiveColorEnabled = true,
        e2DisplayUnit = "PG_ML",
        appLanguageTag = "en",
        doseRows = rows,
        pkProjection = null,
    )

    private fun row(
        groupUuid: String?,
        isManual: Boolean,
    ): WidgetDoseRow = WidgetDoseRow(
        medicationName = "Estradiol",
        groupName = "Evening",
        colorKey = null,
        routeLabel = "Oral",
        doseText = "2 mg",
        status = WidgetDoseStatus.DUE_SOON,
        scheduledAt = LocalDateTime.of(2026, 7, 26, 21, 0),
        trailingText = "21:00",
        isManualRecord = isManual,
        contextChip = null,
        groupUuid = groupUuid,
        scheduleTimeUuid = "slot",
    )
}
