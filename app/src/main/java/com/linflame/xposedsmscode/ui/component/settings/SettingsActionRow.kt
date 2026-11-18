package com.linflame.xposedsmscode.ui.component.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置项里的「点击动作行」，用于需要自定义行内布局（或需要长按）的条目。
 *
 * <p>颜色完全跟随当前主题，和标准的 [SettingsEntry.Link] 保持一致：
 * Miuix 下用 onBackground / onSurfaceVariantSummary，Material 3 下用
 * onSurface / onSurfaceVariant。这样自定义行不会比标准行的说明"更灰"。</p>
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    summary: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val isMiuix = LocalUiMode.current == UiMode.Miuix
    val titleColor = if (isMiuix) {
        MiuixTheme.colorScheme.onBackground
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val summaryColor = if (isMiuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick ?: onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = titleColor,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = summaryColor,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = summaryColor,
        )
    }
}
