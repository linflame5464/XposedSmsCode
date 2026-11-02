package com.linflame.xposedsmscode.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.utils.ModuleActivationState
import com.linflame.xposedsmscode.common.utils.ModuleRestartReason
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class StatusContent(
    val title: String,
    val line: String,
    val mode: String?,
    val icon: ImageVector,
)

/**
 * 模块状态卡片。
 *
 * 文案与结构对齐 KernelSU：标题（工作中/需要重启/未激活）、版本行、模式标签（API 102），
 * Material 与 Miuix 两种风格分别使用 KernelSU 对应的布局。
 */
@Composable
fun ModuleStatusCard(
    state: ModuleActivationState,
    apiVersion: Int,
    runningVersion: Int,
    restartReason: ModuleRestartReason?,
    modifier: Modifier = Modifier,
) {
    val currentVersion = BuildConfig.MODULE_VERSION
    val title = stringResource(
        when (state) {
            ModuleActivationState.ACTIVE -> R.string.module_active
            ModuleActivationState.RESTART_REQUIRED -> R.string.module_restart_required
            ModuleActivationState.INACTIVE -> R.string.module_inactive
        }
    )
    val line = when (state) {
        ModuleActivationState.ACTIVE ->
            stringResource(R.string.module_version_format, currentVersion)
        ModuleActivationState.RESTART_REQUIRED -> when (restartReason) {
            ModuleRestartReason.MODULE_UPDATED ->
                stringResource(R.string.module_version_mismatch, runningVersion, currentVersion)
            ModuleRestartReason.HOOK_CHANGED ->
                stringResource(R.string.module_hook_changed)
            else ->
                stringResource(R.string.module_first_install_hint)
        }
        ModuleActivationState.INACTIVE ->
            stringResource(R.string.module_inactive_hint)
    }
    val mode = when (state) {
        ModuleActivationState.ACTIVE -> stringResource(R.string.module_mode_api, apiVersion)
        ModuleActivationState.RESTART_REQUIRED -> stringResource(R.string.module_mode_restart)
        ModuleActivationState.INACTIVE -> null
    }
    val icon: ImageVector = when (state) {
        ModuleActivationState.ACTIVE -> Icons.Rounded.CheckCircleOutline
        ModuleActivationState.RESTART_REQUIRED -> Icons.Rounded.ErrorOutline
        ModuleActivationState.INACTIVE -> Icons.Outlined.Cancel
    }

    val content = StatusContent(title = title, line = line, mode = mode, icon = icon)
    if (LocalUiMode.current == UiMode.Miuix) {
        MiuixStatusCard(state = state, content = content, modifier = modifier)
    } else {
        MaterialStatusCard(state = state, content = content, modifier = modifier)
    }
}

/** KernelSU 的 Material 状态条：Surface + ListItem，左侧状态图标，右侧模式标签。 */
@Composable
private fun MaterialStatusCard(
    state: ModuleActivationState,
    content: StatusContent,
    modifier: Modifier,
) {
    val container = when (state) {
        ModuleActivationState.ACTIVE -> MaterialTheme.colorScheme.secondaryContainer
        ModuleActivationState.RESTART_REQUIRED -> MaterialTheme.colorScheme.tertiaryContainer
        ModuleActivationState.INACTIVE -> MaterialTheme.colorScheme.errorContainer
    }
    val onContainer = when (state) {
        ModuleActivationState.ACTIVE -> MaterialTheme.colorScheme.onSecondaryContainer
        ModuleActivationState.RESTART_REQUIRED -> MaterialTheme.colorScheme.onTertiaryContainer
        ModuleActivationState.INACTIVE -> MaterialTheme.colorScheme.onErrorContainer
    }
    val tagBackground = when (state) {
        ModuleActivationState.ACTIVE -> MaterialTheme.colorScheme.primary
        ModuleActivationState.RESTART_REQUIRED -> MaterialTheme.colorScheme.tertiary
        ModuleActivationState.INACTIVE -> MaterialTheme.colorScheme.error
    }
    val tagContent = when (state) {
        ModuleActivationState.ACTIVE -> MaterialTheme.colorScheme.onPrimary
        ModuleActivationState.RESTART_REQUIRED -> MaterialTheme.colorScheme.onTertiary
        ModuleActivationState.INACTIVE -> MaterialTheme.colorScheme.onError
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 13.dp),
        color = container,
        contentColor = onContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        ListItem(
            leadingContent = {
                Icon(content.icon, contentDescription = content.title)
            },
            trailingContent = content.mode?.let { label ->
                {
                    MaterialStatusTag(
                        label = label,
                        backgroundColor = tagBackground,
                        contentColor = tagContent,
                    )
                }
            },
            supportingContent = { Text(content.line) },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = onContainer,
                leadingContentColor = onContainer,
                trailingContentColor = onContainer,
                supportingContentColor = onContainer.copy(alpha = 0.7f),
            ),
            content = {
                Text(
                    text = content.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            },
        )
    }
}

@Composable
private fun MaterialStatusTag(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .background(color = backgroundColor, shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

/** KernelSU 的 Miuix 状态卡：右下角大图标、左下角模式标签、左上角标题与版本。 */
@Composable
private fun MiuixStatusCard(
    state: ModuleActivationState,
    content: StatusContent,
    modifier: Modifier,
) {
    val dark = isInDarkTheme()
    val dynamic = MiuixTheme.isDynamicColor
    val scheme = MiuixTheme.colorScheme
    val container: Color
    val accent: Color
    when (state) {
        ModuleActivationState.ACTIVE -> {
            container = if (dynamic) scheme.secondaryContainer
            else if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
            accent = if (dynamic) scheme.primary else Color(0xFF36D167)
        }
        ModuleActivationState.RESTART_REQUIRED -> {
            container = if (dynamic) scheme.tertiaryContainer
            else if (dark) Color(0xFF3E2F1B) else Color(0xFFFFF0DB)
            accent = if (dynamic) scheme.onTertiaryContainer else Color(0xFFF5A623)
        }
        ModuleActivationState.INACTIVE -> {
            container = if (dynamic) scheme.errorContainer
            else if (dark) Color(0xFF310808) else Color(0xFFF8E2E2)
            accent = if (dynamic) scheme.error else Color(0xFFF72727)
        }
    }
    val onContainer = when {
        !dynamic -> scheme.onSurface
        state == ModuleActivationState.ACTIVE -> scheme.onSecondaryContainer
        state == ModuleActivationState.RESTART_REQUIRED -> scheme.onTertiaryContainer
        else -> scheme.onErrorContainer
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
    ) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            cornerRadius = 20.dp,
            colors = CardDefaults.defaultColors(color = container, contentColor = onContainer),
        ) {
            Box {
                // 与 KernelSU 一致：右下角大图标向右下偏移，让卡片圆角裁掉圆的右下角。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = 27.dp, y = 31.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    MiuixIcon(
                        imageVector = content.icon,
                        contentDescription = null,
                        modifier = Modifier.size(110.dp),
                        tint = accent.copy(alpha = 0.8f),
                    )
                }
                content.mode?.let { mode ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        MiuixText(
                            text = mode,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = onContainer,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column {
                        MiuixText(
                            text = content.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = onContainer,
                        )
                        Spacer(Modifier.height(1.dp))
                        MiuixText(
                            text = content.line,
                            fontSize = 15.sp,
                            color = onContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}
