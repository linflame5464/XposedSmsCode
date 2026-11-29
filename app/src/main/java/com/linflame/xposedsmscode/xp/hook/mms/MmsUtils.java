package com.linflame.xposedsmscode.xp.hook.mms;

import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;
import android.text.TextUtils;

/** 短信 App hook 共用的文本/系统库工具 */
public final class MmsUtils {

    private MmsUtils() {
    }

    public static String charSequenceToString(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    public static void appendPart(StringBuilder builder, String part) {
        if (part == null || part.isEmpty()) {
            return;
        }
        if (builder.length() > 0) {
            builder.append(' ');
        }
        builder.append(part);
    }

    public static boolean containsDigitRun(String text, int minLength) {
        int run = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                run++;
                if (run >= minLength) {
                    return true;
                }
            } else {
                run = 0;
            }
        }
        return false;
    }

    /** 正文是否像验证码消息（含验证码关键词 + 4 位以上数字） */
    public static boolean looksLikeCodeMessage(String text) {
        if (!containsDigitRun(text, 4)) {
            return false;
        }
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        return text.contains("验证码") || text.contains("驗證碼") || lower.contains("code");
    }

    /** 通知里的正文是否能在系统短信库里找到（说明是普通短信，交给 SMS 通道） */
    public static boolean isKnownSmsBody(Context context, String body) {
        String probe = body;
        // 通知可能从正文开头或结尾截断（小米以"…"开头），头尾省略号都要去掉
        while (probe.startsWith("…") || probe.startsWith("...")) {
            probe = probe.substring(probe.startsWith("...") ? 3 : 1);
        }
        while (probe.endsWith("…") || probe.endsWith("...")) {
            probe = probe.substring(0, probe.length() - (probe.endsWith("...") ? 3 : 1));
        }
        probe = probe.trim();
        if (probe.length() < 6) {
            return false;
        }
        Cursor cursor = null;
        try {
            long cutoff = System.currentTimeMillis() - 5 * 60 * 1000L;
            cursor = context.getContentResolver().query(
                    Telephony.Sms.CONTENT_URI,
                    new String[]{Telephony.Sms.BODY},
                    Telephony.Sms.DATE + " > ?",
                    new String[]{String.valueOf(cutoff)},
                    Telephony.Sms.DATE + " DESC LIMIT 10");
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String dbBody = cursor.getString(0);
                    if (TextUtils.isEmpty(dbBody)) {
                        continue;
                    }
                    if (dbBody.contains(probe) || probe.contains(dbBody)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return false;
    }

    /** 从 OPPO 的通知 tag 里解析会话 id（形如 com.android.mms:sms::328） */
    public static int parseConversationId(String tag) {
        if (tag == null) {
            return -1;
        }
        int idx = tag.lastIndexOf(':');
        if (idx < 0 || idx + 1 >= tag.length()) {
            return -1;
        }
        try {
            return Integer.parseInt(tag.substring(idx + 1).trim());
        } catch (Throwable t) {
            return -1;
        }
    }

    public static Context currentApplicationContext() {
        try {
            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Object app = activityThreadClass.getDeclaredMethod("currentApplication").invoke(null);
            return app instanceof Context ? (Context) app : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** subId 及其来源，便于确认是通知里带的还是兜底默认卡 */
    public static final class SubInfo {
        public final int subId;
        public final String source;

        SubInfo(int subId, String source) {
            this.subId = subId;
            this.source = source;
        }
    }

    public static SubInfo resolveSubInfo(android.os.Bundle extras) {
        if (extras != null) {
            String[] keys = {"sub_id", "subscription", "android.subId", "subId",
                    "subscription_id", "android.telephony.extra.SUBSCRIPTION_INDEX"};
            for (String key : keys) {
                if (extras.containsKey(key)) {
                    try {
                        int value = extras.getInt(key, -1);
                        if (value >= 0) {
                            return new SubInfo(value, "extras:" + key);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        try {
            int value = android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId();
            return new SubInfo(value, "default-sms");
        } catch (Throwable ignored) {
            return new SubInfo(-1, "none");
        }
    }

    /** 从通知 extras 或默认短信订阅推断 subId；失败返回 -1 */
    public static int resolveSubId(android.os.Bundle extras) {
        if (extras != null) {
            String[] keys = {"sub_id", "subscription", "android.subId", "subId",
                    "subscription_id", "android.telephony.extra.SUBSCRIPTION_INDEX"};
            for (String key : keys) {
                if (extras.containsKey(key)) {
                    try {
                        int value = extras.getInt(key, -1);
                        if (value >= 0) {
                            return value;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        try {
            return android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** subId -> 卡槽序号（0 开始）；失败返回 -1 */
    public static int slotOf(int subId) {
        if (subId < 0) {
            return -1;
        }
        try {
            return android.telephony.SubscriptionManager.getSlotIndex(subId);
        } catch (Throwable ignored) {
            return -1;
        }
    }
}
