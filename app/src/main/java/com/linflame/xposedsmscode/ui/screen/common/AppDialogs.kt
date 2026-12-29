package com.linflame.xposedsmscode.ui.screen.common

import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.sms.CodeExtractor
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.ui.rule.displayName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.linflame.xposedsmscode.data.http.ApiConst
import com.linflame.xposedsmscode.ui.compose.SelectionRow
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField

/** 最近一次检查更新的结果。 */
data class UpdateCheckResult(
    val latestVersion: String,
    val info: String,
    val hasUpdate: Boolean,
    val error: String? = null,
    val downloadUrl: String = "",
    val releasePageUrl: String = "",
)

@Composable
fun AppTextInputDialog(
    title: String,
    initial: String,
    keyboardNumber: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initial) }
    val valid = if (keyboardNumber) {
        value.toFloatOrNull()?.let { it.isFinite() && it >= 0 && it <= 60 } == true
    } else {
        value.isNotBlank() && runCatching { Regex(value) }.isSuccess
    }
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StyleTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = keyboardNumber,
                    minLines = if (keyboardNumber) 1 else 5,
                    maxLines = if (keyboardNumber) 1 else 10,
                    isError = !valid,
                    textStyle = if (keyboardNumber) MaterialTheme.typography.bodyLarge
                    else MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (keyboardNumber) 64.dp else 160.dp, max = 280.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = if (keyboardNumber) androidx.compose.ui.text.input.KeyboardType.Decimal
                        else androidx.compose.ui.text.input.KeyboardType.Text
                    )
                )
                if (!keyboardNumber) {
                    Text(stringResource(R.string.regex_hint), style = MaterialTheme.typography.bodySmall)
                }
                if (!valid) {
                    Text(
                        stringResource(if (keyboardNumber) R.string.delay_invalid else R.string.regex_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            StyleTextButton(enabled = valid, onClick = { onConfirm(value) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun AppChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (label, value) ->
                    SelectionRow(label, value == current) { onSelect(value) }
                }
            }
        },
        confirmButton = {
            StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
fun AppParserTestDialog(
    context: Context,
    onDismiss: () -> Unit,
) {
    // Only evaluate locally. Do not persist the pasted message or run delivery actions.
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.parser_title)) },
        text = {
            Column {
                StyleTextField(
                    value = content,
                    onValueChange = { content = it; result = null },
                    label = { Text(stringResource(R.string.sms_content)) },
                    minLines = 3, maxLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
                result?.let { Text(it) }
            }
        },
        confirmButton = {
            StyleTextButton(enabled = !running && content.isNotBlank(), onClick = {
                val input = content
                running = true
                scope.launch {
                    try {
                        val match = withContext(Dispatchers.IO) {
                            val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
                            CodeExtractor.find(DBManager.get(context).queryAllSmsCodeRules(), input, SmsCodeUtils.globalKeywords(prefs))
                        }
                        if (content == input) result = if (match == null) context.getString(R.string.no_code_found)
                        else context.getString(R.string.parse_result, match.code()) + "\n" +
                            context.getString(R.string.rule_matched, match.rule().displayName(context))
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (content == input) result = context.getString(R.string.operation_failed)
                    } finally {
                        running = false
                    }
                }
            }) { Text(stringResource(if (running) R.string.page_loading else R.string.parse)) }
        },
        dismissButton = {
            StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
fun AppUpdateDialog(context: Context, state: UpdateCheckResult, onDismiss: () -> Unit) {
    val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
    fun openBrowser() {
        onDismiss()
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(state.releasePageUrl.ifBlank { ApiConst.GITLAB_LATEST_RELEASE_URL }))
            )
        }
    }

    StyleDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    state.error != null -> stringResource(R.string.update_failed)
                    state.hasUpdate -> stringResource(R.string.update_found, state.latestVersion)
                    else -> stringResource(R.string.update_latest)
                }
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when {
                        state.error != null -> Text(state.error)
                        state.hasUpdate -> {
                            Text(
                                text = stringResource(
                                    R.string.update_version_change,
                                    BuildConfig.VERSION_NAME,
                                    state.latestVersion,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = styleSecondaryColor(),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.update_changelog),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = state.info.ifBlank {
                                    context.getString(R.string.update_changelog_empty)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        else -> Text(
                            context.getString(R.string.update_latest_body, BuildConfig.VERSION_NAME)
                        )
                    }
                }

                if (state.hasUpdate) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StyleTextButton(
                            onClick = {
                                prefs.edit()
                                    .putString(PrefConst.KEY_IGNORED_UPDATE_VERSION, state.latestVersion)
                                    .apply()
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.update_dont_remind)) }

                        StyleTextButton(
                            onClick = ::openBrowser,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.update_browser)) }
                    }
                }
            }
        },
        confirmButton = {
            if (state.hasUpdate) {
                StyleTextButton(onClick = {
                    if (UpdateDownloader.start(context, state.latestVersion, state.downloadUrl)) {
                        Toast.makeText(context, R.string.update_downloading, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    } else {
                        openBrowser()
                    }
                }) { Text(stringResource(R.string.update_direct)) }
            } else {
                StyleTextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
            }
        },
        dismissButton = null,
    )
}

/** Release 说明是 Markdown，弹窗里按纯文本展示。 */
fun plainReleaseNotes(body: String): String {
    val cleaned = body.replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("\\[([^]]+)]\\(([^)]+)\\)"), "$1")
        .replace("**", "")
        .replace("`", "")
    return cleaned.lines()
        .filterNot { line ->
            val trimmed = line.trim()
            trimmed.equals("changelog", ignoreCase = true) ||
                    trimmed.matches(Regex("^v?\\d+(\\.\\d+)*$"))
        }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

/** 自动输入延迟以秒为单位，支持小数；显示时去掉多余的 0。 */
fun formatDelaySeconds(value: String?): String {
    val seconds = value?.toFloatOrNull() ?: 0f
    if (!seconds.isFinite() || seconds < 0f) return "0"
    return if (seconds % 1f == 0f) seconds.toInt().toString()
    else String.format(java.util.Locale.ROOT, "%.3f", seconds).trimEnd('0').trimEnd('.')
}
