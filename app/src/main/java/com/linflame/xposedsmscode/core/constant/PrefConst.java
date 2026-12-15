package com.linflame.xposedsmscode.core.constant;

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
    String KEY_RECORD_AUTO_CLEAR_ENABLED = "pref_record_auto_clear_enabled";
    String KEY_RECORD_AUTO_CLEAR_DAYS = "pref_record_auto_clear_days";

    String KEY_WEBDAV_URL = "pref_webdav_url";
    String KEY_WEBDAV_USER = "pref_webdav_user";
    String KEY_WEBDAV_PASSWORD = "pref_webdav_password";
    String KEY_WEBDAV_SCHEDULE = "pref_webdav_schedule";
    String KEY_WEBDAV_INTERVAL_HOURS = "pref_webdav_interval_hours";
    /** 定时同步的备份范围：settings / records / all，缺省 all。 */
    String KEY_WEBDAV_SCHEDULE_SCOPE = "pref_webdav_schedule_scope";
    /** 定时同步范围缺省值，与 BackupScope.ALL 一致。 */
    String WEBDAV_SCHEDULE_SCOPE_DEFAULT = "all";
    String KEY_WEBDAV_TRIM_CLOUD = "pref_webdav_trim_cloud";
    /** 上传时直接覆盖云端记录，不先拉取合并 */
    String KEY_WEBDAV_OVERWRITE_CLOUD = "pref_webdav_overwrite_cloud";
    String KEY_APP_ICON_RULES = "pref_app_icon_rules";
    String KEY_WEBDAV_LAST_RESULT = "pref_webdav_last_result";
    String KEY_WEBDAV_LAST_SYNC = "pref_webdav_last_sync";
    /** 最近一次同步失败的时间 */
    String KEY_WEBDAV_LAST_FAIL_TIME = "pref_webdav_last_fail_time";

    // Code Rules
    String KEY_SMSCODE_KEYWORDS = "pref_smscode_keywords";
    String SMSCODE_KEYWORDS_DEFAULT = SmsCodeConst.VERIFICATION_KEYWORDS_REGEX;

    // Experimental
    String KEY_DELETE_SMS = "pref_delete_sms";
    /** 验证码提取成功后，把 OPPO/一加信息里的这条消息标记为已读并清掉它的通知 */
    String KEY_MARK_AS_READ = "pref_mark_as_read";
    String KEY_KILL_ME = "pref_kill_me";

    // Others
    String KEY_VERBOSE_LOG_MODE = "pref_verbose_log_mode";
    /** 已同步到系统固化模块的应用版本号，用于升级后自动刷新模块内容 */
    String KEY_SYSTEM_APP_SYNC_VERSION = "pref_system_app_sync_version";

    // About
    String KEY_VERSION = "pref_version";
    String KEY_IGNORED_UPDATE_VERSION = "pref_ignored_update_version";
    String KEY_UPDATE_CHANNEL = "pref_update_channel";
    String UPDATE_CHANNEL_GITLAB = "gitlab";
    String UPDATE_CHANNEL_GITHUB = "github";
    String UPDATE_CHANNEL_DEFAULT = UPDATE_CHANNEL_GITLAB;

    // 从最近任务列表隐藏
    String KEY_HIDE_FROM_RECENTS = "pref_hide_from_recents";

    // 界面风格: material3 / miuix
    String KEY_UI_STYLE = "pref_ui_style";
    String KEY_LIQUID_GLASS = "pref_liquid_glass";

    // 主题（与 KernelSU 的设置项一一对应）
    /** 颜色模式，取值与 KernelSU 的 ColorMode 一致：0 跟随系统 / 1 浅色 / 2 深色 / 3-5 Monet / 6 AMOLED */
    String KEY_THEME_MODE = "pref_theme_mode";
    /** MIUIX 风格下是否跟随系统取色（Monet） */
    String KEY_MIUIX_MONET = "pref_miuix_monet";
    String KEY_MIUIX_PURE_BLACK = "pref_miuix_pure_black";
    /** 横向翻页手势：0 原生 / 1 跨轴 */
    String KEY_PAGER_INTERCEPTION_MODE = "pref_pager_interception_mode";
    /** 自定义种子色，0 表示跟随系统 / 默认 */
    String KEY_KEY_COLOR = "pref_key_color";
    /** MaterialKolor 配色风格，如 TonalSpot */
    String KEY_COLOR_STYLE = "pref_color_style";
    /** MaterialKolor 规范版本，如 SPEC_2025 */
    String KEY_COLOR_SPEC = "pref_color_spec";
    /** 顶栏 / 底栏背景模糊 */
    String KEY_ENABLE_BLUR = "pref_enable_blur";
    /** 悬浮底栏 */
    String KEY_FLOATING_BOTTOM_BAR = "pref_floating_bottom_bar";
    /** 悬浮底栏玻璃效果 */
    String KEY_FLOATING_BOTTOM_BAR_BLUR = "pref_floating_bottom_bar_blur";
    String KEY_BOTTOM_BAR_MODE = "pref_bottom_bar_mode";
    String BOTTOM_BAR_MODE_ICONS = "icons";
    String BOTTOM_BAR_MODE_LABELS = "labels";
    String BOTTOM_BAR_MODE_DEFAULT = BOTTOM_BAR_MODE_ICONS;
    /** 页面缩放比例 */
    String KEY_PAGE_SCALE = "pref_page_scale";
    String KEY_ENABLE_PREDICTIVE_BACK = "pref_enable_predictive_back";
    String KEY_ENABLE_SWIPE_DISMISS = "pref_enable_swipe_dismiss";

    // SIM 卡槽备注（0/1 对应卡1/卡2）
    String KEY_SIM_SLOT1_REMARK = "pref_sim_slot1_remark";
    String KEY_SIM_SLOT2_REMARK = "pref_sim_slot2_remark";
    String KEY_SIM_SLOT1_PREFIX = "pref_sim_slot1_prefix";
    String KEY_SIM_SLOT2_PREFIX = "pref_sim_slot2_prefix";
    String KEY_SIM_SLOT1_NUMBER = "pref_sim_slot1_number";
    String KEY_SIM_SLOT2_NUMBER = "pref_sim_slot2_number";

    String UI_STYLE_MATERIAL3 = "material3";
    String UI_STYLE_MIUIX = "miuix";
    String UI_STYLE_DEFAULT = UI_STYLE_MIUIX;
    boolean LIQUID_GLASS_DEFAULT = false;

    String COLOR_STYLE_DEFAULT = "TonalSpot";
    String COLOR_SPEC_DEFAULT = "SPEC_2025";
    float PAGE_SCALE_DEFAULT = 1.0f;
}
