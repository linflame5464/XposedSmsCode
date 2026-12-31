package com.linflame.xposedsmscode.core.sms;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SubscriptionManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 从 SMS_DELIVER Intent 中提取 SIM 卡路由信息。
 *
 * <p>部分 IMS/HyperOS 的 SMS_DELIVER Intent 只有 messageId/format/pdus，
 * 没有 subscription/slot extra。此时从 InboundSmsHandler 的 mPhone
 * 实例读取 phoneId/subId，再补回 Intent，供后续解析和记录使用。</p>
 */
public final class SmsRoutingUtils {

    public static final int UNKNOWN_SLOT = -1;
    public static final int UNKNOWN_SUB_ID = -1;

    private static final String[] SUB_ID_KEYS = {
            "subscription", "sub_id", "subscription_id", "subscriptionId", "subId"
    };
    private static final String[] SLOT_KEYS = {
            "slot", "simSlot", "sim_slot", "slot_id", "slotId", "phoneId", "simSlotIndex"
    };

    private SmsRoutingUtils() {
    }

    public static int readSubId(Intent intent) {
        return readIntExtra(intent, SUB_ID_KEYS, UNKNOWN_SUB_ID);
    }

    /**
     * 读 MIUI/HyperOS 云短信 {@code ContentValues} 里的 {@code sim_id}，原样返回非负值。
     *
     * <p>⚠️ 这个字段的语义**在各厂商/各通道上并不统一**，不要按名字想当然：</p>
     * <ul>
     *     <li>实机校准结果（见 {@code ModernHookEntry#shouldBlockProviderInsert}）更像
     *     <b>subscriptionId</b>：电信 subId=1 → 卡槽 1，广电 subId=2 → 卡槽 0；</li>
     *     <li>若当成 0 基卡槽下标用会整体错位，所以调用方必须先按 subId 解释，
     *     再通过 {@link #resolveSlot} 反查卡槽；</li>
     *     <li>值可能超出实际卡槽数，调用方需要做范围校验，越界时判为未知。</li>
     * </ul>
     *
     * <p>本次只负责取值与类型兼容（Number / String），不做任何 ±1 换算；
     * 读不到返回 {@code null}。</p>
     */
    public static Integer readSimId(android.content.ContentValues values) {
        int raw = readIntValue(values, new String[]{"sim_id"}, UNKNOWN_SLOT);
        return raw >= 0 ? raw : null;
    }

    /**
     * 从卡槽下标反查 subId（反方向）。读不到返回 {@link #UNKNOWN_SUB_ID}。
     */
    public static int getSubIdForSlot(Context context, int slotIndex) {
        if (context == null || slotIndex < 0) return UNKNOWN_SUB_ID;
        try {
            SubscriptionManager manager = context.getSystemService(SubscriptionManager.class);
            if (manager == null) return UNKNOWN_SUB_ID;
            Method method = SubscriptionManager.class.getMethod("getSubId", int.class);
            Object result = method.invoke(manager, slotIndex);
            if (result instanceof int[]) {
                int[] subIds = (int[]) result;
                if (subIds.length > 0 && subIds[0] >= 0) return subIds[0];
            }
        } catch (Throwable ignored) {
        }
        return UNKNOWN_SUB_ID;
    }

    /**
     * 从 Provider 写入的 ContentValues 里读 subId。
     *
     * <p>云短信没有 Intent，SIM 信息只能从 ContentValues 里读；值可能是
     * Integer 也可能是 String，所以不能直接用 getAsInteger。</p>
     */
    public static int readSubId(android.content.ContentValues values) {
        return readIntValue(values, SUB_ID_KEYS, UNKNOWN_SUB_ID);
    }

    /**
     * 从 ContentValues 里读卡槽下标（slotIndex）。读不到返回 {@link #UNKNOWN_SLOT}。
     */
    public static int readSlot(android.content.ContentValues values) {
        return readIntValue(values, SLOT_KEYS, UNKNOWN_SLOT);
    }

    public static int resolveSlot(Context context, int subId, Intent intent) {
        if (subId >= 0 && context != null) {
            int slot = slotIndex(subId);
            if (slot >= 0) return slot;
        }
        return readIntExtra(intent, SLOT_KEYS, UNKNOWN_SLOT);
    }

