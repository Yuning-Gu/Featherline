package com.mkx.hrttracker.wear

import android.content.Context
import com.google.android.gms.wearable.Wearable
import com.mkx.hrttracker.wear.protocol.WEAR_LOG_DOSE_PATH
import com.mkx.hrttracker.wear.protocol.WEAR_REQUEST_SNAPSHOT_PATH
import com.mkx.hrttracker.wear.protocol.WearLogDoseCommand
import com.mkx.hrttracker.wear.protocol.WearProtocolCodec
import java.util.UUID

object WearSyncManager {
    fun requestSnapshot(context: Context) {
        sendToConnectedNodes(
            context = context,
            path = WEAR_REQUEST_SNAPSHOT_PATH,
            payload = byteArrayOf(),
        )
    }

    fun logDose(
        context: Context,
        slot: WearDoseSlot,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val payload = WearProtocolCodec.encodeLogDoseCommand(
            WearLogDoseCommand(
                requestId = UUID.randomUUID().toString(),
                groupUuid = slot.groupUuid,
                scheduleTimeUuid = slot.scheduleTimeUuid,
                scheduledAt = slot.scheduledAt,
            )
        )
        sendToConnectedNodes(
            context = context,
            path = WEAR_LOG_DOSE_PATH,
            payload = payload,
            onComplete = onComplete,
        )
    }

    private fun sendToConnectedNodes(
        context: Context,
        path: String,
        payload: ByteArray,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val appContext = context.applicationContext
        Wearable.getNodeClient(appContext).connectedNodes
            .addOnSuccessListener { nodes ->
                if (nodes.isEmpty()) {
                    onComplete(false)
                    return@addOnSuccessListener
                }
                var remaining = nodes.size
                var sent = false
                nodes.forEach { node ->
                    Wearable.getMessageClient(appContext)
                        .sendMessage(node.id, path, payload)
                        .addOnSuccessListener {
                            sent = true
                            remaining -= 1
                            if (remaining == 0) onComplete(sent)
                        }
                        .addOnFailureListener {
                            remaining -= 1
                            if (remaining == 0) onComplete(sent)
                        }
                }
            }
            .addOnFailureListener { onComplete(false) }
    }
}
