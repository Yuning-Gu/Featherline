package com.mkx.hrttracker.wear

import com.mkx.hrttracker.wear.protocol.WearDoseRow
import com.mkx.hrttracker.wear.protocol.WearDoseSnapshot
import com.mkx.hrttracker.wear.protocol.WearDoseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WearDoseSlotsTest {
    @Test
    fun doseSlots_groupsMedicationRowsForOneScheduledSlot() {
        val snapshot = snapshot(
            row("Estradiol", "2 mg", WearDoseStatus.DUE_SOON),
            row("Spironolactone", "50 mg", WearDoseStatus.DONE),
        )

        val slot = snapshot.doseSlots().single()

        assertEquals("Estradiol 2 mg · Spironolactone 50 mg", slot.medicationSummary)
        assertEquals(WearDoseStatus.DUE_SOON, slot.status)
    }

    @Test
    fun nextActionableSlot_prefersDueSoonOverOverdueAndUpcoming() {
        val snapshot = snapshot(
            row(
                "Earlier",
                "1 mg",
                WearDoseStatus.OVERDUE,
                scheduledAt = "2026-07-26T08:00",
            ),
            row(
                "Now",
                "2 mg",
                WearDoseStatus.DUE_SOON,
                scheduledAt = "2026-07-26T12:00",
                groupUuid = "due",
            ),
            row(
                "Later",
                "3 mg",
                WearDoseStatus.UPCOMING,
                scheduledAt = "2026-07-26T20:00",
            ),
        )

        assertEquals("due", snapshot.nextActionableSlot()?.groupUuid)
    }

    @Test
    fun nextActionableSlot_isNullWhenEverythingIsDone() {
        val snapshot = snapshot(row("Done", "2 mg", WearDoseStatus.DONE))

        assertNull(snapshot.nextActionableSlot())
    }

    private fun snapshot(vararg rows: WearDoseRow): WearDoseSnapshot = WearDoseSnapshot(
        generatedAtEpochMillis = 1L,
        zoneId = "UTC",
        anchorDateEpochDay = 1L,
        doneCount = 0,
        totalCount = rows.size,
        hideMedicationDetails = false,
        appLanguageTag = "en",
        rows = rows.toList(),
    )

    private fun row(
        medicationName: String,
        doseText: String,
        status: WearDoseStatus,
        scheduledAt: String = "2026-07-26T12:00",
        groupUuid: String = "group",
    ): WearDoseRow = WearDoseRow(
        medicationName = medicationName,
        groupName = "Daily",
        routeLabel = "Oral",
        doseText = doseText,
        status = status,
        scheduledAt = scheduledAt,
        trailingText = null,
        groupUuid = groupUuid,
        scheduleTimeUuid = "slot",
    )
}
