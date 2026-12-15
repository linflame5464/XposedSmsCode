package com.linflame.xposedsmscode.ui.component.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.compose.StyleIconButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon

@Composable
internal fun PageAction(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    StyleIconButton(onClick = onClick) {
        if (LocalUiMode.current == UiMode.Miuix) {
            MiuixIcon(icon, stringResource(label), Modifier.size(26.dp))
        } else {
            Icon(icon, stringResource(label))
        }
    }
}
