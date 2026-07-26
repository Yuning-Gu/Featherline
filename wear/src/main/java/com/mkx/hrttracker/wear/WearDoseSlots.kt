package com.mkx.hrttracker.wear

import com.mkx.hrttracker.wear.protocol.WearDoseRow
import com.mkx.hrttracker.wear.protocol.WearDoseSnapshot
import com.mkx.hrttracker.wear.protocol.WearDoseStatus

data class WearDoseSlot(
    val groupUuid: String,
    val scheduleTimeUuid: String?,
    val scheduledAt: String,
    val groupName: String,
    val medicationSummary: String,
    val status: WearDoseStatus,
) {
    val actionToken: String
        get() = listOf(groupUuid, scheduleTimeUuid.orEmpty(), scheduledAt)
            .joinToString(ACTION_TOKEN_SEPARATOR)
}

fun WearDoseSnapshot.doseSlots(): List<WearDoseSlot> =
    rows
        .filter { it.groupUuid != null }
        .groupBy { row ->
            Triple(row.groupUuid.orEmpty(), row.scheduleTimeUuid, row.scheduledAt)
        }
        .map { (key, rows) ->
            WearDoseSlot(
                groupUuid = key.first,
                scheduleTimeUuid = key.second,
                scheduledAt = key.third,
                groupName = rows.first().groupName,
                medicationSummary = rows.joinToString(separator = " · ") {
                    buildMedicationSummary(it)
                },
                status = rows.minBy(::statusPriority).status,
            )
        }
        .sortedBy(WearDoseSlot::scheduledAt)

fun WearDoseSnapshot.nextActionableSlot(): WearDoseSlot? {
    val slots = doseSlots()
    return slots.firstOrNull { it.status == WearDoseStatus.DUE_SOON }
        ?: slots.lastOrNull { it.status == WearDoseStatus.OVERDUE }
        ?: slots.firstOrNull { it.status == WearDoseStatus.UPCOMING }
}

fun WearDoseSnapshot.findSlot(actionToken: String): WearDoseSlot? =
    doseSlots().firstOrNull { it.actionToken == actionToken }

private fun buildMedicationSummary(row: WearDoseRow): String =
    listOf(row.medicationName, row.doseText)
        .filter(String::isNotBlank)
        .joinToString(" ")

private fun statusPriority(row: WearDoseRow): Int = when (row.status) {
    WearDoseStatus.DUE_SOON -> 0
    WearDoseStatus.OVERDUE -> 1
    WearDoseStatus.UPCOMING -> 2
    WearDoseStatus.DONE -> 3
    WearDoseStatus.LOGGED_OUT_OF_WINDOW -> 4
}

private const val ACTION_TOKEN_SEPARATOR = "\u001f"
