package com.linflame.xposedsmscode.common.utils;

import com.linflame.xposedsmscode.common.constant.PrefConst;

import android.content.SharedPreferences;

public class XSPUtils {

    private XSPUtils() {

    }

    /**
     * 总开关是否打开
     */
    public static boolean isEnabled(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_ENABLE, true) : true;
    }

    /**
     * 日志模式是否是verbose log模式
     */
    public static boolean isVerboseLogMode(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_VERBOSE_LOG_MODE, false);
    }

    /**
     * 自动输入总开关是否打开
     */
    public static boolean autoInputCodeEnabled(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_ENABLE_AUTO_INPUT_CODE, true) : true;
    }

    /**
     * 自动输入延迟(单位s)
     * @param preferences
     * @return
     */
    public static double getAutoInputCodeDelay(SharedPreferences preferences) {
        if (preferences == null) {
            return 0d;
        }
        String value = preferences.getString(PrefConst.KEY_AUTO_INPUT_CODE_DELAY, PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT);
        double delay;
        try {
            delay = Double.parseDouble(value == null ? PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT : value.trim());
        } catch (Exception e) {
            delay = Double.parseDouble(PrefConst.KEY_AUTO_INPUT_CODE_DELAY_DEFAULT);
        }
        if (!Double.isFinite(delay) || delay < 0d) {
            return 0d;
        }
        return Math.min(delay, 60d);
    }

    /**
     * 是否应该在复制验证码到系统剪切板之后显示Toast
     */
    public static boolean shouldShowToast(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_SHOW_TOAST, true) : true;
    }

    /**
     * 获取短信验证码关键字
     */
    public static String getSMSCodeKeywords(SharedPreferences preferences) {
        return preferences != null ? preferences.getString(PrefConst.KEY_SMSCODE_KEYWORDS,
                PrefConst.SMSCODE_KEYWORDS_DEFAULT) : PrefConst.SMSCODE_KEYWORDS_DEFAULT;
    }

    /**
     * 是否删除验证码短信
     */
    public static boolean deleteSmsEnabled(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_DELETE_SMS, false);
    }

    /**
     * 标记已读：仅对 OPPO/一加信息（com.android.mms）生效——直接改它的 bugle_db
     * 并清掉对应会话的通知。删除开启时没有意义（消息本来就会删掉）。
     * 拦截开启时普通短信进不来，但服务号消息仍会落在对方 App 里，所以依然可用。
     */
    public static boolean markAsReadEnabled(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_MARK_AS_READ, false);
    }

    /**
     * 是否复制到剪切板
     */
    public static boolean copyToClipboardEnabled(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_COPY_TO_CLIPBOARD, false) : false;
    }

    /**
     * 是否记录短信验证码
     */
    public static boolean recordSmsCodeEnabled(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_ENABLE_CODE_RECORDS, true) : true;
    }

    /**
     * 是否拦截短信通知
     */
    public static boolean blockSmsEnabled(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_BLOCK_SMS, false);
    }

    /**
     * 验证码提取成功后是否杀掉模块进程
     */
    public static boolean killMeEnabled(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_KILL_ME, false);
    }

    /**
     * 是否显示验证码通知
     */
    public static boolean showCodeNotification(SharedPreferences preferences) {
        return preferences != null ? preferences.getBoolean(PrefConst.KEY_SHOW_CODE_NOTIFICATION, true) : true;
    }

    /**
     * 验证码通知是否由模块 App 自己发出（否则由电话服务发出）
     */
    public static boolean notifyFromApp(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_NOTIFY_FROM_APP, false);
    }

    /**
     * 是否自动清除验证码通知
     */
    public static boolean autoCancelCodeNotification(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_AUTO_CANCEL_CODE_NOTIFICATION, false);
    }

    /**
     * 获取验证码通知保留时间
     */
    public static int getNotificationRetentionTime(SharedPreferences preferences) {
        if (preferences == null) {
            return 0;
        }
        String value = preferences.getString(PrefConst.KEY_NOTIFICATION_RETENTION_TIME,
                PrefConst.NOTIFICATION_RETENTION_TIME_DEFAULT);
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 是否过滤掉重复短信
     */
    public static boolean deduplicateSms(SharedPreferences preferences) {
        return preferences != null && preferences.getBoolean(PrefConst.KEY_DEDUPLICATE_SMS, false);
    }
}