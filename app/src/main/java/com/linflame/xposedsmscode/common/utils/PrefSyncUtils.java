package com.linflame.xposedsmscode.common.utils;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import com.linflame.xposedsmscode.common.constant.PrefConst;

import java.util.Map;

/**
 * Utility for real-time cross-process preference synchronization between the
 * module UI and the hooked processes (phone, system_server).
 */
public class PrefSyncUtils {

    public static final String ACTION_PREF_CHANGED = "com.linflame.xposedsmscode.ACTION_PREF_CHANGED";
    public static final String ACTION_REQUEST_PREF_SYNC = "com.linflame.xposedsmscode.ACTION_REQUEST_PREF_SYNC";

    private PrefSyncUtils() {
    }

    public static void broadcastPreferences(Context context) {
        if (context == null) return;
        try {
            SharedPreferences sp = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
            Bundle bundle = toBundle(sp);

            // 只发给电话进程：偏好里有验证码关键字等配置，避免隐式广播被其它应用监听
            Intent intent = new Intent(ACTION_PREF_CHANGED);
            intent.putExtras(bundle);
            intent.setPackage("com.android.phone");
            context.sendBroadcast(intent);

            XLog.d("Broadcasted updated preferences to hooked processes");
        } catch (Throwable t) {
            XLog.w("Failed to broadcast preferences: " + t.getMessage());
        }
    }

    public static Bundle toBundle(SharedPreferences sp) {
        // 先放一份完整默认值，再用真实值覆盖
        Bundle bundle = PrefDefaults.newBundle();
        if (sp == null) return bundle;

        // Overlay actual user values
        Map<String, ?> all = sp.getAll();
        if (all != null) {
            for (Map.Entry<String, ?> entry : all.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if (v instanceof Boolean) bundle.putBoolean(k, (Boolean) v);
                else if (v instanceof String) bundle.putString(k, (String) v);
                else if (v instanceof Integer) bundle.putInt(k, (Integer) v);
                else if (v instanceof Long) bundle.putLong(k, (Long) v);
                else if (v instanceof Float) bundle.putFloat(k, (Float) v);
            }
        }
        if (bundle.getBoolean(PrefConst.KEY_BLOCK_SMS, false)) {
            bundle.putBoolean(PrefConst.KEY_MARK_AS_READ, false);
            bundle.putBoolean(PrefConst.KEY_DELETE_SMS, false);
        }
        return bundle;
    }
}
