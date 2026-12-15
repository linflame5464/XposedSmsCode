package com.linflame.xposedsmscode.ui.component.settings

import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.material.SegmentedListItem
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 带长按操作的设置项，沿用普通链接的排版和分段形状。 */
@Composable
fun SettingsActionRow(
    icon: ImageVector?,
    title: String,
    summary: String?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    when (LocalUiMode.current) {
        UiMode.Material -> SegmentedListItem(
            onClick = onClick,
            onLongClick = onLongClick,
            headlineContent = { Text(title) },
            supportingContent = summary?.let { { Text(it) } },
            leadingContent = icon?.let { { Icon(it, null) } },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
        )
        UiMode.Miuix -> ArrowPreference(
            title = title,
            summary = summary,
            startAction = preferenceIcon(icon),
            modifier = if (onLongClick == null) Modifier else {
                Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            },
            // 一个手势只能由一个节点处理，否则内部点击会截走长按。
            onClick = if (onLongClick == null) onClick else null,
        )
    }
}
