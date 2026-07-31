package com.mkx.hrttracker.wear

import android.content.Context
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.StateBuilders
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.expression.dynamicDataMapOf
import androidx.wear.protolayout.expression.mapTo
import androidx.wear.protolayout.expression.stringAppDataKey
import androidx.wear.protolayout.material3.Typography.BODY_MEDIUM
import androidx.wear.protolayout.material3.Typography.TITLE_SMALL
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textButton
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.modifiers.loadAction
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures

private val SELECTED_SLOT_KEY = stringAppDataKey("selected_slot")

class FeatherlineTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest) =
        Futures.immediateFuture(buildTile(requestParams))

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest) =
        Futures.immediateFuture(
            Resources.Builder()
                .setVersion(TILE_RESOURCE_VERSION)
                .build()
        )

    private fun buildTile(requestParams: RequestBuilders.TileRequest): Tile {
        WearSyncManager.requestSnapshot(this)
        val snapshot = WearSnapshotStore.read(this)
        val selectedToken = requestParams.currentState.stateMap[SELECTED_SLOT_KEY]
        val selectedSlot = selectedToken?.let { snapshot?.findSlot(it) }
            ?.takeIf { it.isQuickLoggable() }
        if (selectedSlot != null) {
            WearSyncManager.logDose(this, selectedSlot)
            markTileSent(this, selectedSlot.actionToken)
        }

        val slot = snapshot?.nextActionableSlot()
        val sentToken = recentTileSentToken(this)
        val layout = materialScope(this, requestParams.deviceConfiguration) {
            primaryLayout(
                titleSlot = {
                    text(
                        (
                                snapshot?.estradiol?.let { estradiol ->
                                    "E2 ~${estradiol.currentValueText} ${estradiol.unitLabel}"
                                } ?: snapshot?.let {
                                    getString(
                                        R.string.wear_done_count,
                                        it.doneCount,
                                        it.totalCount,
                                    )
                                } ?: getString(R.string.app_name)
                                ).layoutString,
                        typography = TITLE_SMALL,
                    )
                },
                mainSlot = {
                    val column = LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)

                    if (slot == null) {
                        column.addContent(
                            text(
                                getString(
                                    if (snapshot == null) {
                                        R.string.wear_connect_phone
                                    } else {
                                        R.string.wear_all_done
                                    }
                                ).layoutString,
                                typography = BODY_MEDIUM,
                                maxLines = 3,
                            )
                        )
                    } else {
                        column.addContent(
                            text(
                                slot.groupName.layoutString,
                                typography = TITLE_SMALL,
                                maxLines = 1,
                            )
                        )
                        column.addContent(
                            text(
                                "${slot.scheduledTimeText()} · ${slot.medicationSummary}".layoutString,
                                typography = BODY_MEDIUM,
                                maxLines = 2,
                            )
                        )
                        if (slot.isQuickLoggable()) {
                            column.addContent(
                                LayoutElementBuilders.Spacer.Builder()
                                    .setHeight(DimensionBuilders.dp(8f))
                                    .build()
                            )
                            column.addContent(
                                textButton(
                                    onClick = clickable(
                                        action = loadAction(
                                            dynamicDataMapOf(
                                                SELECTED_SLOT_KEY mapTo slot.actionToken
                                            )
                                        )
                                    ),
                                    width = DimensionBuilders.dp(118f),
                                    height = DimensionBuilders.dp(48f),
                                    labelContent = {
                                        text(
                                            getString(
                                                if (sentToken == slot.actionToken) {
                                                    R.string.wear_sent
                                                } else {
                                                    R.string.wear_log
                                                }
                                            ).layoutString,
                                            typography = BODY_MEDIUM,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            )
                        }
                    }
                    column.build()
                },
            )
        }

        return Tile.Builder()
            .setResourcesVersion(TILE_RESOURCE_VERSION)
            .setFreshnessIntervalMillis(5 * 60 * 1_000L)
            .setTileTimeline(Timeline.fromLayoutElement(layout))
            .setState(StateBuilders.State.Builder().build())
            .build()
    }
}

private fun markTileSent(context: Context, actionToken: String) {
    context.getSharedPreferences(TILE_PREFERENCES, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SENT_TOKEN, actionToken)
        .putLong(KEY_SENT_AT, System.currentTimeMillis())
        .apply()
}

private fun recentTileSentToken(context: Context): String? {
    val preferences = context.getSharedPreferences(TILE_PREFERENCES, Context.MODE_PRIVATE)
    val sentAt = preferences.getLong(KEY_SENT_AT, 0L)
    return if (System.currentTimeMillis() - sentAt <= SENT_FEEDBACK_MILLIS) {
        preferences.getString(KEY_SENT_TOKEN, null)
    } else {
        null
    }
}

private const val TILE_RESOURCE_VERSION = "1"
private const val TILE_PREFERENCES = "featherline_tile"
private const val KEY_SENT_TOKEN = "sent_token"
private const val KEY_SENT_AT = "sent_at"
private const val SENT_FEEDBACK_MILLIS = 1_500L
