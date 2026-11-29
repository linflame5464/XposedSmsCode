package com.linflame.xposedsmscode.ui.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.linflame.xposedsmscode.common.constant.PrefConst

/** 启用 / 禁用桌面图标别名（HomeActivityAlias）。 */
fun setLauncherIconVisible(context: Context, visible: Boolean) {
    try {
        val alias = ComponentName(context.packageName, context.packageName + ".HomeActivityAlias")
        context.packageManager.setComponentEnabledSetting(
            alias,
            if (visible) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    } catch (_: Throwable) {
    }
}

/** 按偏好同步桌面图标可见性（恢复备份后调用）。 */
fun applyLauncherIconVisibility(context: Context) {
    val hidden = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        .getBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false)
    setLauncherIconVisible(context, !hidden)
}
