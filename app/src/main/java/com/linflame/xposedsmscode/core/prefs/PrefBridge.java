package com.linflame.xposedsmscode.core.prefs;

import com.linflame.xposedsmscode.core.log.XLog;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.data.db.DBProvider;

public class PrefBridge {

    private static volatile SharedPreferences sCachedPreferences = null;

    private PrefBridge() {
    }

    public static synchronized void updateCachedPreferences(Bundle bundle, Context context) {
        if (bundle != null && !bundle.isEmpty()) {
            sCachedPreferences = new RemotePreferences(bundle);
            XLog.d("Updated in-memory cached preferences");
            if (context != null) {
                try {
                    SharedPreferences localSp = context.getSharedPreferences("xsmscode_phone_prefs", Context.MODE_PRIVATE);
                    SharedPreferences.Editor editor = localSp.edit();
                    for (String key : bundle.keySet()) {
                        Object val = bundle.get(key);
                        if (val instanceof Boolean) editor.putBoolean(key, (Boolean) val);
                        else if (val instanceof String) editor.putString(key, (String) val);
                        else if (val instanceof Integer) editor.putInt(key, (Integer) val);
                        else if (val instanceof Long) editor.putLong(key, (Long) val);
                        else if (val instanceof Float) editor.putFloat(key, (Float) val);
                    }
                    editor.apply();
                    XLog.d("Persisted preferences to local phone storage");
                } catch (Throwable ignored) {}
            }
        }
    }

    public static SharedPreferences loadPreferences(Context context) {
        if (sCachedPreferences != null) {
            return sCachedPreferences;
        }

        if (context == null) {
            try {
                Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
                java.lang.reflect.Method currentAppMethod = activityThreadClass.getDeclaredMethod("currentApplication");
                Object app = currentAppMethod.invoke(null);
                if (app instanceof Context) {
                    context = (Context) app;
                }
            } catch (Throwable ignored) {}
        }

        // 1. Check local phone storage (saved from previous broadcasts)
        if (context != null) {
            try {
                SharedPreferences localSp = context.getSharedPreferences("xsmscode_phone_prefs", Context.MODE_PRIVATE);
                if (!localSp.getAll().isEmpty()) {
                    sCachedPreferences = localSp;
                    XLog.d("Loaded preferences from local phone storage");
                    return sCachedPreferences;
                }
            } catch (Throwable ignored) {}
        }

        // 2. Check DBProvider IPC
        if (context != null) {
            try {
                Bundle b = context.getContentResolver().call(DBProvider.AUTHORITY_URI, "get_preferences", null, null);
                if (b != null && !b.isEmpty()) {
                    XLog.d("Loaded preferences from DBProvider IPC successfully");
                    sCachedPreferences = new RemotePreferences(b);
                    return sCachedPreferences;
                }
            } catch (Throwable t) {
                XLog.w("Failed to load preferences from DBProvider: " + t.getMessage());
            }
        }
        try {
            de.robv.android.xposed.XSharedPreferences xsp =
                    new de.robv.android.xposed.XSharedPreferences(BuildConfig.APPLICATION_ID, PrefConst.PREF_NAME);
            xsp.reload();
            if (!xsp.getAll().isEmpty()) {
                XLog.d("Loaded preferences from XSharedPreferences");
                return xsp;
            }
        } catch (Throwable ignored) {}

        // Shared defaults are supplied by PrefDefaults.
        XLog.d("Loaded preferences using safe defaults (last resort)");
        return new RemotePreferences(PrefDefaults.newBundle());
    }
}
