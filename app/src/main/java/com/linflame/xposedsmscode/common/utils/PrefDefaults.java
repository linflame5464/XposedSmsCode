package com.linflame.xposedsmscode.common.utils;

import android.os.Bundle;

import com.linflame.xposedsmscode.common.constant.PrefConst;

/** Shared defaults for the Compose UI, provider and hooked processes. */
public final class PrefDefaults {

    private PrefDefaults() {
    }

    /**
     * 写入全部默认值（调用方可以随后用真实值覆盖）。
     */
    public static void putAll(Bundle bundle) {
        if (bundle == null) {
            return;
        }
        bundle.putString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME, PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_HIDE_LAUNCHER_ICON, false);
        bundle.putBoolean(PrefConst.KEY_VERBOSE_LOG_MODE, false);
        bundle.putBoolean(PrefConst.KEY_ENABLE, true);
        bundle.putBoolean(PrefConst.KEY_COPY_TO_CLIPBOARD, false);
        bundle.putBoolean(PrefConst.KEY_SHOW_TOAST, true);
        bundle.putBoolean(PrefConst.KEY_BLOCK_SMS, false);
        bundle.putBoolean(PrefConst.KEY_DEDUPLICATE_SMS, false);
        bundle.putBoolean(PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, true);
        bundle.putString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT);
        bundle.putString(PrefConst.KEY_SMSCODE_KEYWORDS, PrefConst.SMSCODE_KEYWORDS_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true);
        bundle.putBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false);
        bundle.putBoolean(PrefConst.KEY_HIDE_FROM_RECENTS, false);
        bundle.putString(PrefConst.KEY_UI_STYLE, PrefConst.UI_STYLE_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_LIQUID_GLASS, PrefConst.LIQUID_GLASS_DEFAULT);
        bundle.putString(PrefConst.KEY_BOTTOM_BAR_MODE, PrefConst.BOTTOM_BAR_MODE_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_BOTTOM_BAR_LABELS, PrefConst.BOTTOM_BAR_LABELS_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, false);
        bundle.putBoolean(PrefConst.KEY_ENABLE_CODE_RECORDS, true);
        bundle.putBoolean(PrefConst.KEY_MARK_AS_READ, false);
        bundle.putBoolean(PrefConst.KEY_DELETE_SMS, false);
        bundle.putBoolean(PrefConst.KEY_KILL_ME, false);
    }

    public static Bundle newBundle() {
        Bundle bundle = new Bundle();
        putAll(bundle);
        return bundle;
    }
}
