package com.linflame.xposedsmscode.core.system;

import com.linflame.xposedsmscode.core.log.XLog;

/**
 * 当前Xposed模块相关工具类
 */
public class ModuleUtils {
    // 注意：类名与方法名（getModuleVersion / getApiVersion）会被 ModernHookEntry 反射按名查找，
    // proguard-rules.pro 里的 -keep 不能删。

    private ModuleUtils() {
    }

    /**
     * 返回模块版本 <br/>
     * 注意：该方法被本模块Hook住，返回的值是 BuildConfig.MODULE_VERSION，如果没被Hook则返回-1
     */
    public static int getModuleVersion() {
        XLog.d("getModuleVersion()");
        return -1;
    }

    /**
     * 返回当前运行的 Xposed API 版本
     * -1: 未激活, 102: 现代 LibXposed API 102（旧版 API 82 入口已移除）
     */
    public static int getApiVersion() {
        return -1;
    }
}
