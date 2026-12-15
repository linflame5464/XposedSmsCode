// Adapted from KernelSU Manager (https://github.com/tiann/KernelSU), GPL-3.0.
package com.linflame.xposedsmscode.ui.screen.about

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.linflame.xposedsmscode.BuildConfig
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.data.http.ApiConst
import com.linflame.xposedsmscode.ui.LocalUiMode
import com.linflame.xposedsmscode.ui.UiMode
import com.linflame.xposedsmscode.ui.compose.PrivacyNoticeDialog

internal class AboutEntry(val title: String, val onClick: () -> Unit)

internal class AboutUiState(
    val title: String,
    val appName: String,
    val versionName: String,
    val links: List<AboutEntry>,
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    val state = AboutUiState(
        title = stringResource(R.string.about_title),
        appName = stringResource(R.string.app_name),
        versionName = stringResource(R.string.about_release_version, BuildConfig.VERSION_NAME),
        links = listOf(
            AboutEntry(stringResource(R.string.privacy_entry_title)) { showPrivacy = true },
            AboutEntry(stringResource(R.string.source_github_title)) {
                openUrl(context, ApiConst.GITHUB_PROJECT_URL)
            },
            AboutEntry(stringResource(R.string.source_gitlab_title)) {
                openUrl(context, ApiConst.GITLAB_PROJECT_URL)
            },
        ),
    )
    when (LocalUiMode.current) {
        UiMode.Miuix -> AboutScreenMiuix(state, onBack)
        UiMode.Material -> AboutScreenMaterial(state, onBack)
    }
    if (showPrivacy) PrivacyNoticeDialog(context) { showPrivacy = false }
}

private fun openUrl(context: android.content.Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, url, Toast.LENGTH_LONG).show()
    }
}

/** Compose the same two vector layers as the launcher, accounting for adaptive icon insets. */
@Composable
internal fun BoxScope.AboutIcon() {
    Image(painterResource(R.drawable.app_icon_background), null, Modifier.matchParentSize())
    Image(
        painterResource(R.drawable.app_icon_foreground), null,
        Modifier.matchParentSize().graphicsLayer { scaleX = 1.4f; scaleY = 1.4f },
    )
}
