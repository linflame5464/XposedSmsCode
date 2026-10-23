package com.linflame.xposedsmscode.ui.compose

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R

/** Installation-local display state. Excluded from settings export and Android backup. */
object PrivacyNoticeState {
    const val PREFS_NAME = "privacy_notice"
    const val DISPLAYED = "displayed"

    fun shouldShow(context: Context): Boolean =
        !context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(DISPLAYED, false)

    fun markDisplayed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(DISPLAYED, true).apply()
    }
}

@Composable
fun PrivacyNoticeDialog(context: Context, firstUse: Boolean = false, onDismiss: () -> Unit) {
    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.privacy_dialog_title)) },
        text = {
            Column(Modifier.testTag("privacy_content").heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())) {
                Text(context.getString(R.string.privacy_dialog_content))
            }
        },
        confirmButton = {
            StyleTextButton(onClick = onDismiss) {
                Text(context.getString(if (firstUse) R.string.privacy_dialog_confirm else R.string.privacy_dialog_close), modifier = Modifier.testTag("privacy_dismiss"))
            }
        }
    )
}