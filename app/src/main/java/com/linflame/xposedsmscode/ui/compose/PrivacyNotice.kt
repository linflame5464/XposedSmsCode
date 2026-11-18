package com.linflame.xposedsmscode.ui.compose

import com.linflame.xposedsmscode.ui.compose.styleSecondaryColor

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R

/** Installation-local display state. Excluded from settings export and Android backup. */
object PrivacyNoticeState {
    const val PREFS_NAME = "privacy_notice"
    const val DISPLAYED = "displayed"
    const val PERMISSION_REQUESTED = "permission_requested"

    fun shouldShow(context: Context): Boolean =
        !context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(DISPLAYED, false)

    fun shouldRequestPermissions(context: Context): Boolean =
        !context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PERMISSION_REQUESTED, false)

    fun markPermissionsRequested(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(PERMISSION_REQUESTED, true).apply()
    }

    fun markDisplayed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(DISPLAYED, true).apply()
    }
}

@Composable
fun PrivacyNoticeDialog(context: Context, firstUse: Boolean = false, onDismiss: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(!firstUse) }

    StyleDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(R.string.privacy_dialog_title)) },
        text = {
            Column {
                if (firstUse) {
                    Text(
                        context.getString(R.string.privacy_read_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("privacy_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            context.getString(
                                if (expanded) R.string.privacy_collapse
                                else R.string.privacy_expand
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (!expanded) {
                            Text(
                                context.getString(R.string.privacy_expand_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = styleSecondaryColor(),
                            )
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess
                        else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(
                        Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 12.dp)
                            .testTag("privacy_content")
                    ) {
                        Text(context.getString(R.string.privacy_dialog_content))
                    }
                }
            }
        },
        confirmButton = {
            StyleTextButton(onClick = onDismiss) {
                Text(
                    context.getString(
                        if (firstUse) R.string.privacy_dialog_confirm
                        else R.string.privacy_dialog_close
                    ),
                    modifier = Modifier.testTag("privacy_dismiss")
                )
            }
        }
    )
}