    /** API 29 前使用隐藏的静态方法；找不到时保持未知，不用错误卡槽兜底。 */
    public static int slotIndex(int subId) {
        if (subId < 0) return UNKNOWN_SLOT;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return SubscriptionManager.getSlotIndex(subId);
            }
            Method method = SubscriptionManager.class.getMethod("getSlotIndex", int.class);
            if (!java.lang.reflect.Modifier.isStatic(method.getModifiers())) return UNKNOWN_SLOT;
            Object result = method.invoke(null, subId);
            return result instanceof Integer ? (Integer) result : UNKNOWN_SLOT;
        } catch (Throwable ignored) {
            return UNKNOWN_SLOT;
        }
    }

    /**
     * 从 InboundSmsHandler 内部 Phone 对象补全 Intent 的 subscription/slot。
     * 失败时保持原样，不影响短信解析。
     */
    public static void enrichFromHandler(Intent intent, Object inboundSmsHandler) {
        if (intent == null || inboundSmsHandler == null) return;
        int subId = readIntExtra(intent, SUB_ID_KEYS, UNKNOWN_SUB_ID);
        int slot = readIntExtra(intent, SLOT_KEYS, UNKNOWN_SLOT);

        Object phone = getField(inboundSmsHandler, "mPhone");
        if (phone == null) phone = getField(inboundSmsHandler, "mPhoneProxy");
        if (subId < 0) subId = callInt(phone, "getSubId");
        if (slot < 0) slot = callInt(phone, "getPhoneId");
        if (subId < 0) subId = getIntField(inboundSmsHandler, "mSubId");
        if (slot < 0) slot = getIntField(inboundSmsHandler, "mPhoneId");
        if (slot < 0) slot = getIntField(inboundSmsHandler, "mSlotIndex");

        if (subId >= 0 && !intent.hasExtra("subscription")) {
            intent.putExtra("subscription", subId);
        }
        if (slot >= 0 && !intent.hasExtra("slot")) {
            intent.putExtra("slot", slot);
        }
    }

    private static Object getField(Object target, String name) {
        if (target == null) return null;
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (Throwable ignored) {
                clazz = clazz.getSuperclass();
            }
        }
        return null;
    }

    private static int getIntField(Object target, String name) {
        Object value = getField(target, name);
        return value instanceof Number ? ((Number) value).intValue() : UNKNOWN_SLOT;
    }

    private static int callInt(Object target, String methodName) {
        if (target == null) return UNKNOWN_SLOT;
        try {
            Method method = target.getClass().getMethod(methodName);
            Object value = method.invoke(target);
            return value instanceof Number ? ((Number) value).intValue() : UNKNOWN_SLOT;
        } catch (Throwable ignored) {
            return UNKNOWN_SLOT;
        }
    }

    private static int readIntExtra(Intent intent, String[] keys, int fallback) {
        if (intent == null) return fallback;
        Bundle extras = intent.getExtras();
        if (extras == null) return fallback;
        for (String key : keys) {
            Object value = extras.get(key);
            if (value instanceof Number) {
                int parsed = ((Number) value).intValue();
                if (parsed >= 0) return parsed;
            } else if (value instanceof String) {
                try {
                    int parsed = Integer.parseInt(((String) value).trim());
                    if (parsed >= 0) return parsed;
                } catch (Throwable ignored) {
                }
            }
        }
        return fallback;
    }

    /**
     * 从 ContentValues 里按候选 key 读一个非负整数；值可能是 Number 也可能是 String。
     */
    private static int readIntValue(android.content.ContentValues values, String[] keys, int fallback) {
        if (values == null) return fallback;
        for (String key : keys) {
            Object value;
            try {
                value = values.get(key);
            } catch (Throwable ignored) {
                continue;
            }
            if (value instanceof Number) {
                int parsed = ((Number) value).intValue();
                if (parsed >= 0) return parsed;
            } else if (value instanceof String) {
                try {
                    int parsed = Integer.parseInt(((String) value).trim());
                    if (parsed >= 0) return parsed;
                } catch (Throwable ignored) {
                }
            }
        }
        return fallback;
    }
}
