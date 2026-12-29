package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.sms.CodeExtractor
import com.linflame.xposedsmscode.core.sms.CodeExtractor.Reason
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.HistoryRematch
import com.linflame.xposedsmscode.ui.component.PageProgressBar
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun HistoryRematch.Miss.explanation(): String = when (checkNotNull(reason)) {
    Reason.MISSING_BODY -> stringResource(R.string.miss_no_body)
    Reason.NO_TRIGGER -> stringResource(R.string.miss_keyword)
    Reason.INVALID_PATTERN -> stringResource(R.string.miss_invalid)
    Reason.FORMAT -> stringResource(R.string.miss_format)
    Reason.OVERLAP -> stringResource(R.string.miss_overlap)
    Reason.NO_DIGITS -> stringResource(R.string.miss_no_digits)
    Reason.LINK_OR_HASH -> stringResource(R.string.miss_link)
    Reason.DATE_TIME -> stringResource(R.string.miss_date)
    Reason.AMOUNT -> stringResource(R.string.miss_amount)
    Reason.UNIT -> stringResource(R.string.miss_unit)
    Reason.OTHER_LABEL -> stringResource(R.string.miss_label)
    Reason.TOO_FAR -> stringResource(R.string.miss_distance, gap, CodeExtractor.MAX_GAP)
}

/** Separate review and confirmation from the normal code update. Never persist selections or text. */
@Composable
internal fun UnmatchedDialog(
    preview: HistoryRematch.Plan,
    onApplied: () -> Unit,
    onBack: (rescan: Boolean) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val eligible = remember(preview) { preview.misses.filterNot { it.favorite }.mapTo(linkedSetOf()) { it.id } }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var expanded by remember { mutableStateOf<Long?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Int?>(null) }
    var failure by remember { mutableIntStateOf(0) }
    val finished = result != null || failure != 0
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    fun back() {
        when {
            writing -> return
            finished -> onBack(true)
            confirming -> confirming = false
            else -> onBack(false)
        }
    }

    fun deleteSelected() {
        if (!confirming || writing || selected.isEmpty() || finished) return
        val ids = selected
        writing = true
        scope.launch {
            try {
                val removed = withContext(Dispatchers.IO) {
                    val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                    HistoryRematch.deleteUnmatched(DBManager.get(context), prefs, preview, ids)
                }
                if (removed == HistoryRematch.STALE_RULES) failure = R.string.rematch_stale
                else {
                    result = removed
                    onApplied()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failure = R.string.miss_delete_failed
            } finally {
                writing = false
            }
        }
    }

    StyleDialog(
        onDismissRequest = ::back,
        title = {
            Text(stringResource(if (confirming && !finished) R.string.miss_delete_title else R.string.miss_title))
        },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val deleted = result
                when {
                    writing -> PageProgressBar(busy = true)
                    failure != 0 -> Text(stringResource(failure), color = MaterialTheme.colorScheme.error)
                    deleted != null -> {
                        Text(stringResource(R.string.miss_deleted, deleted))
                        if (deleted < selected.size) Text(stringResource(R.string.miss_skipped, selected.size - deleted))
                    }
                    confirming -> Text(stringResource(R.string.miss_confirm, selected.size))
                    else -> {
                        Text(stringResource(R.string.miss_hint), style = MaterialTheme.typography.bodySmall,
                            color = styleSecondaryColor())
                        if (eligible.isNotEmpty()) {
                            val all = selected.size == eligible.size
                            TextButton(onClick = { selected = if (all) emptySet() else eligible }) {
                                Text(stringResource(if (all) R.string.record_action_deselect_all else R.string.miss_select_all))
                            }
                        }
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                            items(preview.misses, key = { it.id }) { miss ->
                                val checked = miss.id in selected
                                val open = expanded == miss.id
                                val label = miss.company?.trim().orEmpty().ifBlank { stringResource(R.string.miss_unknown) }
                                val timestamp = formatter.format(Date(miss.date))
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = !miss.favorite,
                                        modifier = Modifier.semantics { contentDescription = "$label · $timestamp" },
                                        onCheckedChange = { selected = if (it) selected + miss.id else selected - miss.id },
                                    )
                                    Column(Modifier.weight(1f).clickable { expanded = if (open) null else miss.id }
                                        .padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                        Text(timestamp, style = MaterialTheme.typography.bodySmall, color = styleSecondaryColor())
                                        Text(miss.explanation(), style = MaterialTheme.typography.bodyMedium)
                                        if (miss.favorite) Text(stringResource(R.string.miss_protected),
                                            style = MaterialTheme.typography.labelMedium, color = styleSecondaryColor())
                                        if (open) {
                                            Text(stringResource(R.string.miss_previous, miss.before.orEmpty().ifBlank { "—" }))
                                            if (!miss.body.isNullOrBlank()) Text(miss.body, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(stringResource(if (open) R.string.miss_hide else R.string.miss_show),
                                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (finished || eligible.isEmpty()) {
                StyleTextButton(onClick = ::back) { Text(stringResource(R.string.record_action_back)) }
            } else if (confirming) {
                // The original button position and initial keyboard focus now cancel, not delete.
                StyleTextButton(enabled = !writing, onClick = ::back) { Text(stringResource(R.string.cancel)) }
            } else {
                StyleTextButton(enabled = selected.isNotEmpty(), onClick = {
                    expanded = null
                    confirming = true
                }) {
                    Text(stringResource(R.string.delete_selected_count, selected.size))
                }
            }
        },
        dismissButton = if (finished || eligible.isEmpty()) null else {
            {
                if (confirming) {
                    StyleTextButton(enabled = !writing, onClick = ::deleteSelected) {
                        Text(stringResource(R.string.miss_delete_confirm), color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    StyleTextButton(onClick = ::back) { Text(stringResource(R.string.record_action_back)) }
                }
            }
        },
    )
}
