package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.component.material.ExpressiveDialog
import com.linflame.xposedsmscode.ui.component.rememberControlledTextFieldState
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val LocalDialogButtonRole = staticCompositionLocalOf<GlassDialogButtonRole?> { null }

// Filter before committing: the caller may reject an edit without changing its model value.
private val DigitsOnly = InputTransformation {
    for (index in length - 1 downTo 0) {
        if (!asCharSequence()[index].isDigit()) replace(index, index + 1, "")
    }
}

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
        val miuixColors = MiuixTheme.colorScheme
        val firstControl = remember { FocusRequester() }
        val firstAction = remember { FocusRequester() }
        val lastAction = remember { FocusRequester() }
        ModalGlassDialog(
            show = true,
            initialFocus = firstAction,
            firstFocus = firstControl,
            lastFocus = lastAction,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = onDismissRequest
        ) {
            // The root overlay may have its own composition. Keep both palettes for mixed slots.
            MiuixTheme(colors = miuixColors) {
                MaterialTheme(colorScheme = materialColors) {
                    CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides miuixColors.onBackground,
                        top.yukonga.miuix.kmp.theme.LocalContentColor provides miuixColors.onBackground,
                        LocalDialogButtonRole provides GlassDialogButtonRole.Normal,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().focusRequester(firstControl),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProvideTextStyle(MiuixTheme.textStyles.title4, title)
                                ProvideTextStyle(MiuixTheme.textStyles.body1, text)
                            }
                            Row(
                                Modifier.fillMaxWidth().focusRequester(firstAction),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                if (dismissButton != null) {
                                    Box(Modifier.weight(1f), propagateMinConstraints = true) { dismissButton() }
                                }
                                Box(Modifier.weight(1f).focusRequester(lastAction), propagateMinConstraints = true) {
                                    CompositionLocalProvider(LocalDialogButtonRole provides GlassDialogButtonRole.Primary) {
                                        confirmButton()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        ExpressiveDialog(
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
        val role = LocalDialogButtonRole.current
        if (role != null) {
            GlassDialogButton(onClick = onClick, enabled = enabled, modifier = modifier, role = role) {
                CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides top.yukonga.miuix.kmp.theme.LocalContentColor.current
                ) {
                    ProvideTextStyle(MiuixTheme.textStyles.button) { content() }
                }
            }
            return
        }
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
    content: @Composable () -> Unit,
) {
    if (LocalUiMode.current == UiMode.Miuix) {
        top.yukonga.miuix.kmp.glass.GlassIconButton(onClick = onClick) { content() }
    } else {
        androidx.compose.material3.IconButton(onClick = onClick) { content() }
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
            GlassTextField(
                state = rememberControlledTextFieldState(value, onValueChange),
                modifier = Modifier.fillMaxWidth(),
                inputTransformation = if (keyboardOptions.keyboardType == KeyboardType.Number) DigitsOnly else null,
                lineLimits = if (singleLine) TextFieldLineLimits.SingleLine
                    else TextFieldLineLimits.MultiLine(minLines, maxLines),
                textStyle = if (isError) textStyle.copy(color = MaterialTheme.colorScheme.error) else textStyle,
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
    if (LocalUiMode.current == UiMode.Miuix) {
        CheckboxPreference(
            modifier = Modifier.testTag(tag),
            title = label,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
            checkboxLocation = CheckboxLocation.End,
            checked = selected,
            holdDownState = selected,
            onCheckedChange = { onClick() },
        )
        return
    }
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
