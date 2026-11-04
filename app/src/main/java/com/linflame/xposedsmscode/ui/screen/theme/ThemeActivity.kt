package com.linflame.xposedsmscode.ui.screen.theme

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import com.linflame.xposedsmscode.ui.compose.StyledActivity

class ThemeActivity : StyledActivity() {
    @Composable
    override fun Content() {
        ThemeScreen(onBack = { finish() })
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            if (context is com.linflame.xposedsmscode.ui.MainActivity &&
                context.navigate(com.linflame.xposedsmscode.ui.navigation.Route.Theme)) return
            context.startActivity(Intent(context, ThemeActivity::class.java))
        }
    }
}
