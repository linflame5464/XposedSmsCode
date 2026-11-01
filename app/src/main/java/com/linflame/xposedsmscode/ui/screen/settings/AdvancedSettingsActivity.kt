package com.linflame.xposedsmscode.ui.screen.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.SystemAppModule
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdvancedSettingsActivity : StyledActivity() {
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AdvancedSettingsActivity::class.java))
        }
    }

    @Composable
    override fun Content() {
        var status by remember { mutableStateOf<SystemAppModule.Status?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var rebootPrompt by remember { mutableStateOf<Boolean?>(null) }
        val scope = rememberCoroutineScope()
        val lifecycleOwner = LocalLifecycleOwner.current

        LaunchedEffect(Unit) {
            status = withContext(Dispatchers.IO) { SystemAppModule.queryStatus(applicationContext) }
        }

        // 从 root 管理器安装/卸载模块后返回时，重新读取真实模块状态。
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    scope.launch {
                        status = withContext(Dispatchers.IO) { SystemAppModule.queryStatus(applicationContext) }
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val installed = status?.installed == true
        val rootAvailable = status?.rootAvailable == true
        val summary = when {
            busy -> stringResource(
                if (installed) R.string.system_app_removing else R.string.system_app_installing
            )
            status == null -> stringResource(R.string.system_app_checking)
            !rootAvailable -> stringResource(R.string.system_app_no_root)
            installed -> stringResource(
                if (status?.active == true) R.string.system_app_active
                else R.string.system_app_installed
            )
            else -> stringResource(R.string.system_app_not_installed)
        }

        SettingsScaffold(
            title = stringResource(R.string.advanced_title),
            bottomInnerPadding = 32.dp,
            onBack = { finish() },
            groups = buildList {
                add(
                    SettingsGroup(
                        entries = listOf(
                            SettingsEntry.Switch(
                                title = stringResource(R.string.system_app_title),
                                summary = summary,
                                icon = Icons.Rounded.Tune,
                                checked = installed,
                                enabled = status != null && rootAvailable && !busy,
                                onCheckedChange = { enable ->
                                    if (!busy) {
                                        busy = true
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                if (enable) SystemAppModule.install(this@AdvancedSettingsActivity)
                                                else SystemAppModule.uninstall()
                                            }
                                            busy = false
                                            result.fold(
                                                onSuccess = {
                                                    status = withContext(Dispatchers.IO) {
                                                        SystemAppModule.queryStatus(applicationContext)
                                                    }
                                                    rebootPrompt = enable
                                                },
                                                onFailure = { throwable ->
                                                    error = getString(
                                                        if (enable) R.string.system_app_install_failed
                                                        else R.string.system_app_remove_failed,
                                                        throwable.localizedMessage ?: "unknown",
                                                    )
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        )
                    )
                )
                if (busy) {
                    add(
                        SettingsGroup(
                            entries = listOf(
                                SettingsEntry.Custom {
                                    LinearProgressIndicator(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            )
                        )
                    )
                }
            },
        )

        error?.let { message ->
            StyleDialog(
                onDismissRequest = { error = null },
                title = { Text(stringResource(R.string.notice)) },
                text = { Text(message) },
                confirmButton = {
                    StyleTextButton(onClick = { error = null }) {
                        Text(stringResource(R.string.confirm))
                    }
                },
            )
        }

        rebootPrompt?.let { enabled ->
            StyleDialog(
                onDismissRequest = { rebootPrompt = null },
                title = { Text(stringResource(R.string.system_app_reboot_title)) },
                text = {
                    Text(
                        stringResource(
                            if (enabled) R.string.system_app_reboot_install
                            else R.string.system_app_reboot_remove
                        )
                    )
                },
                confirmButton = {
                    StyleTextButton(
                        onClick = {
                            rebootPrompt = null
                            scope.launch(Dispatchers.IO) { SystemAppModule.reboot() }
                        }
                    ) {
                        Text(stringResource(R.string.system_app_reboot_now))
                    }
                },
                dismissButton = {
                    StyleTextButton(onClick = { rebootPrompt = null }) {
                        Text(stringResource(R.string.system_app_later))
                    }
                },
            )
        }
    }
}
