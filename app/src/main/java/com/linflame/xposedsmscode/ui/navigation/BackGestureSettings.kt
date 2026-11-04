package com.linflame.xposedsmscode.ui.navigation

import android.content.pm.ApplicationInfo
import android.os.Build
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** Matches KernelSU's per-process predictive back toggle on Android 14+. */
object BackGestureSettings {
    fun setPredictiveBack(info: ApplicationInfo, enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        runCatching {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"
            )
            val method = ApplicationInfo::class.java.getDeclaredMethod(
                "setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(info, enabled)
        }
    }
}
