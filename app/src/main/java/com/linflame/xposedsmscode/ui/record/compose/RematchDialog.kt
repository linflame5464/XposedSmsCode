package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.HistoryRematch
import com.linflame.xposedsmscode.ui.component.PageProgressBar
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor
import com.linflame.xposedsmscode.ui.rule.displayName
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private sealed interface RematchState {
    data class Scanning(val done: Int = 0, val total: Int = 0) : RematchState
    class Ready(val plan: HistoryRematch.Plan) : RematchState
    data object Saving : RematchState
    class Completed(val written: Int, val skipped: Int) : RematchState
    class Failed(val message: Int) : RematchState
}

// Progress and completion have one producer. Only the UI collector writes Compose state.
private fun scanHistory(context: Context, ids: Set<Long>?) = channelFlow<RematchState> {
    val plan = runInterruptible(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        HistoryRematch.preview(DBManager.get(context), prefs, ids) { done, total ->
            trySend(RematchState.Scanning(done, total))
        }
    }
    send(RematchState.Ready(plan))
}.conflate()

/** A null scope reads all local history, never the system inbox. No SMS data goes in saved state. */
@Composable
internal fun RematchDialog(
    ids: Set<Long>? = null,
    onApplied: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var state by remember(ids) { mutableStateOf<RematchState>(RematchState.Scanning()) }
    var details by remember { mutableStateOf(false) }
    var excluded by remember { mutableStateOf(emptySet<Long>()) }
    var reviewingMisses by remember { mutableStateOf(false) }

    val scan = state as? RematchState.Scanning
    if (scan != null) {
        // Progress must never restart the scan. Dismissing or leaving this phase cancels it.
        LaunchedEffect(ids) {
            try {
                scanHistory(context, ids).collect { step ->
                    if (state !is RematchState.Scanning) return@collect
                    if (step is RematchState.Ready && excluded.isNotEmpty()) {
                        excluded = excluded.intersect(step.plan.changes.map { it.id }.toSet())
                    }
                    state = step
                }
            } catch (_: Exception) {
                // An interrupted worker can throw CancellationException even if this screen is active.
                currentCoroutineContext().ensureActive()
                state = RematchState.Failed(R.string.rematch_failed)
            }
        }
        LaunchedEffect(scan) {
            delay(30_000)
            if (state === scan) state = RematchState.Failed(R.string.rematch_timeout)
        }
    }

    val preview = (state as? RematchState.Ready)?.plan
    if (reviewingMisses && preview != null) {
        UnmatchedDialog(
            preview = preview,
            onApplied = onApplied,
            onBack = { rescan ->
                reviewingMisses = false
                if (rescan) state = RematchState.Scanning()
            },
        )
        return
    }
    fun save(ready: RematchState.Ready) {
        if (state !== ready) return
        val omitted = excluded
        val count = ready.plan.changes.size - omitted.size
        if (count <= 0) return
        state = RematchState.Saving
        scope.launch {
            try {
                val written = withContext(Dispatchers.IO) {
                    val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                    HistoryRematch.apply(DBManager.get(context), prefs, ready.plan, omitted)
                }
                if (written == HistoryRematch.STALE_RULES) state = RematchState.Failed(R.string.rematch_stale)
                else {
                    state = RematchState.Completed(written, count - written)
                    onApplied()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = RematchState.Failed(R.string.rematch_failed)
            }
        }
    }

    // MIUIX mounts the dialog in a separate root overlay. Read the live state in each slot,
    // not a captured snapshot of 'scanning' or 'preview' from the page composition.
    StyleDialog(
        onDismissRequest = { if (state != RematchState.Saving) onDismiss() },
        title = { Text(stringResource(R.string.rematch_history)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (val current = state) {
                    is RematchState.Failed -> Text(stringResource(current.message), color = MaterialTheme.colorScheme.error)
                    is RematchState.Completed -> {
                        Text(stringResource(R.string.rematch_done, current.written))
                        if (current.skipped > 0) Text(stringResource(R.string.rematch_skipped, current.skipped))
                    }
                    is RematchState.Scanning, RematchState.Saving -> {
                        PageProgressBar(busy = true)
                        Text(when {
                            current !is RematchState.Scanning -> stringResource(R.string.rematch_saving)
                            current.total == 0 -> stringResource(R.string.rematch_scanning)
                            else -> stringResource(R.string.rematch_progress, current.done, current.total)
                        })
                    }
                    is RematchState.Ready -> {
                        val plan = current.plan
                        if (!plan.hasEnabledRules()) {
                            Text(stringResource(R.string.rule_none_enabled))
                        } else if (plan.scanned == 0) {
                            Text(stringResource(R.string.rematch_empty))
                        } else {
                            Text(stringResource(R.string.rematch_summary, plan.scanned, plan.changes.size,
                                plan.scanned - plan.changes.size - plan.unmatched, plan.unmatched))
                            Text(stringResource(if (plan.changes.isNotEmpty()) R.string.rematch_hint else R.string.rematch_unchanged),
                                style = MaterialTheme.typography.bodySmall, color = styleSecondaryColor())
                        }
                        if (plan.unmatched > 0) {
                            TextButton(onClick = { details = false; reviewingMisses = true }) {
                                Text(stringResource(R.string.rematch_view_misses, plan.unmatched))
                            }
                        }
                        if (plan.changes.isNotEmpty()) {
                            TextButton(onClick = { details = !details }) {
                                Text(stringResource(if (details) R.string.rematch_hide else R.string.rematch_show))
                            }
                            if (details) ChangeList(plan.changes, excluded) { id ->
                                excluded = if (id in excluded) excluded - id else excluded + id
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val current = state
            if (current is RematchState.Ready && current.plan.changes.isNotEmpty()) {
                val count = current.plan.changes.size - excluded.size
                StyleTextButton(enabled = count > 0, onClick = { save(current) }) {
                    Text(stringResource(R.string.rematch_apply, count))
                }
            } else {
                StyleTextButton(enabled = current != RematchState.Saving, onClick = onDismiss) {
                    Text(stringResource(if (current is RematchState.Scanning) R.string.cancel else R.string.close))
                }
            }
        },
        dismissButton = if (preview == null || preview.changes.isEmpty()) null else {
            { StyleTextButton(enabled = state != RematchState.Saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
        },
    )
}

@Composable
private fun ChangeList(changes: List<HistoryRematch.Change>, excluded: Set<Long>, onToggle: (Long) -> Unit) {
    val context = LocalContext.current
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 230.dp)) {
        items(changes, key = { it.id }) { change ->
            val checked = change.id !in excluded
            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { onToggle(change.id) }
                .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Checkbox(checked, onCheckedChange = null)
                Column(Modifier.weight(1f)) {
                    Text("${formatter.format(Date(change.date))} · ${change.rule.displayName(context)}",
                        style = MaterialTheme.typography.bodySmall, color = styleSecondaryColor(),
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${change.before.orEmpty().ifBlank { "—" }}  →  ${change.after}",
                        style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
