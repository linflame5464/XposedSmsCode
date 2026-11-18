package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun StyleDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        val materialColors = MaterialTheme.colorScheme
        val miuixColors = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
        val textScrollState = rememberScrollState()
        OverlayDialog(
            show = true,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            renderInRootScaffold = true,
            onDismissRequest = onDismissRequest
        ) {
            // OverlayDialog may start a separate composition; re-provide both themes so Material 3
            // text and MIUIX buttons never fall back to the light default palette.
            top.yukonga.miuix.kmp.theme.MiuixTheme(colors = miuixColors) {
                MaterialTheme(colorScheme = materialColors) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides materialColors.onSurface,
                        top.yukonga.miuix.kmp.theme.LocalContentColor provides miuixColors.onBackground,
                    ) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val maxDialogHeight = (maxHeight - 40.dp).coerceAtLeast(160.dp)
                            Column(
                                Modifier.fillMaxWidth()
                                    .heightIn(max = maxDialogHeight)
                                    .verticalScroll(textScrollState),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                                text()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    dismissButton?.invoke()
                                    confirmButton()
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
fun StyleButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if (LocalUiMode.current == UiMode.Miuix) {
        top.yukonga.miuix.kmp.basic.Button(
            onClick = onClick,
            enabled = enabled,
            colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                top.yukonga.miuix.kmp.theme.LocalContentColor provides
                        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onPrimary,
                androidx.compose.material3.LocalContentColor provides
                        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onPrimary,
            ) {
                content()
            }
        }
    } else {
        androidx.compose.material3.Button(onClick = onClick, enabled = enabled, content = content)
    }
}

@Composable
fun StyleTextButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        top.yukonga.miuix.kmp.basic.Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            minWidth = 0.dp,
            minHeight = 40.dp,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            content = content
        )
    } else {
        androidx.compose.material3.TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            content = content
        )
    }
}

@Composable
fun StyleIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        top.yukonga.miuix.kmp.basic.IconButton(onClick = onClick, enabled = enabled) { content() }
    } else {
        androidx.compose.material3.IconButton(onClick = onClick, enabled = enabled) { content() }
    }
}

@Composable
fun StyleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    isError: Boolean = false,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            label?.let {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides
                            top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurfaceVariantActions
                ) {
                    it()
                }
            }
            top.yukonga.miuix.kmp.basic.TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = textStyle,
                keyboardOptions = keyboardOptions
            )
        }
    } else {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = label,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = isError,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions
        )
    }
}

@Composable
fun SelectionRow(label: String, selected: Boolean, tag: String = "", onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag).clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh, shape)
            .border(
                if (selected) 1.dp else 0.dp,
                if (selected) colors.primary else Color.Transparent,
                shape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            textAlign = TextAlign.Center,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface
        )
        if (selected) Text("✓", Modifier.align(Alignment.CenterEnd), color = colors.primary)
    }
}


/**
 * 次要文字颜色：跟随当前主题。
 *
 * Miuix 行用的是 onSurfaceVariantSummary，Material 3 行用的是 onSurfaceVariant；
 * 自定义/共享界面直接用 MaterialTheme.colorScheme.onSurfaceVariant 在 Miuix 下
 * 会显得更灰，和标准行不一致，所以统一走这里取色。
 */
@Composable
fun styleSecondaryColor(): Color =
    if (LocalUiMode.current == UiMode.Miuix) {
        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
