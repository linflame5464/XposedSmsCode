package com.linflame.xposedsmscode.ui.rule

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule
import com.linflame.xposedsmscode.feature.backup.RuleExporter
import com.linflame.xposedsmscode.feature.backup.RuleImporter
import com.linflame.xposedsmscode.ui.compose.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CodeRulesActivity : StyledActivity() {
    @Composable override fun Content() { RulesScreen() }
    companion object {
        @JvmStatic fun startToMe(context: Context) { context.startActivity(Intent(context, CodeRulesActivity::class.java)) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable private fun RulesScreen() {
        val db = remember { DBManager.get(this) }
        val scope = rememberCoroutineScope()
        var rules by remember { mutableStateOf<List<SmsCodeRule>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var refreshing by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        var editing by rememberSaveable { mutableStateOf(false) }
        var editId by rememberSaveable { mutableStateOf<Long?>(null) }
        var company by rememberSaveable { mutableStateOf("") }
        var keyword by rememberSaveable { mutableStateOf("") }
        var regex by rememberSaveable { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var deleteSelection by remember { mutableStateOf(false) }
        var deleting by remember { mutableStateOf<SmsCodeRule?>(null) }
        var pendingImport by remember { mutableStateOf<Uri?>(null) }
        var importHandled by rememberSaveable { mutableStateOf(false) }
        var search by rememberSaveable { mutableStateOf("") }
        val activity = this@CodeRulesActivity
        fun runOperation(action: suspend () -> Unit) {
            scope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) { action() }
                    rules = withContext(Dispatchers.IO) {
                        db.queryAllSmsCodeRules().also { com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULES, it) }
                    }
                    PrefSyncUtils.broadcastPreferences(activity)
                    message = activity.getString(R.string.operation_success)
                    editing = false; selected = emptySet()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    message = e.localizedMessage ?: activity.getString(R.string.operation_failed)
                } finally { busy = false; loading = false }
            }
        }
        suspend fun reloadRules() {
            try { rules = withContext(Dispatchers.IO) { db.queryAllSmsCodeRules() } }
            catch (e: Exception) {
                if (e is CancellationException) throw e
                message = activity.getString(R.string.rules_read_failed, e.localizedMessage)
            }
        }
        LaunchedEffect(Unit) {
            reloadRules()
            loading = false
            if (!importHandled && intent.action == Intent.ACTION_VIEW) { pendingImport = intent.data; importHandled = true }
        }
        val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingImport = it }
        val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) runOperation {
                val stream = contentResolver.openOutputStream(uri) ?: error(activity.getString(R.string.cannot_write_file))
                RuleExporter(stream).use { it.doExport(db.queryAllSmsCodeRules().filter { selected.isEmpty() || it.id in selected }) }
            }
        }
        BackHandler(editing) { editing = false }
        DetailScaffold(
            if (editing) activity.getString(R.string.edit_rule) else activity.getString(R.string.rules_title),
            { if (editing) editing = false else finish() }, actions = {
                if (!editing) {
                    StyleTextButton(enabled = !busy, onClick = { importer.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.import_label)) }
                    StyleTextButton(enabled = !busy, onClick = { exporter.launch("rules.scebak") }) { Text(stringResource(R.string.export_label)) }
                }
            }) { padding ->
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    if (!editing && !busy && !refreshing) {
                        refreshing = true
                        scope.launch {
                            try { reloadRules() } finally { refreshing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editing) {
                    item { StyleTextField(company, { company = it }, label = { Text(stringResource(R.string.company_label)) }, modifier = Modifier.fillMaxWidth()) }
                    item { StyleTextField(keyword, { keyword = it }, label = { Text(stringResource(R.string.keyword_label)) }, modifier = Modifier.fillMaxWidth()) }
                    item { StyleTextField(regex, { regex = it }, label = { Text(stringResource(R.string.regex_label)) }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StyleTextButton(onClick = {
                                scope.launch {
                                    val template = withContext(Dispatchers.IO) {
                                        com.linflame.xposedsmscode.feature.store.EntityStoreManager.loadEntityFromFile(com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULE_TEMPLATE, SmsCodeRule::class.java)
                                    }
                                    if (template == null) message = activity.getString(R.string.no_template)
                                    else { company = template.company.orEmpty(); keyword = template.codeKeyword.orEmpty(); regex = template.codeRegex.orEmpty() }
                                }
                            }) { Text(stringResource(R.string.load_template)) }
                            StyleTextButton(onClick = {
                                scope.launch {
                                    val success = withContext(Dispatchers.IO) {
                                        com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntityToFile(com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULE_TEMPLATE, SmsCodeRule(company, keyword, regex))
                                    }
                                    message = activity.getString(if (success) R.string.template_saved else R.string.template_save_failed)
                                }
                            }) { Text(stringResource(R.string.save_template)) }
                        }
                        StyleTextButton(onClick = { regex = "(?<!\\d)\\d{4,6}(?!\\d)" }) { Text(stringResource(R.string.use_digit_regex)) }
                    }
                    item { error?.let { Text(it, color = MaterialTheme.colorScheme.error) } }
                    item { StyleButton(enabled = !busy, onClick = {
                        error = when {
                            keyword.isBlank() || regex.isBlank() -> activity.getString(R.string.keyword_regex_required)
                            runCatching { Regex(keyword); Regex(regex) }.isFailure -> activity.getString(R.string.invalid_regex)
                            else -> null
                        }
                        if (error == null) {
                            val rule = SmsCodeRule(editId, company.trim(), keyword.trim(), regex.trim())
                            runOperation {
                                if (db.queryAllSmsCodeRules().any { it.id != rule.id && it == rule }) error(activity.getString(R.string.rule_exists))
                                db.addSmsCodeRule(rule)
                            }
                        }
                    }) { Text(stringResource(R.string.save)) } }
                } else {
                    item { StyleTextField(search, { search = it }, label = { Text(stringResource(R.string.search_rules)) }, modifier = Modifier.fillMaxWidth()) }
                    item { StyleButton(enabled = !busy, onClick = { editId = null; company = ""; keyword = ""; regex = ""; error = null; editing = true }) { Text(stringResource(R.string.new_rule)) } }
                    if (rules.isNotEmpty()) item {
                        Row {
                            StyleTextButton(onClick = { selected = if (selected.size == rules.size) emptySet() else rules.mapNotNull { it.id }.toSet() }) { Text(stringResource(R.string.select_all_toggle)) }
                            StyleTextButton(enabled = selected.isNotEmpty() && !busy, onClick = { deleteSelection = true }) { Text(activity.getString(R.string.delete_selected_count, selected.size)) }
                        }
                        if (selected.isNotEmpty()) Text(stringResource(R.string.export_selected_hint))
                    }
                    if (loading || busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (!loading && rules.isEmpty()) item { Text(stringResource(R.string.no_rules)) }
                    items(rules.filter { "${it.company} ${it.codeKeyword} ${it.codeRegex}".contains(search, true) }, key = { it.id!! }) { rule ->
                        StyleCard(Modifier.fillMaxWidth().clickable {
                            editId = rule.id; company = rule.company.orEmpty(); keyword = rule.codeKeyword; regex = rule.codeRegex; error = null; editing = true
                        }) {
                            Column(Modifier.padding(16.dp)) {
                                Text(rule.company.orEmpty().ifBlank { activity.getString(R.string.custom_rule) }, style = MaterialTheme.typography.titleMedium)
                                Text(rule.codeKeyword); Text(rule.codeRegex, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                StyleTextButton(onClick = { selected = if (rule.id in selected) selected - rule.id else selected + rule.id }) { Text(stringResource(if (rule.id in selected) R.string.deselect else R.string.select)) }
                                StyleTextButton(enabled = !busy, onClick = { deleting = rule }) { Text(stringResource(R.string.action_delete)) }
                            }
                        }
                    }
                }
            }
            }
        }
        pendingImport?.let { uri ->
            StyleDialog(onDismissRequest = { pendingImport = null }, title = { Text(stringResource(R.string.import_rules_dialog_title)) },
                text = { Text(stringResource(R.string.import_rules_body)) },
                confirmButton = { StyleTextButton(onClick = {
                    pendingImport = null
                    runOperation {
                        val stream = contentResolver.openInputStream(uri) ?: error(activity.getString(R.string.cannot_read_file))
                        RuleImporter(stream).use { it.doImport(activity, true) }
                    }
                }) { Text(stringResource(R.string.merge_import)) } }, dismissButton = { StyleTextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } })
        }
        if (deleteSelection) StyleDialog(onDismissRequest = { deleteSelection = false }, title = { Text(stringResource(R.string.delete_selected_rules)) },
            text = { Text(activity.getString(R.string.delete_selected_confirm, selected.size)) },
            confirmButton = { StyleTextButton(onClick = {
                deleteSelection = false
                val ids = selected
                runOperation { db.queryAllSmsCodeRules().filter { it.id in ids }.forEach { db.removeSmsCodeRule(it) } }
            }) { Text(stringResource(R.string.action_delete)) } }, dismissButton = { StyleTextButton(onClick = { deleteSelection = false }) { Text(stringResource(R.string.cancel)) } })
        deleting?.let { rule ->
            StyleDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.delete_rule)) },
                text = { Text(stringResource(R.string.delete_rule_confirm)) },
                confirmButton = { StyleTextButton(onClick = { deleting = null; runOperation { db.removeSmsCodeRule(rule) } }) { Text(stringResource(R.string.action_delete)) } },
                dismissButton = { StyleTextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } })
        }
        message?.let { value -> StyleDialog(onDismissRequest = { message = null }, title = { Text(stringResource(R.string.notice)) },
            text = { Text(value) }, confirmButton = { StyleTextButton(onClick = { message = null }) { Text(stringResource(R.string.confirm)) } }) }
    }
}
