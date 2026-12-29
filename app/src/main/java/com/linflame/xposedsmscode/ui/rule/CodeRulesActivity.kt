package com.linflame.xposedsmscode.ui.rule

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuButton
import com.linflame.xposedsmscode.ui.component.material.ListSearchField
import com.linflame.xposedsmscode.ui.component.miuix.GlassScreenSearch
import com.linflame.xposedsmscode.ui.component.miuix.GlassSearchButton
import com.linflame.xposedsmscode.ui.component.miuix.searchPage
import com.linflame.xposedsmscode.ui.navigation.LocalPageEntry
import com.linflame.xposedsmscode.ui.record.compose.RematchDialog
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.constant.PrefConst
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils
import com.linflame.xposedsmscode.core.sms.RuleDefaults
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils
import com.linflame.xposedsmscode.ui.component.material.ExpressiveSwitch
import com.linflame.xposedsmscode.ui.screen.common.AppParserTestDialog
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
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
    // PageBody hides even cached rows until the incoming transition settles.
    val available by model.snapshot.collectAsStateWithLifecycle()
    val pageReady = LocalPageEntry.current.contentReady
    val snapshot = if (pageReady) available else null
    val rules = snapshot?.rows.orEmpty()
    var readFailed by remember { mutableStateOf(false) }
    val loading = !pageReady || (available == null && !readFailed)
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val miuix = LocalUiMode.current == UiMode.Miuix
    var searching by rememberSaveable(miuix) { mutableStateOf(false) }
    LaunchedEffect(editing, searching) { onEditingChange(editing || searching) }
    DisposableEffect(Unit) { onDispose { onEditingChange(false) } }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    var kind by rememberSaveable { mutableStateOf(RuleDefaults.CUSTOM) }
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var priorityText by rememberSaveable { mutableStateOf("") }
    val priority = priorityText.toIntOrNull()?.takeIf { it in 0..RuleDefaults.MAX_PRIORITY && priorityText.all(Char::isDigit) }
    var followGlobal by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showParser by rememberSaveable { mutableStateOf(false) }
    var showRematch by remember { mutableStateOf(false) }
    var offerRematch by remember { mutableStateOf(false) }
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
    val builtIn = RuleDefaults.isBuiltIn(kind)
    val usesBrand = RuleDefaults.usesBrand(kind)
    val defaults = remember { RuleDefaults.create() }
    val preset = defaults.firstOrNull { it.kind == kind }
    val globalKeywords = remember(editing) {
        SmsCodeUtils.globalKeywords(context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE))
    }

    fun runOperation(quiet: Boolean = false, modifiesRules: Boolean = true, action: suspend () -> Unit) {
        if (busy) return
        offerRematch = false
        busy = true
        scope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    action()
                    db.queryAllSmsCodeRules()
                }
                model.snapshot.value = RuleSnapshot(updated)
                readFailed = false
                PrefSyncUtils.broadcastPreferences(activity)
                if (!quiet) {
                    offerRematch = modifiesRules && updated.any { it.isEnabled }
                    message = activity.getString(R.string.operation_success)
                }
                if (editing) search = ""
                editing = false
                selected = emptySet()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = e.localizedMessage ?: activity.getString(R.string.operation_failed)
            } finally {
                busy = false
            }
        }
    }

    suspend fun reloadRules() {
        try {
            val before = model.snapshot.value
            val rows = withContext(Dispatchers.IO) { db.queryAllSmsCodeRules() }
            // A completed write must win over an older, slower read.
            readFailed = false
            if (model.snapshot.compareAndSet(before, RuleSnapshot(rows)) && selected.isNotEmpty()) {
                selected = selected.intersect(rows.mapNotNull { it.id }.toSet())
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            readFailed = true
            message = activity.getString(R.string.rules_read_failed, e.localizedMessage)
        }
    }

    LaunchedEffect(Unit) {
        reloadRules()
        if (!importHandled && context is CodeRulesActivity && context.intent.action == Intent.ACTION_VIEW) {
            pendingImport = context.intent.data
            importHandled = true
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingImport = it }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val ids = selected
        if (uri != null) runOperation(modifiesRules = false) {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: error(activity.getString(R.string.cannot_write_file))
            RuleExporter(stream).use {
                it.doExport(db.queryAllSmsCodeRules().filter { ids.isEmpty() || it.id in ids })
            }
        }
    }

    BackHandler(editing) { if (!busy) editing = false }
    BackHandler(!editing && !searching && selected.isNotEmpty()) { selected = emptySet() }

    val visibleRules = remember(snapshot, search, context, globalKeywords) {
        if (search.isBlank()) rules else rules.filter {
            val trigger = if (RuleDefaults.usesGlobalKeywords(it.kind) && it.codeKeyword.isEmpty()) globalKeywords else it.codeKeyword
            listOf(it.displayName(context), it.explanation(context), it.matchSummary(context), it.company.orEmpty(), trigger, it.codeRegex)
                .any { field -> field.contains(search.trim(), ignoreCase = true) }
        }
    }
    // 有选中项即进入多选模式：此时点击规则切换选中状态，而不是打开编辑。
    val selectionMode = selected.isNotEmpty()

    fun editRule(rule: SmsCodeRule?) {
        searching = false
        editId = rule?.id
        kind = rule?.kind ?: RuleDefaults.CUSTOM
        name = rule?.displayName(context).orEmpty()
        description = if (RuleDefaults.isBuiltIn(kind)) rule?.explanation(context).orEmpty() else rule?.description.orEmpty()
        enabled = rule?.isEnabled ?: true
        priorityText = (rule?.priority ?: RuleDefaults.defaultPriority(kind)).toString()
        followGlobal = RuleDefaults.usesGlobalKeywords(kind) && rule?.codeKeyword.isNullOrEmpty()
        company = rule?.company.orEmpty()
        keyword = if (followGlobal) globalKeywords else rule?.codeKeyword.orEmpty()
        regex = rule?.codeRegex.orEmpty()
        error = null
        editing = true
    }

    fun draft(rulePriority: Int) = SmsCodeRule(editId, company.trim(), if (followGlobal) "" else keyword.trim(), regex.trim()).also {
        it.kind = kind
        it.priority = rulePriority
        it.name = name.trim().takeUnless { text -> text == preset?.displayName(context) }.orEmpty()
        it.description = description.trim().takeUnless { text -> text == preset?.explanation(context) }.orEmpty()
        it.isEnabled = enabled
    }

    val ruleRow: @Composable (SmsCodeRule) -> Unit = { rule ->
        RuleItem(
            rule = rule,
            selected = rule.id in selected,
            selectionMode = selectionMode,
            onEnabledChange = { checked ->
                val copy = SmsCodeRule().apply { copyFrom(rule); isEnabled = checked }
                if (checked && !RuleDefaults.isValid(copy)) {
                    message = activity.getString(R.string.rule_fix_before_enable)
                } else runOperation(quiet = true) { db.addSmsCodeRule(copy) }
            },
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
                title = preset?.displayName(context) ?: stringResource(R.string.custom_rule),
                entries = listOf(
                    SettingsEntry.Switch(
                        title = stringResource(R.string.rule_enable),
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                    ),
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(name, { name = it }, singleLine = true,
                            label = { Text(stringResource(R.string.rule_name)) }, modifier = Modifier.fillMaxWidth())
                    } },
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(description, { description = it }, maxLines = 4,
                            label = { Text(stringResource(R.string.rule_description)) }, modifier = Modifier.fillMaxWidth())
                    } },
                    SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            priorityText, { priorityText = it }, singleLine = true,
                            label = { Text(stringResource(R.string.rule_priority_label)) },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = priority == null,
                        )
                        Text(
                            stringResource(if (priority == null) R.string.rule_priority_invalid else R.string.rule_priority),
                            modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall,
                            color = if (priority == null) MaterialTheme.colorScheme.error else styleSecondaryColor(),
                        )
                    } },
                )
            ),
            SettingsGroup(
                title = stringResource(R.string.rule_conditions),
                entries = buildList {
                    add(SettingsEntry.Custom { RuleField {
                        Text(
                            stringResource(if (builtIn) R.string.rule_rank_hint else R.string.rule_custom_hint),
                            style = MaterialTheme.typography.bodySmall, color = styleSecondaryColor(),
                        )
                    } })
                    if (!builtIn || usesBrand) add(SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            company, { company = it },
                            label = { Text(stringResource(if (usesBrand) R.string.rule_brand_label else R.string.company_label)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } })
                    if (RuleDefaults.usesGlobalKeywords(kind)) add(SettingsEntry.Switch(
                        title = stringResource(R.string.rule_link_keywords),
                        summary = stringResource(R.string.rule_link_keywords_summary),
                        checked = followGlobal,
                        onCheckedChange = { followGlobal = it },
                    ))
                    add(SettingsEntry.Custom { RuleField {
                        if (followGlobal) {
                            Text(globalKeywords, style = MaterialTheme.typography.bodySmall, color = styleSecondaryColor())
                        } else {
                            StyleTextField(
                                keyword, { keyword = it },
                                label = { Text(stringResource(if (builtIn) R.string.keyword_label else R.string.rule_literal_keyword)) },
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } })
                    add(SettingsEntry.Custom { RuleField {
                        StyleTextField(
                            regex, { regex = it },
                            label = { Text(stringResource(R.string.regex_label)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } })
                    if (!builtIn) add(SettingsEntry.Custom {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            Text(
                                stringResource(R.string.rule_examples_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            RULE_EXAMPLES.forEachIndexed { index, example ->
                                val exampleTitle = stringResource(example.title)
                                val exampleSummary = stringResource(example.summary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            name = exampleTitle
                                            description = exampleSummary
                                            company = example.company
                                            keyword = example.keyword
                                            regex = example.regex
                                            error = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            exampleTitle,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Text(
                                            exampleSummary,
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
                                    HorizontalDivider(Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                                                name = template.name.orEmpty()
                                                description = template.description.orEmpty()
                                                priorityText = template.priority.toString()
                                                company = template.company.orEmpty()
                                                keyword = template.codeKeyword.orEmpty()
                                                regex = template.codeRegex.orEmpty()
                                                error = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text(stringResource(R.string.load_template)) }
                                StyleTextButton(
                                    enabled = priority != null,
                                    onClick = {
                                        val template = draft(priority ?: return@StyleTextButton).apply { id = null }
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
                            Spacer(Modifier.height(12.dp))
                            StyleTextButton(
                                onClick = { regex = "(?<!\\d)\\d{4,6}(?!\\d)" },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.use_digit_regex))
                            }
                        }
                    })
                    add(SettingsEntry.Custom {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error)
                            }
                            SaveRuleButton(enabled = !busy && priority != null) {
                                val rule = draft(priority ?: return@SaveRuleButton)
                                error = when {
                                    name.isBlank() -> activity.getString(R.string.rule_name_required)
                                    usesBrand && company.isBlank() -> activity.getString(R.string.rule_brand_required)
                                    (!followGlobal && keyword.isBlank()) || regex.isBlank() -> activity.getString(R.string.keyword_regex_required)
                                    !RuleDefaults.isValid(rule) -> activity.getString(R.string.rule_invalid_pattern)
                                    else -> null
                                }
                                if (error == null) {
                                    runOperation {
                                        if (db.queryAllSmsCodeRules().any { it.id != rule.id && it == rule }) {
                                            error(activity.getString(R.string.rule_exists))
                                        }
                                        db.addSmsCodeRule(rule)
                                    }
                                }
                            }
                            if (preset != null) StyleTextButton(
                                enabled = !busy,
                                onClick = { editRule(SmsCodeRule().apply { copyFrom(preset); id = editId }) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.rule_reset_one)) }
                            if (editId != null) StyleTextButton(
                                enabled = !busy,
                                onClick = { deleting = rules.firstOrNull { it.id == editId } },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.delete_rule), color = MaterialTheme.colorScheme.error) }
                        }
                    })
                }
            )
        )
    } else {
        buildList {
            if (!loading && !readFailed) add(SettingsGroup(entries = listOf(SettingsEntry.Custom {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.rule_active_count, rules.count { it.isEnabled }, rules.size),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val noneEnabled = rules.none { it.isEnabled }
                    Text(
                        stringResource(if (noneEnabled) R.string.rule_none_enabled else R.string.rule_priority),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (noneEnabled) MaterialTheme.colorScheme.error else styleSecondaryColor(),
                    )
                }
            })))
            if (pageRules.isEmpty() && !loading) {
                add(SettingsGroup(entries = listOf(SettingsEntry.Custom {
                    Text(
                        stringResource(if (rules.isEmpty()) R.string.no_rules else R.string.rule_no_match),
                        modifier = Modifier.padding(16.dp),
                        color = styleSecondaryColor()
                    )
                })))
            }
            pageRules.forEachIndexed { index, rule ->
                val isBuiltIn = RuleDefaults.isBuiltIn(rule.kind)
                val firstInSection = index == 0 || isBuiltIn != RuleDefaults.isBuiltIn(pageRules[index - 1].kind)
                add(SettingsGroup(
                    title = if (!firstInSection) null else stringResource(if (isBuiltIn) R.string.rule_builtin else R.string.custom_rule),
                    entries = listOf(SettingsEntry.Custom { ruleRow(rule) })
                ))
            }
            defaults.filter { original -> rules.none { it.kind == original.kind } }
                .takeIf { !readFailed && !loading && (miuix || search.isBlank()) && it.isNotEmpty() }
                ?.let { missing ->
                    add(SettingsGroup(title = stringResource(R.string.rule_add_back), entries = missing.map { original ->
                        SettingsEntry.Link(title = original.displayName(context),
                            summary = "${original.matchSummary(context)}\n${original.explanation(context)}",
                            enabled = !busy, onClick = { editRule(original) })
                    }))
                }
        }
    }

    val actions = buildList<RuleAction> {
        add(RuleAction(activity.getString(R.string.new_rule), !busy) { editRule(null) })
        add(RuleAction(activity.getString(R.string.parser_title), !busy) { showParser = true })
        add(RuleAction(activity.getString(R.string.rematch_history), !busy && !loading) { showRematch = true })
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
        add(RuleAction(activity.getString(R.string.rule_reset), !busy && !loading) { showReset = true })
    }

    val listState = rememberLazyListState()
    val editState = if (editing) rememberLazyListState() else null
    val page: @Composable () -> Unit = {
        SettingsScaffold(
            title = stringResource(when {
                !editing -> R.string.rules_title_home
                editId == null -> R.string.new_rule
                else -> R.string.edit_rule
            }),
            groups = groups,
            listState = editState ?: listState,
            bottomInnerPadding = 32.dp,
            onBack = {
                when {
                    editing -> if (!busy) editing = false
                    selectionMode -> selected = emptySet()
                    else -> onBack()
                }
            },
            isLoading = loading && !editing,
            isBusy = busy,
            isRefreshing = refreshing,
            onRefresh = if (editing) null else {
                {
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                isLoading = loading,
            ) { state, padding ->
                LazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
                    if (visibleRules.isEmpty() && !loading) {
                        item { Text(stringResource(R.string.rule_no_match), Modifier.padding(16.dp), color = styleSecondaryColor()) }
                    }
                    items(visibleRules) { rule ->
                        Card(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { ruleRow(rule) }
                    }
                }
            }
        }
    } else page()

    if (showParser) AppParserTestDialog(context) { showParser = false }
    if (showRematch) RematchDialog { showRematch = false }
    if (showReset) {
        StyleDialog(
            onDismissRequest = { showReset = false },
            title = { Text(stringResource(R.string.rule_reset)) },
            text = { Text(stringResource(R.string.rule_reset_confirm)) },
            confirmButton = {
                StyleTextButton(onClick = {
                    showReset = false
                    runOperation { db.restoreDefaultRules() }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                StyleTextButton(onClick = { showReset = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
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
                        RuleImporter(stream).use { it.doImport(activity) }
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
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activity.getString(R.string.delete_selected_confirm, selected.size))
                    if (rules.any { it.id in selected && RuleDefaults.isBuiltIn(it.kind) }) {
                        Text(stringResource(R.string.rule_delete_warning))
                    }
                }
            },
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
            title = { Text(rule.displayName(context)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rule.displayName(context))
                    Text(stringResource(if (RuleDefaults.isBuiltIn(rule.kind)) R.string.rule_delete_warning else R.string.delete_rule_confirm))
                }
            },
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
        fun closeMessage() {
            offerRematch = false
            message = null
        }
        StyleDialog(
            onDismissRequest = { closeMessage() },
            title = { Text(stringResource(R.string.notice)) },
            text = { Text(if (offerRematch) stringResource(R.string.rematch_offer) else value) },
            confirmButton = {
                StyleTextButton(onClick = {
                    if (offerRematch) showRematch = true
                    closeMessage()
                }) { Text(stringResource(if (offerRematch) R.string.rematch_preview else R.string.confirm)) }
            },
            dismissButton = if (!offerRematch) null else {
                { StyleTextButton(onClick = { closeMessage() }) { Text(stringResource(R.string.rematch_later)) } }
            },
        )
    }
}

@Composable
private fun SaveRuleButton(enabled: Boolean, onClick: () -> Unit) {
    // StyleButton has no modifier. Pass the full width through to both themed buttons.
    Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
        StyleButton(onClick = onClick, enabled = enabled) { Text(stringResource(R.string.save)) }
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
    selectionMode: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    busy: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val name = rule.displayName(context)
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
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                rule.explanation(context),
                style = MaterialTheme.typography.bodySmall,
                color = styleSecondaryColor(),
                maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
            Text(
                rule.matchSummary(context),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!selectionMode) {
            val switchModifier = Modifier.semantics { contentDescription = name }
            if (LocalUiMode.current == UiMode.Miuix) {
                MiuixSwitch(checked = rule.isEnabled, onCheckedChange = onEnabledChange, enabled = !busy, modifier = switchModifier)
            } else {
                ExpressiveSwitch(checked = rule.isEnabled, onCheckedChange = onEnabledChange, enabled = !busy, modifier = switchModifier)
            }
        } else if (selected) {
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
