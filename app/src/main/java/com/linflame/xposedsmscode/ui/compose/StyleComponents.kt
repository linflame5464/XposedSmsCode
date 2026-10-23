package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun StyleCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Card(modifier = modifier, cornerRadius = 22.dp) { Column(content = content) }
    } else {
        androidx.compose.material3.Card(modifier = modifier, shape = RoundedCornerShape(24.dp), content = content)
    }
}

@Composable
fun StyleSwitch(checked: Boolean, enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    } else {
        androidx.compose.material3.Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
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
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        OverlayDialog(show = true, modifier = Modifier.semantics { testTagsAsResourceId = true },
            renderInRootScaffold = true, onDismissRequest = onDismissRequest) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                text()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    } else {
        androidx.compose.material3.AlertDialog(onDismissRequest = onDismissRequest,
            modifier = Modifier.semantics { testTagsAsResourceId = true }, title = title,
            text = text, confirmButton = confirmButton, dismissButton = dismissButton)
    }
}

@Composable
fun StyleButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Button(onClick = onClick, enabled = enabled,
            colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(), content = content)
    } else androidx.compose.material3.Button(onClick = onClick, enabled = enabled, content = content)
}

@Composable
fun StyleTextButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Button(onClick = onClick, enabled = enabled,
            minWidth = 0.dp, minHeight = 40.dp,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp), content = content)
    } else androidx.compose.material3.TextButton(onClick = onClick, enabled = enabled, content = content)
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
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            label?.invoke()
            top.yukonga.miuix.kmp.basic.TextField(value = value, onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(), singleLine = singleLine, minLines = minLines, maxLines = maxLines,
                textStyle = textStyle, keyboardOptions = keyboardOptions)
        }
    } else androidx.compose.material3.OutlinedTextField(value = value, onValueChange = onValueChange,
        modifier = modifier, label = label, singleLine = singleLine, minLines = minLines, maxLines = maxLines,
        isError = isError, textStyle = textStyle, keyboardOptions = keyboardOptions)
}

@Composable
fun SelectionRow(label: String, selected: Boolean, tag: String = "", onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag).clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh, shape)
            .border(if (selected) 1.dp else 0.dp,
                if (selected) colors.primary else androidx.compose.ui.graphics.Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(label, modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            textAlign = TextAlign.Center, color = if (selected) colors.onPrimaryContainer else colors.onSurface)
        if (selected) androidx.compose.material3.Text("✓", Modifier.align(Alignment.CenterEnd), color = colors.primary)
    }
}