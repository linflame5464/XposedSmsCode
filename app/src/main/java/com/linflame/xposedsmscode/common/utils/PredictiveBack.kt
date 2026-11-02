package com.linflame.xposedsmscode.common.utils

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * 预测性返回手势开关。
 *
 * Android 14 起可通过 ApplicationInfo#setEnableOnBackInvokedCallback 在运行时切换；
 * 该方法属于隐藏 API，先通过 HiddenApiBypass 放行，失败时保持 manifest 中的默认值。
 */
object PredictiveBack {

    fun apply(context: Context, enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        runCatching {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"
            )
            val method = ApplicationInfo::class.java.getDeclaredMethod(
                "setEnableOnBackInvokedCallback",
                Boolean::class.javaPrimitiveType,
            )
            method.isAccessible = true
            method.invoke(context.applicationInfo, enabled)
        }
    }
}
