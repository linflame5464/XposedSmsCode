package com.linflame.xposedsmscode.common.utils;

import android.content.SharedPreferences;
import com.linflame.xposedsmscode.common.constant.PrefConst;

/** Keep inbox-only operations off while code SMS delivery is blocked. */
public final class PreferenceRules {
    private PreferenceRules() {}

    public static void setBoolean(SharedPreferences prefs, String key, boolean value) {
        SharedPreferences.Editor editor = prefs.edit();
        if ((PrefConst.KEY_MARK_AS_READ.equals(key) || PrefConst.KEY_DELETE_SMS.equals(key))
                && prefs.getBoolean(PrefConst.KEY_BLOCK_SMS, false)) {
            value = false;
        }
        editor.putBoolean(key, value);
        if (PrefConst.KEY_BLOCK_SMS.equals(key) && value) {
            editor.putBoolean(PrefConst.KEY_MARK_AS_READ, false);
            editor.putBoolean(PrefConst.KEY_DELETE_SMS, false);
        }
        editor.apply();
    }

    public static void normalize(SharedPreferences prefs) {
        if (prefs.getBoolean(PrefConst.KEY_BLOCK_SMS, false)
                && (prefs.getBoolean(PrefConst.KEY_MARK_AS_READ, false)
                    || prefs.getBoolean(PrefConst.KEY_DELETE_SMS, false))) {
            prefs.edit().putBoolean(PrefConst.KEY_MARK_AS_READ, false)
                    .putBoolean(PrefConst.KEY_DELETE_SMS, false).apply();
        }
    }
}
