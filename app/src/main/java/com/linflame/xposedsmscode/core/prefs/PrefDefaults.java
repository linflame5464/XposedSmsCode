package com.linflame.xposedsmscode.core.prefs;

import android.os.Bundle;

import com.linflame.xposedsmscode.core.constant.PrefConst;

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
        bundle.putString(PrefConst.KEY_IGNORED_UPDATE_VERSION, "");
        bundle.putString(PrefConst.KEY_UPDATE_CHANNEL, PrefConst.UPDATE_CHANNEL_DEFAULT);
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
        bundle.putInt(PrefConst.KEY_THEME_MODE, 0);
        bundle.putBoolean(PrefConst.KEY_MIUIX_MONET, false);
        bundle.putInt(PrefConst.KEY_KEY_COLOR, 0);
        bundle.putString(PrefConst.KEY_COLOR_STYLE, PrefConst.COLOR_STYLE_DEFAULT);
        bundle.putString(PrefConst.KEY_COLOR_SPEC, PrefConst.COLOR_SPEC_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_ENABLE_BLUR, true);
        bundle.putBoolean(PrefConst.KEY_MIUIX_PURE_BLACK, false);
        bundle.putInt(PrefConst.KEY_PAGER_INTERCEPTION_MODE, 1);
        bundle.putBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR, false);
        bundle.putBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR, false);
        bundle.putString(PrefConst.KEY_BOTTOM_BAR_MODE, PrefConst.BOTTOM_BAR_MODE_DEFAULT);
        bundle.putFloat(PrefConst.KEY_PAGE_SCALE, PrefConst.PAGE_SCALE_DEFAULT);
        bundle.putBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, false);
        bundle.putBoolean(PrefConst.KEY_ENABLE_SWIPE_DISMISS, true);
        bundle.putString(PrefConst.KEY_SIM_SLOT1_REMARK, "");
        bundle.putString(PrefConst.KEY_SIM_SLOT2_REMARK, "");
        bundle.putString(PrefConst.KEY_SIM_SLOT1_PREFIX, "");
        bundle.putString(PrefConst.KEY_SIM_SLOT2_PREFIX, "");
        bundle.putString(PrefConst.KEY_SIM_SLOT1_NUMBER, "");
        bundle.putString(PrefConst.KEY_SIM_SLOT2_NUMBER, "");
        bundle.putBoolean(PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, false);
        bundle.putBoolean(PrefConst.KEY_ENABLE_CODE_RECORDS, true);
        bundle.putBoolean(PrefConst.KEY_RECORD_AUTO_CLEAR_ENABLED, false);
        bundle.putInt(PrefConst.KEY_RECORD_AUTO_CLEAR_DAYS, 30);
        bundle.putString(PrefConst.KEY_WEBDAV_URL, "");
        bundle.putString(PrefConst.KEY_WEBDAV_USER, "");
        bundle.putString(PrefConst.KEY_WEBDAV_PASSWORD, "");
        bundle.putBoolean(PrefConst.KEY_WEBDAV_SCHEDULE, false);
        bundle.putInt(PrefConst.KEY_WEBDAV_INTERVAL_HOURS, 24);
        bundle.putBoolean(PrefConst.KEY_WEBDAV_TRIM_CLOUD, false);
        bundle.putBoolean(PrefConst.KEY_WEBDAV_OVERWRITE_CLOUD, false);
        bundle.putString(PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE,
                PrefConst.WEBDAV_SCHEDULE_SCOPE_DEFAULT);
        bundle.putString(PrefConst.KEY_APP_ICON_RULES, "");
        bundle.putString(PrefConst.KEY_WEBDAV_LAST_RESULT, "");
        bundle.putLong(PrefConst.KEY_WEBDAV_LAST_SYNC, 0L);
        bundle.putLong(PrefConst.KEY_WEBDAV_LAST_FAIL_TIME, 0L);
        bundle.putBoolean(PrefConst.KEY_DELETE_SMS, false);
        bundle.putBoolean(PrefConst.KEY_MARK_AS_READ, false);
        bundle.putBoolean(PrefConst.KEY_KILL_ME, false);
    }

    public static Bundle newBundle() {
        Bundle bundle = new Bundle();
        putAll(bundle);
        return bundle;
    }
}
