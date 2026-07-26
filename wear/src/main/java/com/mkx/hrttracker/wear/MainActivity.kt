package com.mkx.hrttracker.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkx.hrttracker.wear.protocol.WearDoseStatus
import com.mkx.hrttracker.wear.protocol.WearEstradiolSnapshot
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = featherlineWearColorScheme) {
                FeatherlineWearScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WearSyncManager.requestSnapshot(this)
    }
}

@Composable
private fun FeatherlineWearScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val snapshot by remember(context) {
        WearSnapshotStore.observe(context)
    }.collectAsState(initial = WearSnapshotStore.read(context))
    var feedback by remember { mutableStateOf<WearFeedback?>(null) }

    LaunchedEffect(Unit) {
        WearSyncManager.requestSnapshot(context)
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        val current = snapshot
        if (current == null) {
            EmptyWearState()
            return@Surface
        }

        val todaySlots = current.todayDoseSlots()
        val nextSlot = current.nextActionableSlot()
        val logSlot: (WearDoseSlot) -> Unit = { slot ->
            feedback = WearFeedback.Sending(slot.actionToken)
            WearSyncManager.logDose(context, slot) { sent ->
                feedback = if (sent) {
                    WearFeedback.Sent(slot.actionToken)
                } else {
                    WearFeedback.Failed(slot.actionToken)
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(
                        R.string.wear_done_count,
                        current.doneCount,
                        current.totalCount,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }

            current.estradiol?.let { estradiol ->
                item {
                    WearEstradiolCard(estradiol)
                }
            }

            if (nextSlot != null) {
                item {
                    WearSectionTitle(stringResource(R.string.wear_next_dose))
                }
                item {
                    WearDoseCard(
                        slot = nextSlot,
                        feedback = feedback,
                        showQuickLog = true,
                        onLog = { logSlot(nextSlot) },
                    )
                }
            }

            item {
                WearSectionTitle(stringResource(R.string.wear_today_plan))
            }

            if (todaySlots.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.wear_all_done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                items(todaySlots, key = WearDoseSlot::actionToken) { slot ->
                    WearPlanRow(slot)
                }
            }

            if (current.estradiol != null) {
                item {
                    Text(
                        text = stringResource(R.string.wear_estimate_disclaimer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                    )
                }
            }
        }
    }

    LaunchedEffect(feedback) {
        if (feedback is WearFeedback.Sent) {
            delay(900)
            WearSyncManager.requestSnapshot(context)
            delay(1_100)
            feedback = null
        } else if (feedback is WearFeedback.Failed) {
            delay(2_000)
            feedback = null
        }
    }
}

@Composable
private fun EmptyWearState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.wear_connect_phone),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun WearDoseCard(
    slot: WearDoseSlot,
    feedback: WearFeedback?,
    showQuickLog: Boolean,
    onLog: () -> Unit,
) {
    val isLoggable = showQuickLog && slot.isQuickLoggable()
    val isThisSlot = feedback?.actionToken == slot.actionToken
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when (slot.status) {
                WearDoseStatus.OVERDUE -> MaterialTheme.colorScheme.errorContainer
                WearDoseStatus.DUE_SOON -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = slot.groupName,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                text = slot.medicationSummary,
                modifier = Modifier.padding(top = 2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 15.sp,
            )
            Text(
                text = "${slot.scheduledTimeText()} · ${statusText(slot.status)}",
                modifier = Modifier.padding(top = 4.dp),
                color = statusColor(slot.status),
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
            )
            if (isLoggable) {
                Button(
                    onClick = onLog,
                    enabled = !isThisSlot || feedback is WearFeedback.Failed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                    contentPadding = PaddingValues(vertical = 7.dp),
                ) {
                    Text(
                        text = when {
                            isThisSlot && feedback is WearFeedback.Sending ->
                                stringResource(R.string.wear_syncing)

                            isThisSlot && feedback is WearFeedback.Sent ->
                                stringResource(R.string.wear_sent)

                            isThisSlot && feedback is WearFeedback.Failed ->
                                stringResource(R.string.wear_no_phone)

                            else -> stringResource(R.string.wear_log)
                        },
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun WearEstradiolCard(estradiol: WearEstradiolSnapshot) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.wear_estimated_e2),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                text = "~${estradiol.currentValueText} ${estradiol.unitLabel}",
                modifier = Modifier.padding(top = 2.dp),
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
            )
            WearConcentrationChart(
                estradiol = estradiol,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .padding(top = 10.dp),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.wear_48_hours_ago),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.wear_now),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                )
            }
        }
    }
}

@Composable
private fun WearConcentrationChart(
    estradiol: WearEstradiolSnapshot,
    modifier: Modifier = Modifier,
) {
    val normalized = estradiol.normalizedSamples()
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)
    Canvas(modifier = modifier) {
        if (normalized.size < 2) return@Canvas
        drawLine(
            color = gridColor,
            start = androidx.compose.ui.geometry.Offset(0f, size.height / 2f),
            end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
        )
        val path = Path()
        normalized.forEachIndexed { index, value ->
            val x = size.width * index / normalized.lastIndex
            val y = size.height - value * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(
            color = lineColor,
            radius = 4.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(
                x = size.width,
                y = size.height - normalized.last() * size.height,
            ),
        )
    }
}

@Composable
private fun WearPlanRow(slot: WearDoseSlot) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "${slot.scheduledTimeText()} · ${slot.groupName}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
            Text(
                text = slot.medicationSummary,
                modifier = Modifier.padding(top = 2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 14.sp,
            )
            Text(
                text = statusText(slot.status),
                modifier = Modifier.padding(top = 3.dp),
                color = statusColor(slot.status),
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun WearSectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
    )
}

@Composable
private fun statusText(status: WearDoseStatus): String = stringResource(
    when (status) {
        WearDoseStatus.DONE -> R.string.wear_status_done
        WearDoseStatus.DUE_SOON -> R.string.wear_status_due
        WearDoseStatus.OVERDUE -> R.string.wear_status_overdue
        WearDoseStatus.UPCOMING -> R.string.wear_status_upcoming
        WearDoseStatus.LOGGED_OUT_OF_WINDOW -> R.string.wear_status_logged_outside
    }
)

@Composable
private fun statusColor(status: WearDoseStatus): Color = when (status) {
    WearDoseStatus.OVERDUE -> MaterialTheme.colorScheme.error
    WearDoseStatus.DUE_SOON -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private sealed interface WearFeedback {
    val actionToken: String

    data class Sending(override val actionToken: String) : WearFeedback
    data class Sent(override val actionToken: String) : WearFeedback
    data class Failed(override val actionToken: String) : WearFeedback
}

private val featherlineWearColorScheme = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF18204C),
    primaryContainer = Color(0xFF303868),
    onPrimaryContainer = Color(0xFFDDE1FF),
    surface = Color.Black,
    onSurface = Color(0xFFE4E2E9),
    surfaceVariant = Color(0xFF25262D),
    onSurfaceVariant = Color(0xFFC6C5D0),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5A1A19),
)
