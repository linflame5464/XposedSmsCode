package com.linflame.xposedsmscode.core.prefs;

import static com.linflame.xposedsmscode.core.constant.PrefConst.*;

import com.linflame.xposedsmscode.core.sim.SimCardConfigStore;

import java.util.Set;

/** New app-only settings must stay private by default, including future backup credentials. */
final class HookPreferenceKeys {
    private static final Set<String> COMMON = Set.of(KEY_ENABLE, KEY_BLOCK_SMS, KEY_MARK_AS_READ, KEY_DELETE_SMS);
    private static final Set<String> PHONE = Set.of(KEY_VERBOSE_LOG_MODE, KEY_COPY_TO_CLIPBOARD,
            KEY_SHOW_TOAST, KEY_DEDUPLICATE_SMS, KEY_ENABLE_AUTO_INPUT_CODE, KEY_AUTO_INPUT_CODE_DELAY,
            KEY_SMSCODE_KEYWORDS, KEY_SHOW_CODE_NOTIFICATION, KEY_NOTIFY_FROM_APP,
            KEY_AUTO_CANCEL_CODE_NOTIFICATION, KEY_NOTIFICATION_RETENTION_TIME, KEY_ENABLE_CODE_RECORDS,
            KEY_KILL_ME, KEY_APP_ICON_RULES);
    private static final Set<String> RECORD = Set.of(SimCardConfigStore.KEY_CONFIGS, KEY_SIM_SLOT1_PREFIX,
            KEY_SIM_SLOT2_PREFIX, KEY_SIM_SLOT1_NUMBER, KEY_SIM_SLOT2_NUMBER);

    private HookPreferenceKeys() {}

    static boolean include(String key, boolean phone, boolean record) {
        return key != null && (COMMON.contains(key) || (phone && (PHONE.contains(key)
                || (record && RECORD.contains(key)))));
    }
}
