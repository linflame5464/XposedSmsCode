package com.linflame.xposedsmscode.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.linflame.xposedsmscode.ui.component.material.SegmentedColumn
import com.linflame.xposedsmscode.ui.component.material.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** KernelSU 风格的模块状态卡片。 */
@Composable
fun ModuleStatusCard(
    title: String,
    summary: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        Card(modifier = modifier.fillMaxWidth().padding(top = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixIcon(
                    imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = null,
                    tint = if (active) colorScheme.primary else colorScheme.error,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    MiuixText(title, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    MiuixText(summary, fontSize = 13.sp, color = colorScheme.onSurfaceVariantActions)
                }
            }
        }
    } else {
        val entry: @Composable () -> Unit = {
            SegmentedListItem(
                headlineContent = { Text(title) },
                supportingContent = { Text(summary) },
                leadingContent = {
                    Icon(
                        imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp),
                    )
                },
            )
        }
        SegmentedColumn(
            modifier = modifier.fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 13.dp),
            content = listOf(entry),
        )
    }
}
