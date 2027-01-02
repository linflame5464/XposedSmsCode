package com.linflame.xposedsmscode.core.constant;

import android.os.Build;
import com.linflame.xposedsmscode.BuildConfig;
/** All supported Android versions (8.0+) load the module integration. */
public final class ModulePlatform {
    private ModulePlatform() {}

    public static boolean supportsIntegration() {
        return supportsIntegration(Build.VERSION.SDK_INT);
    }

    static boolean supportsIntegration(int sdk) {
        return sdk >= Build.VERSION_CODES.O;
    }

    /**
     * LibXposed 的新版框架向后兼容旧模块 API，因此只检查模块声明的最低 API，不把开发
     * 所用的 targetApiVersion 当作最高支持版本。
     */
    public static boolean supportsRuntimeApi(int runtimeApi) {
        return runtimeApi >= BuildConfig.XPOSED_MIN_API;
    }
}
