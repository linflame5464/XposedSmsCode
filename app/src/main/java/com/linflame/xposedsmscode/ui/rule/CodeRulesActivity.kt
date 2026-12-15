package com.linflame.xposedsmscode.ui.rule

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuButton
import com.linflame.xposedsmscode.ui.component.material.ListSearchField
import com.linflame.xposedsmscode.ui.component.miuix.GlassScreenSearch
import com.linflame.xposedsmscode.ui.component.miuix.GlassSearchButton
import com.linflame.xposedsmscode.ui.component.miuix.searchPage
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule
import com.linflame.xposedsmscode.feature.backup.RuleExporter
import com.linflame.xposedsmscode.feature.backup.RuleImporter
import com.linflame.xposedsmscode.ui.compose.StyleButton
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyleTextField
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class RuleExample(
    val title: Int,
    val summary: Int,
    val company: String,
    val keyword: String,
    val regex: String,
)

private val RULE_EXAMPLES = listOf(
    RuleExample(
        R.string.rule_example_digits_title,
        R.string.rule_example_digits_summary,
        "",
        "验证码",
        "(?<!\\d)\\d{4,6}(?!\\d)",
    ),
    RuleExample(
        R.string.rule_example_alnum_title,
        R.string.rule_example_alnum_summary,
        "",
        "验证码",
        "(?<![a-zA-Z0-9])[a-zA-Z0-9]{4,8}(?![a-zA-Z0-9])",
    ),
    RuleExample(
        R.string.rule_example_bilibili_title,
        R.string.rule_example_bilibili_summary,
        "哔哩哔哩",
        "验证码",
        "(?<!\\d)\\d{6}(?!\\d)",
    ),
)

class CodeRulesActivity : StyledActivity() {
    @Composable
    override fun Content() {
        RulesScreen(onBack = { finish() })
    }

    companion object {
        @JvmStatic
        fun startToMe(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.Rules)) return
            context.startActivity(Intent(context, CodeRulesActivity::class.java))
        }
    }

}

// Rule equality ignores database ids: publish each query as a distinct snapshot, even after
// restoring identical rules with new ids. Never persist drafts or the selection in this cache.
internal class RuleSnapshot(val rows: List<SmsCodeRule>)

internal class RuleListModel : ViewModel() {
    val snapshot = MutableStateFlow<RuleSnapshot?>(null)
}

