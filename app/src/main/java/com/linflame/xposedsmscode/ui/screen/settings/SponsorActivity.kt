package com.linflame.xposedsmscode.ui.screen.settings

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.ui.component.settings.SettingsEntry
import com.linflame.xposedsmscode.ui.component.settings.SettingsGroup
import com.linflame.xposedsmscode.ui.component.settings.SettingsScaffold
import com.linflame.xposedsmscode.ui.compose.StyleDialog
import com.linflame.xposedsmscode.ui.compose.StyleTextButton
import com.linflame.xposedsmscode.ui.compose.StyledActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SponsorActivity : StyledActivity() {
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SponsorActivity::class.java))
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun Content() {
        var qrMethod by remember { mutableStateOf<Boolean?>(null) }
        val scope = rememberCoroutineScope()

        fun saveQr(isWechat: Boolean) {
            val resId = if (isWechat) R.drawable.donation_wechat
            else R.drawable.donation_alipay
            val fileName = if (isWechat) "wechat" else "alipay"
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    saveQrToGallery(this@SponsorActivity, resId, "xposedsmscode-$fileName")
                }
                Toast.makeText(
                    this@SponsorActivity,
                    if (saved) R.string.donation_qr_saved
                    else R.string.donation_qr_save_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }

        SettingsScaffold(
            title = stringResource(R.string.donation_title),
            bottomInnerPadding = 32.dp,
            onBack = { finish() },
            groups = listOf(
                SettingsGroup(
                    entries = listOf(
                        SettingsEntry.Custom {
                            Column {
                                SponsorRow(
                                    icon = Icons.Rounded.Favorite,
                                    title = stringResource(R.string.donation_wechat),
                                    summary = stringResource(R.string.donation_wechat_summary),
                                    onClick = { qrMethod = true },
                                    onLongClick = { saveQr(true) },
                                )
                                HorizontalDivider()
                                SponsorRow(
                                    icon = Icons.Rounded.Paid,
                                    title = stringResource(R.string.donation_alipay),
                                    summary = stringResource(R.string.donation_alipay_summary),
                                    onClick = {
                                        if (!openAlipay(this@SponsorActivity)) {
                                            qrMethod = false
                                        }
                                    },
                                    onLongClick = { saveQr(false) },
                                )
                            }
                        }
                    )
                )
            ),
        )

        qrMethod?.let { isWechat ->
            StyleDialog(
                onDismissRequest = { qrMethod = null },
                title = {
                    Text(
                        stringResource(
                            if (isWechat) R.string.donation_wechat
                            else R.string.donation_alipay
                        )
                    )
                },
                text = {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(
                                if (isWechat) R.drawable.donation_wechat
                                else R.drawable.donation_alipay
                            ),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .padding(vertical = 8.dp)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { saveQr(isWechat) },
                                ),
                            contentScale = ContentScale.Fit,
                        )
                        Text(
                            stringResource(
                                if (isWechat) R.string.donation_wechat_qr_hint
                                else R.string.donation_alipay_qr_hint
                            )
                        )
                        Text(
                            stringResource(R.string.donation_qr_long_press_save),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                },
                confirmButton = {
                    StyleTextButton(onClick = { qrMethod = null }) {
                        Text(stringResource(R.string.close))
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SponsorRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

private const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
private const val ALIPAY_URL = "https://qr.alipay.com/fkx10960ma8su7yb0wvhmbb"

private fun openAlipay(context: Context): Boolean {
    val installed = try {
        context.packageManager.getPackageInfo(ALIPAY_PACKAGE, 0)
        true
    } catch (_: Throwable) {
        false
    }
    if (!installed) {
        return false
    }

    val candidates = listOf(
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse(
                "alipays://platformapi/startapp?appId=20000067&url=${Uri.encode(ALIPAY_URL)}"
            )
        ).setPackage(ALIPAY_PACKAGE),
        Intent(Intent.ACTION_VIEW, Uri.parse(ALIPAY_URL)).setPackage(ALIPAY_PACKAGE),
    )
    for (intent in candidates) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: Throwable) {
        }
    }
    return false
}

private fun saveQrToGallery(context: Context, resId: Int, baseName: String): Boolean {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$baseName-${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(
            MediaStore.Images.Media.RELATIVE_PATH,
            Environment.DIRECTORY_PICTURES + "/XposedSmsCode"
        )
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    return try {
        resolver.openOutputStream(uri)?.use { output ->
            context.resources.openRawResource(resId).use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to open output stream")
        resolver.update(
            uri,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null,
        )
        true
    } catch (_: Throwable) {
        resolver.delete(uri, null, null)
        false
    }
}
