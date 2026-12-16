package com.linflame.xposedsmscode.ui.screen.recognition

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.system.PhoneProcess
import com.linflame.xposedsmscode.core.system.SystemAppModule
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.app.RestartActivity
import com.linflame.xposedsmscode.ui.component.miuix.GlassMenuButton
import com.linflame.xposedsmscode.ui.component.settings.PageAction
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close2
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PowerMenu() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var rebooting by remember { mutableStateOf(false) }
    val restart = stringResource(R.string.restart_module)
    val restartPhoneProcess = stringResource(R.string.restart_phone_process)
    val reboot = stringResource(R.string.restart_phone)

    fun restartPhoneProcess() {
        if (rebooting) return
        rebooting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { PhoneProcess.restart() }
            rebooting = false
            Toast.makeText(
                context,
                if (result.isSuccess) R.string.restart_phone_process_done
                else R.string.restart_phone_process_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    if (LocalUiMode.current == UiMode.Miuix) {
        GlassMenuButton(
            icon = MiuixIcons.Symbol.Close2.toImageVector(),
            contentDescription = stringResource(R.string.power_menu),
            tint = MiuixTheme.colorScheme.onBackground,
        ) { dismiss ->
            GlassPopupItem(text = restart, enabled = !rebooting, onClick = {
                dismiss()
                RestartActivity.restart(context)
            })
            GlassPopupItem(text = restartPhoneProcess, enabled = !rebooting, onClick = {
                dismiss()
                restartPhoneProcess()
            })
            GlassPopupItem(text = reboot, enabled = !rebooting, onClick = {
                dismiss()
                confirm = true
            })
        }
    } else {
        var open by remember { mutableStateOf(false) }
        Box {
            PageAction(Icons.Rounded.PowerSettingsNew, R.string.power_menu) { open = true }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(restart) }, enabled = !rebooting, onClick = {
                    open = false
                    RestartActivity.restart(context)
                })
                DropdownMenuItem(text = { Text(restartPhoneProcess) }, enabled = !rebooting, onClick = {
                    open = false
                    restartPhoneProcess()
                })
                DropdownMenuItem(text = { Text(reboot) }, enabled = !rebooting, onClick = {
                    open = false
                    confirm = true
                })
            }
        }
    }
    if (confirm) {
        StyleDialog(
            onDismissRequest = { confirm = false },
            title = { Text(reboot) },
            text = { Text(stringResource(R.string.restart_phone_confirmation)) },
            dismissButton = {
                StyleTextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) }
            },
            confirmButton = {
                StyleTextButton(onClick = {
                    if (!confirm || rebooting) return@StyleTextButton
                    confirm = false
                    rebooting = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { SystemAppModule.reboot() }
                        rebooting = false
                        if (result.isFailure) Toast.makeText(context, R.string.restart_phone_failed, Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.system_app_reboot_now)) }
            },
        )
    }
}
