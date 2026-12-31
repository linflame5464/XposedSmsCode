package com.linflame.xposedsmscode.core.prefs;

import com.linflame.xposedsmscode.core.log.XLog;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import com.linflame.xposedsmscode.core.constant.PrefConst;

import java.util.Map;

/**
 * Utility for real-time cross-process preference synchronization between the
 * module UI and the hooked phone process.
 */
public class PrefSyncUtils {

    public static final String ACTION_PREF_CHANGED = "com.linflame.xposedsmscode.ACTION_PREF_CHANGED";
    public static final String ACTION_REQUEST_PREF_SYNC = "com.linflame.xposedsmscode.ACTION_REQUEST_PREF_SYNC";

    private PrefSyncUtils() {
    }

    public static void broadcastPreferences(Context context) {
        if (context == null || !ModulePlatform.supportsIntegration()) return;
        try {
            SharedPreferences sp = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
            Bundle bundle = toBundle(sp, true);

            // 只发给电话进程：偏好里有验证码关键字等配置，避免隐式广播被其它应用监听
            Intent intent = new Intent(ACTION_PREF_CHANGED);
            intent.putExtras(bundle);
            intent.setPackage("com.android.phone");
            context.sendBroadcast(intent, android.Manifest.permission.MODIFY_PHONE_STATE);

            XLog.d("Broadcasted updated preferences to hooked processes");
        } catch (Throwable t) {
            XLog.w("Failed to broadcast preferences (%s)", t.getClass().getSimpleName());
        }
    }

    public static Bundle toBundle(SharedPreferences sp, boolean phone) {
        boolean record = phone && XSPUtils.isEnabled(sp) && XSPUtils.recordSmsCodeEnabled(sp);
        Bundle bundle = PrefDefaults.newBundle();
        for (String key : new java.util.ArrayList<>(bundle.keySet())) {
            if (!HookPreferenceKeys.include(key, phone, record)) bundle.remove(key);
        }

        // Only a complete allow-listed snapshot crosses the process boundary.
        Map<String, ?> all = sp.getAll();
        if (all != null) {
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String k = entry.getKey();
                if (!HookPreferenceKeys.include(k, phone, record)) continue;
                Object v = entry.getValue();
                if (v instanceof Boolean) bundle.putBoolean(k, (Boolean) v);
                else if (v instanceof String) bundle.putString(k, (String) v);
                else if (v instanceof Integer) bundle.putInt(k, (Integer) v);
                else if (v instanceof Long) bundle.putLong(k, (Long) v);
                else if (v instanceof Float) bundle.putFloat(k, (Float) v);
            }
        }
        return bundle;
    }
}
