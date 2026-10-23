package com.linflame.xposedsmscode.common.constant;

import com.linflame.xposedsmscode.BuildConfig;

/**
 * Preference相关的常量
 */
public interface PrefConst {

    String PREF_NAME = BuildConfig.APPLICATION_ID + "_preferences";

    // General
    String KEY_ENABLE = "pref_enable";
    String KEY_HIDE_LAUNCHER_ICON = "pref_hide_launcher_icon";

    // SMS Code
    String KEY_SHOW_TOAST = "pref_show_toast";
    String KEY_COPY_TO_CLIPBOARD = "pref_copy_to_clipboard";
    String KEY_ENABLE_AUTO_INPUT_CODE = "pref_enable_auto_input_code";
    String KEY_AUTO_INPUT_CODE_DELAY = "pref_auto_input_code_delay";
    String KEY_AUTO_INPUT_CODE_DELAY_DEFAULT = "0";
    String KEY_BLOCK_SMS = "pref_block_sms";
    String KEY_DEDUPLICATE_SMS = "pref_deduplicate_sms";


    // Code Notification
    String KEY_SHOW_CODE_NOTIFICATION = "pref_show_code_notification";
    /** 验证码通知由模块 App 自己发出（默认 false：由电话服务发出） */
    String KEY_NOTIFY_FROM_APP = "pref_notify_from_app";
    String KEY_AUTO_CANCEL_CODE_NOTIFICATION = "pref_auto_cancel_code_notification";
    String KEY_NOTIFICATION_RETENTION_TIME = "pref_notification_retention_time";
    String NOTIFICATION_RETENTION_TIME_DEFAULT = "5";


    // Code Record
    String KEY_ENABLE_CODE_RECORDS = "pref_enable_code_records";

    // Code Rules
    String KEY_SMSCODE_KEYWORDS = "pref_smscode_keywords";
    String SMSCODE_KEYWORDS_DEFAULT = SmsCodeConst.VERIFICATION_KEYWORDS_REGEX;

    // Experimental
    String KEY_MARK_AS_READ = "pref_mark_as_read";
    String KEY_DELETE_SMS = "pref_delete_sms";
    String KEY_KILL_ME = "pref_kill_me";

    // Others
    String KEY_VERBOSE_LOG_MODE = "pref_verbose_log_mode";

    // About
    String KEY_VERSION = "pref_version";

    // 从最近任务列表隐藏
    String KEY_HIDE_FROM_RECENTS = "pref_hide_from_recents";

    // 界面风格: material3 / miuix
    String KEY_UI_STYLE = "pref_ui_style";
    String KEY_LIQUID_GLASS = "pref_liquid_glass";

    // 底栏显示模式：仅图标 / 图标和文字 / 长按展开文字
    String KEY_BOTTOM_BAR_MODE = "pref_bottom_bar_mode";
    String BOTTOM_BAR_MODE_ICONS = "icons";
    String BOTTOM_BAR_MODE_LABELS = "labels";
    String BOTTOM_BAR_MODE_AUTO = "auto";
    String BOTTOM_BAR_MODE_DEFAULT = BOTTOM_BAR_MODE_ICONS;

    // 旧版开关，保留用于升级迁移和旧备份
    String KEY_BOTTOM_BAR_LABELS = "pref_bottom_bar_labels";
    boolean BOTTOM_BAR_LABELS_DEFAULT = false;

    String UI_STYLE_MATERIAL3 = "material3";
    String UI_STYLE_MIUIX = "miuix";
    String UI_STYLE_DEFAULT = UI_STYLE_MATERIAL3;
    boolean LIQUID_GLASS_DEFAULT = false;
}
