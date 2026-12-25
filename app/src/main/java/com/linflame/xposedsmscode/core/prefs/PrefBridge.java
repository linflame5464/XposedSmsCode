package com.linflame.xposedsmscode.core.prefs;

import com.linflame.xposedsmscode.core.log.XLog;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.UserManager;

import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.data.db.DBProvider;

/** Keep the phone's snapshot in memory only. A stale file must never authorize a later action. */
public final class PrefBridge {
    private static volatile SharedPreferences sCachedPreferences;

    private PrefBridge() {
    }

    public static synchronized void updateCachedPreferences(Bundle bundle) {
        SharedPreferences updated = snapshot(bundle);
        if (updated != null && (sCachedPreferences == null || !sCachedPreferences.getAll().equals(updated.getAll()))) {
            sCachedPreferences = updated;
        }
    }

    private static SharedPreferences snapshot(Bundle bundle) {
        if (bundle == null || !(bundle.get(PrefConst.KEY_ENABLE) instanceof Boolean)) return null;
        // Also filter snapshots from an older app that has not yet restarted.
        return new RemotePreferences(PrefSyncUtils.toBundle(new RemotePreferences(bundle), true));
    }

    public static void clearLegacyCache(Context phone) {
        if (phone == null || !"com.android.phone".equals(phone.getPackageName())) return;
        try {
            phone.deleteSharedPreferences("xsmscode_phone_prefs");
        } catch (RuntimeException unavailable) {
            XLog.w("Legacy module preferences unavailable");
        }
    }

    // 冷启动 IPC 期间可能收到更新广播，不让迟到的旧快照覆盖它。
    private static synchronized SharedPreferences cacheIfAbsent(SharedPreferences loaded) {
        if (sCachedPreferences == null) {
            sCachedPreferences = loaded;
        }
        return sCachedPreferences;
    }

    /** No disk or Binder calls when checking whether a queued action was disabled. */
    public static SharedPreferences latest(SharedPreferences snapshot) {
        SharedPreferences current = sCachedPreferences;
        return current != null ? current : snapshot;
    }

    /** The module provider uses credential-protected storage, unlike the phone process. */
    public static boolean isUserUnlocked(Context context) {
        if (context == null) return false;
        try {
            UserManager users = context.getSystemService(UserManager.class);
            return users != null && users.isUserUnlocked();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    public static SharedPreferences loadPreferences(Context context) {
        if (sCachedPreferences != null) {
            return sCachedPreferences;
        }

        if (!isUserUnlocked(context)) return null;

        try {
            Bundle b = context.getContentResolver().call(DBProvider.AUTHORITY_URI, "get_preferences", null, null);
            SharedPreferences loaded = snapshot(b);
            if (loaded != null) return cacheIfAbsent(loaded);
        } catch (RuntimeException error) {
            XLog.w("Failed to load preferences from DBProvider (%s)", error.getClass().getSimpleName());
        }

        // A default-enabled snapshot is not evidence of consent. Retry on the next delivery.
        XLog.d("No preferences available; leaving delivery untouched");
        return sCachedPreferences;
    }
}