@Composable
fun RulesScreen(onBack: () -> Unit, onEditingChange: (Boolean) -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Every access is inside an IO operation. Don't open SQLite while composing the route.
    val db by remember { lazy { DBManager.get(context.applicationContext) } }
    val scope = rememberCoroutineScope()
    val owner = LocalActivity.current as ComponentActivity
    val model = remember(owner) { ViewModelProvider(owner)[RuleListModel::class.java] }
    val snapshot by model.snapshot.collectAsStateWithLifecycle()
    val rules = snapshot?.rows.orEmpty()
    var loading by remember { mutableStateOf(snapshot == null) }
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val miuix = LocalUiMode.current == UiMode.Miuix
    var searching by rememberSaveable(miuix) { mutableStateOf(false) }
    LaunchedEffect(editing, searching) { onEditingChange(editing || searching) }
    DisposableEffect(Unit) { onDispose { onEditingChange(false) } }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var company by rememberSaveable { mutableStateOf("") }
    var keyword by rememberSaveable { mutableStateOf("") }
    var regex by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var deleteSelection by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SmsCodeRule?>(null) }
    var actionRule by remember { mutableStateOf<SmsCodeRule?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var importHandled by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable(miuix) { mutableStateOf("") }
    val activity = context

    fun runOperation(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    action()
                    db.queryAllSmsCodeRules().also {
                        com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(
                            com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULES, it
                        )
                    }
                }
                model.snapshot.value = RuleSnapshot(updated)
                PrefSyncUtils.broadcastPreferences(activity)
                message = activity.getString(R.string.operation_success)
                editing = false
                selected = emptySet()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = e.localizedMessage ?: activity.getString(R.string.operation_failed)
            } finally {
                busy = false
                loading = false
            }
        }
    }

    suspend fun reloadRules() {
        try {
            val before = model.snapshot.value
            val rows = withContext(Dispatchers.IO) { db.queryAllSmsCodeRules() }
            // A completed write must win over an older, slower read.
            if (model.snapshot.compareAndSet(before, RuleSnapshot(rows)) && selected.isNotEmpty()) {
                selected = selected.intersect(rows.mapNotNull { it.id }.toSet())
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            message = activity.getString(R.string.rules_read_failed, e.localizedMessage)
        }
    }

    LaunchedEffect(Unit) {
        reloadRules()
        loading = false
        if (!importHandled && context is CodeRulesActivity && context.intent.action == Intent.ACTION_VIEW) {
            pendingImport = context.intent.data
            importHandled = true
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingImport = it }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val ids = selected
        if (uri != null) runOperation {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: error(activity.getString(R.string.cannot_write_file))
            RuleExporter(stream).use {
                it.doExport(db.queryAllSmsCodeRules().filter { ids.isEmpty() || it.id in ids })
            }
        }
    }

    BackHandler(editing) { editing = false }

    val visibleRules = remember(snapshot, search) {
        if (search.isBlank()) rules else rules.filter {
            "${it.company} ${it.codeKeyword} ${it.codeRegex}".contains(search, true)
        }
    }
    // 有选中项即进入多选模式：此时点击规则切换选中状态，而不是打开编辑。
    val selectionMode = selected.isNotEmpty()

    fun editRule(rule: SmsCodeRule?) {
        searching = false
        editId = rule?.id
        company = rule?.company.orEmpty()
        keyword = rule?.codeKeyword.orEmpty()
        regex = rule?.codeRegex.orEmpty()
        error = null
        editing = true
    }

    val ruleRow: @Composable (SmsCodeRule) -> Unit = { rule ->
        RuleItem(
            rule = rule,
            selected = rule.id in selected,
            busy = busy,
            onClick = {
                if (selectionMode) {
                    rule.id?.let { id -> selected = if (id in selected) selected - id else selected + id }
                } else editRule(rule)
            },
            onLongClick = { actionRule = rule },
        )
    }

    val pageRules = if (miuix) rules else visibleRules
    val groups = if (editing) {
        listOf(
            SettingsGroup(
                entries = listOf(
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            company, { company = it },
                            label = { Text(stringResource(R.string.company_label)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } },
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            keyword, { keyword = it },
                            label = { Text(stringResource(R.string.keyword_label)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } },
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            regex, { regex = it },
                            label = { Text(stringResource(R.string.regex_label)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } },
                    SettingsEntry.Custom {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Text(
                                stringResource(R.string.rule_examples_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            RULE_EXAMPLES.forEachIndexed { index, example ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            company = example.company
                                            keyword = example.keyword
                                            regex = example.regex
                                            error = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            stringResource(example.title),
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Text(
                                            stringResource(example.summary),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = styleSecondaryColor(),
                                        )
                                    }
                                    Text(
                                        stringResource(R.string.rule_example_use),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (index < RULE_EXAMPLES.lastIndex) {
                                    HorizontalDivider(Modifier.padding(horizontal = 8.dp))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StyleTextButton(
                                    onClick = {
                                        scope.launch {
                                            val template = withContext(Dispatchers.IO) {
                                                com.linflame.xposedsmscode.feature.store.EntityStoreManager.loadEntityFromFile(
                                                    com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULE_TEMPLATE,
                                                    SmsCodeRule::class.java
                                                )
                                            }
                                            if (template == null) message = activity.getString(R.string.no_template)
                                            else {
                                                company = template.company.orEmpty()
                                                keyword = template.codeKeyword.orEmpty()
                                                regex = template.codeRegex.orEmpty()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text(stringResource(R.string.load_template)) }
                                StyleTextButton(
                                    onClick = {
                                        val template = SmsCodeRule(company, keyword, regex)
                                        scope.launch {
                                            val success = withContext(Dispatchers.IO) {
                                                com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntityToFile(
                                                    com.linflame.xposedsmscode.feature.store.EntityType.CODE_RULE_TEMPLATE,
                                                    template
                                                )
                                            }
                                            message = activity.getString(
                                                if (success) R.string.template_saved else R.string.template_save_failed
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text(stringResource(R.string.save_template)) }
                            }
                            Spacer(Modifier.height(4.dp))
                            StyleTextButton(
                                onClick = { regex = "(?<!\\d)\\d{4,6}(?!\\d)" },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.use_digit_regex))
                            }
                        }
                    },
                    SettingsEntry.Custom {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.padding(top = 4.dp))
                            StyleButton(enabled = !busy, onClick = {
                                error = when {
                                    keyword.isBlank() || regex.isBlank() -> activity.getString(R.string.keyword_regex_required)
                                    runCatching { Regex(keyword); Regex(regex) }.isFailure -> activity.getString(R.string.invalid_regex)
                                    else -> null
                                }
                                if (error == null) {
                                    val rule = SmsCodeRule(editId, company.trim(), keyword.trim(), regex.trim())
                                    runOperation {
                                        if (db.queryAllSmsCodeRules().any { it.id != rule.id && it == rule }) {
                                            error(activity.getString(R.string.rule_exists))
                                        }
                                        db.addSmsCodeRule(rule)
                                    }
                                }
                            }) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    },
                )
            )
        )
    } else {
        buildList {
            if (loading || busy) {
                add(SettingsGroup(entries = listOf(SettingsEntry.Custom {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                })))
            }
            if (pageRules.isEmpty() && !loading) {
                add(SettingsGroup(entries = listOf(SettingsEntry.Custom {
                    Text(
                        stringResource(R.string.no_rules),
                        modifier = Modifier.padding(16.dp),
                        color = styleSecondaryColor()
                    )
                })))
            }
            pageRules.forEach { rule ->
                add(SettingsGroup(entries = listOf(SettingsEntry.Custom { ruleRow(rule) })))
            }
        }
    }

    val actions = buildList<RuleAction> {
        add(RuleAction(activity.getString(R.string.new_rule), !busy) { editRule(null) })
        if (pageRules.isNotEmpty()) {
            val allSelected = pageRules.all { it.id in selected }
            add(RuleAction(activity.getString(if (allSelected) R.string.deselect_all_rules else R.string.select_all_rules)) {
                selected = if (allSelected) emptySet() else pageRules.mapNotNull { it.id }.toSet()
            })
            if (selected.isNotEmpty()) {
                add(RuleAction(activity.getString(R.string.delete_selected_count, selected.size), !busy) {
                    deleteSelection = true
                })
            }
        }
        add(RuleAction(activity.getString(R.string.backup_rules), !busy) { exporter.launch("rules.scebak") })
        add(RuleAction(activity.getString(R.string.restore_rules), !busy) { importer.launch(arrayOf("*/*")) })
    }

    val page: @Composable () -> Unit = {
        SettingsScaffold(
            title = if (editing) stringResource(R.string.edit_rule) else stringResource(R.string.rules_title),
            groups = groups,
            bottomInnerPadding = 32.dp,
            onBack = { if (editing) editing = false else onBack() },
            isRefreshing = refreshing,
            onRefresh = {
                if (!loading && !busy && !refreshing) {
                    refreshing = true
                    scope.launch {
                        try {
                            reloadRules()
                        } finally {
                            refreshing = false
                        }
                    }
                }
            },
            header = if (editing || miuix) null else {
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        ListSearchField(search, { search = it }, stringResource(R.string.search_rules))
                    }
                }
            },
            actions = {
                if (!editing) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (miuix) GlassSearchButton(stringResource(R.string.search_rules)) { searching = true }
                        RuleMenu(miuix, actions)
                    }
                }
            },
        )
    }
    if (miuix) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.searchPage(searching)) { page() }
            GlassScreenSearch(
                expanded = searching,
                query = search,
                onQueryChange = { search = it },
                onDismiss = { searching = false },
                label = stringResource(R.string.search_rules),
            ) { state, padding ->
                LazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
                    if (visibleRules.isEmpty() && !loading) {
                        item { Text(stringResource(R.string.no_rules), Modifier.padding(16.dp), color = styleSecondaryColor()) }
                    }
                    items(visibleRules) { rule ->
                        Card(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { ruleRow(rule) }
                    }
                }
            }
        }
    } else page()

    pendingImport?.let { uri ->
        StyleDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.import_rules_dialog_title)) },
            text = { Text(stringResource(R.string.import_rules_body)) },
            confirmButton = {
                StyleTextButton(onClick = {
                    pendingImport = null
                    runOperation {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error(activity.getString(R.string.cannot_read_file))
                        RuleImporter(stream).use { it.doImport(activity, true) }
                    }
                }) { Text(stringResource(R.string.merge_import)) }
            },
            dismissButton = {
                StyleTextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) }
            })
    }
    if (deleteSelection) {
        StyleDialog(
            onDismissRequest = { deleteSelection = false },
            title = { Text(stringResource(R.string.delete_selected_rules)) },
            text = { Text(activity.getString(R.string.delete_selected_confirm, selected.size)) },
            confirmButton = {
                StyleTextButton(onClick = {
                    deleteSelection = false
                    val ids = selected
                    runOperation {
                        db.queryAllSmsCodeRules().filter { it.id in ids }.forEach { db.removeSmsCodeRule(it) }
                    }
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                StyleTextButton(onClick = { deleteSelection = false }) { Text(stringResource(R.string.cancel)) }
            })
    }
    actionRule?.let { rule ->
        StyleDialog(
            onDismissRequest = { actionRule = null },
            title = {
                Text(
                    rule.company.orEmpty().ifBlank { stringResource(R.string.custom_rule) }
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StyleTextButton(
                        onClick = {
                            actionRule = null
                            editRule(rule)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.record_edit_title)) }
                    StyleTextButton(
                        onClick = {
                            actionRule = null
                            rule.id?.let { id ->
                                selected = if (id in selected) selected - id else selected + id
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (rule.id != null && rule.id in selected) {
                                    R.string.deselect
                                } else {
                                    R.string.select
                                }
                            )
                        )
                    }
                    StyleTextButton(
                        onClick = {
                            actionRule = null
                            deleting = rule
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.action_delete)) }
                }
            },
            confirmButton = {
                StyleTextButton(onClick = { actionRule = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    deleting?.let { rule ->
        StyleDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_rule)) },
            text = { Text(stringResource(R.string.delete_rule_confirm)) },
            confirmButton = {
                StyleTextButton(onClick = {
                    deleting = null
                    runOperation { db.removeSmsCodeRule(rule) }
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                StyleTextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
            })
    }
    message?.let { value ->
        StyleDialog(
            onDismissRequest = { message = null },
            title = { Text(stringResource(R.string.notice)) },
            text = { Text(value) },
            confirmButton = {
                StyleTextButton(onClick = { message = null }) { Text(stringResource(R.string.confirm)) }
            })
    }
}

@Composable
private fun RuleField(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RuleItem(
    rule: SmsCodeRule,
    selected: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = !busy,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                rule.company.orEmpty().ifBlank { stringResource(R.string.custom_rule) },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                rule.codeKeyword,
                style = MaterialTheme.typography.bodySmall,
                color = styleSecondaryColor(),
            )
            Text(
                rule.codeRegex,
                style = MaterialTheme.typography.bodySmall,
                color = styleSecondaryColor(),
            )
        }
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.select),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private class RuleAction(val title: String, val enabled: Boolean = true, val run: () -> Unit)

@Composable
private fun RuleMenu(miuix: Boolean, actions: List<RuleAction>) {
    val label = stringResource(R.string.more_actions)
    if (miuix) {
        GlassMenuButton(icon = MiuixIcons.Symbol.MoreCircle.toImageVector(), contentDescription = label) { dismiss ->
            actions.forEach { action ->
                GlassPopupItem(text = action.title, enabled = action.enabled, onClick = { dismiss(); action.run() })
            }
        }
    } else {
        var expanded by remember { mutableStateOf(false) }
        Box {
            StyleIconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.MoreVert, label) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                actions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.title) },
                        enabled = action.enabled,
                        onClick = { expanded = false; action.run() },
                    )
                }
            }
        }
    }
}
