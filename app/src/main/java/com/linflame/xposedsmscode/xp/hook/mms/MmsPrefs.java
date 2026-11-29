package com.linflame.xposedsmscode.xp.hook.mms;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import com.linflame.xposedsmscode.common.utils.PrefBridge;
import com.linflame.xposedsmscode.common.utils.RemotePreferences;
import com.linflame.xposedsmscode.data.db.DBProvider;

/** 短信 App 进程里读取模块偏好（该进程收不到模块的偏好广播，每次向 DBProvider 取） */
public final class MmsPrefs {

    private MmsPrefs() {
    }

    public static SharedPreferences load(Context context, LogSink log) {
        try {
            Bundle bundle = context.getContentResolver().call(
                    DBProvider.AUTHORITY_URI, "get_preferences", null, null);
            if (bundle != null && !bundle.isEmpty()) {
                return new RemotePreferences(bundle);
            }
        } catch (Throwable t) {
            if (log != null) {
                log.log(android.util.Log.WARN, "Failed to load prefs in mms: " + t.getMessage());
            }
        }
        try {
            return PrefBridge.loadPreferences(context);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
