package com.linflame.xposedsmscode.ui.compose

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScaffold(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    if (LocalSmsCodeUiStyle.current == SmsCodeUiStyle.Miuix) {
        top.yukonga.miuix.kmp.basic.Scaffold(topBar = {
            top.yukonga.miuix.kmp.basic.SmallTopAppBar(title = title,
                navigationIcon = { StyleTextButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
                actions = { Row(content = actions) })
        }, content = content)
    } else {
        Scaffold(topBar = { TopAppBar(title = { Text(title) },
            navigationIcon = { StyleTextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }, actions = actions) }, content = content)
    }
}
