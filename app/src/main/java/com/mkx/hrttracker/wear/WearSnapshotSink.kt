package com.mkx.hrttracker.wear

import com.mkx.hrttracker.wear.protocol.WearDoseRow
import com.mkx.hrttracker.wear.protocol.WearDoseSnapshot
import com.mkx.hrttracker.wear.protocol.WearDoseStatus
import com.mkx.hrttracker.widget.WidgetDoseStatus
import com.mkx.hrttracker.widget.WidgetSnapshotRecord
import dagger.Module
import dagger.multibindings.Multibinds
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

interface WearSnapshotSink {
    suspend fun publish(snapshot: WearDoseSnapshot)
}

fun WidgetSnapshotRecord.toWearDoseSnapshot(
    generatedAtEpochMillis: Long = System.currentTimeMillis(),
): WearDoseSnapshot = WearDoseSnapshot(
    generatedAtEpochMillis = generatedAtEpochMillis,
    zoneId = zoneId,
    anchorDateEpochDay = anchorDateEpochDay,
    doneCount = doneCount,
    totalCount = totalCount,
    hideMedicationDetails = hideMedicationDetails,
    appLanguageTag = appLanguageTag,
    rows = doseRows
        .filter { row -> row.groupUuid != null && !row.isManualRecord }
        .take(MAX_WEAR_ROWS)
        .map { row ->
            WearDoseRow(
                medicationName = if (hideMedicationDetails) "" else row.medicationName,
                groupName = row.groupName,
                routeLabel = if (hideMedicationDetails) "" else row.routeLabel,
                doseText = if (hideMedicationDetails) "" else row.doseText,
                status = when (row.status) {
                    WidgetDoseStatus.DONE -> WearDoseStatus.DONE
                    WidgetDoseStatus.DUE_SOON -> WearDoseStatus.DUE_SOON
                    WidgetDoseStatus.OVERDUE -> WearDoseStatus.OVERDUE
                    WidgetDoseStatus.UPCOMING -> WearDoseStatus.UPCOMING
                    WidgetDoseStatus.LOGGED_OUT_OF_WINDOW ->
                        WearDoseStatus.LOGGED_OUT_OF_WINDOW
                },
                scheduledAt = row.scheduledAt.toString(),
                trailingText = row.trailingText,
                groupUuid = row.groupUuid,
                scheduleTimeUuid = row.scheduleTimeUuid,
            )
        },
)

@Module
@InstallIn(SingletonComponent::class)
abstract class WearSnapshotSinkModule {
    @Multibinds
    abstract fun sinks(): Set<WearSnapshotSink>
}

private const val MAX_WEAR_ROWS = 64
