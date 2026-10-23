package com.linflame.xposedsmscode.ui.record.compose

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import com.linflame.xposedsmscode.ui.compose.StyledActivity

class ComposeCodeRecordActivity : StyledActivity() {
    @Composable override fun Content() { CodeRecordScreen(onBack = { finish() }) }
    companion object {
        @JvmStatic fun start(context: Context) { context.startActivity(Intent(context, ComposeCodeRecordActivity::class.java)) }
    }
}
