package com.linflame.xposedsmscode.ui.block

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.AppInfo
import com.linflame.xposedsmscode.ui.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

class AppBlockActivity : StyledActivity() {
    companion object {
        @JvmStatic fun startMe(context: Context) { context.startActivity(Intent(context, AppBlockActivity::class.java)) }
    }
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable override fun Content() {
        var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
        var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
        var search by rememberSaveable { mutableStateOf("") }
        var onlyBlocked by rememberSaveable { mutableStateOf(false) }
        var loading by remember { mutableStateOf(true) }
        var refreshing by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        val db = remember { DBManager.get(this) }
        suspend fun loadApps() {
            try {
                val result = withContext(Dispatchers.IO) {
                    val selected = db.queryAllBlockedApps().map { it.packageName }.toSet()
                    val installed = packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
                        .map { AppInfo(packageManager.getApplicationLabel(it).toString(), it.packageName) }
                    installed to selected
                }
                apps = result.first; blocked = result.second
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = getString(R.string.read_apps_failed, e.localizedMessage)
            }
        }
        LaunchedEffect(Unit) {
            loadApps()
            loading = false
        }
        // Re-sort whenever the saved selection changes, including while searching.
        val visibleApps = remember(apps, blocked, search, onlyBlocked) {
            apps.filter {
                (!onlyBlocked || it.packageName in blocked) &&
                    (it.label.contains(search, true) || it.packageName.contains(search, true))
            }.sortedWith(
                compareByDescending<AppInfo> { it.packageName in blocked }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                    .thenBy { it.packageName }
            )
        }
        DetailScaffold(stringResource(R.string.app_block_settings), { finish() }) { padding ->
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    if (!refreshing) {
                        refreshing = true
                        scope.launch {
                            try { loadApps() } finally { refreshing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { StyleTextField(search, { search = it }, label = { Text(stringResource(R.string.search_app)) }, modifier = Modifier.fillMaxWidth()) }
                item { Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.only_disabled, blocked.size), Modifier.weight(1f))
                    StyleSwitch(onlyBlocked) { onlyBlocked = it }
                } }
                if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                items(visibleApps, key = { it.packageName }) { app ->
                    StyleCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(app.label); Text(app.packageName, style = MaterialTheme.typography.bodySmall) }
                            if (!saving) StyleSwitch(app.packageName in blocked) { checked ->
                                saving = true
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            if (checked) db.insertOrReplace(AppInfo::class.java, AppInfo(app.packageName, app.label, true))
                                            else db.removeBlockedApps(listOf(app)).blockingFirst()
                                            com.linflame.xposedsmscode.feature.store.EntityStoreManager.storeEntitiesToFile(com.linflame.xposedsmscode.feature.store.EntityType.BLOCKED_APP, db.queryAllBlockedApps())
                                        }
                                        blocked = if (checked) blocked + app.packageName else blocked - app.packageName
                                        PrefSyncUtils.broadcastPreferences(this@AppBlockActivity)
                                    } catch (e: Exception) { if (e is CancellationException) throw e; message = getString(R.string.save_failed, e.localizedMessage) }
                                    finally { saving = false }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        message?.let { value -> StyleDialog(onDismissRequest = { message = null }, title = { Text(stringResource(R.string.notice)) },
            text = { Text(value) }, confirmButton = { StyleTextButton(onClick = { message = null }) { Text(stringResource(R.string.confirm)) } }) }
    }
}
