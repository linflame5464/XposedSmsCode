package com.linflame.xposedsmscode.core.constant;

import android.os.Build;
/** All supported Android versions (8.0+) load the module integration. */
public final class ModulePlatform {
    private ModulePlatform() {}

    public static boolean supportsIntegration() {
        return supportsIntegration(Build.VERSION.SDK_INT);
    }

    static boolean supportsIntegration(int sdk) {
        return sdk >= Build.VERSION_CODES.O;
    }
}
