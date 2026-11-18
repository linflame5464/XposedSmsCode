package com.linflame.xposedsmscode.common.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.text.TextUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;

/**
 * 按「卡」而不是「卡槽」保存 SIM 配置。
 *
 * <p>卡槽会变（换槽、换卡），但号码跟着卡走。这里以 ICCID 作为卡的稳定身份，
 * 把用户设置的号码/备注存成 {@code iccId -> {prefix, number, remark}}：
 * 记录写入时按当前卡的 ICCID 取号码，换槽后不会再串号；显示时按记录里已存的
 * 号码反查备注，老记录也不会被重新归类。</p>
 */
public final class SimCardConfigStore {

    private static final String KEY_CONFIGS = "pref_sim_card_configs";

    private SimCardConfigStore() {
    }

    /**
     * 一张卡的配置。
     */
    public static final class Config {
        public final String prefix;
        public final String number;
        public final String remark;

        Config(String prefix, String number, String remark) {
            this.prefix = prefix == null ? "" : prefix;
            this.number = number == null ? "" : number;
            this.remark = remark == null ? "" : remark;
        }

        public String fullNumber() {
            if (number.isEmpty()) return "";
            return prefix + number;
        }

        public boolean hasNumber() {
            return !number.isEmpty();
        }
    }

    // ------------------------------------------------------------------
    // 读取系统里的卡身份
    // ------------------------------------------------------------------

    /**
     * 取某卡槽当前那张卡的 ICCID；取不到返回 null。
     */
    public static String iccIdForSlot(Context context, int slot) {
        if (context == null || slot < 0) return null;
        try {
            SubscriptionManager sm = (SubscriptionManager)
                    context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
            if (sm == null) return null;
            SubscriptionInfo info = sm.getActiveSubscriptionInfoForSimSlotIndex(slot);
            return info == null ? null : emptyToNull(info.getIccId());
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 取某个 subId 对应卡的 ICCID；取不到返回 null。
     */
    public static String iccIdForSubId(Context context, int subId) {
        if (context == null || subId < 0) return null;
        try {
            SubscriptionManager sm = (SubscriptionManager)
                    context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
            if (sm == null) return null;
            SubscriptionInfo info = sm.getActiveSubscriptionInfo(subId);
            return info == null ? null : emptyToNull(info.getIccId());
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // 配置读写
    // ------------------------------------------------------------------

    /**
     * 按 ICCID 取配置；没有返回 null。
     */
    public static Config configForIccId(SharedPreferences prefs, String iccId) {
        if (prefs == null || TextUtils.isEmpty(iccId)) return null;
        JSONObject all = readAll(prefs);
        JSONObject item = all.optJSONObject(iccId);
        if (item == null) return null;
        return new Config(
                item.optString("prefix", ""),
                item.optString("number", ""),
                item.optString("remark", "")
        );
    }

    /**
     * 按完整号码反查备注：用于显示历史记录（记录里存的是号码快照）。
     */
    public static String remarkForNumber(SharedPreferences prefs, String fullNumber) {
        if (prefs == null || TextUtils.isEmpty(fullNumber)) return "";
        String target = normalize(fullNumber);
        if (target.isEmpty()) return "";
        JSONObject all = readAll(prefs);
        Iterator<String> keys = all.keys();
        while (keys.hasNext()) {
            JSONObject item = all.optJSONObject(keys.next());
            if (item == null) continue;
            String candidate = normalize(
                    item.optString("prefix", "") + item.optString("number", ""));
            if (!candidate.isEmpty() && candidate.equals(target)) {
                return item.optString("remark", "");
            }
        }
        return "";
    }

    /**
     * 保存某张卡的配置（按 ICCID）。
     */
    public static void saveForIccId(SharedPreferences prefs, String iccId,
                                    String prefix, String number, String remark) {
        if (prefs == null || TextUtils.isEmpty(iccId)) return;
        JSONObject all = readAll(prefs);
        try {
            JSONObject item = new JSONObject();
            item.put("prefix", prefix == null ? "" : prefix);
            item.put("number", number == null ? "" : number);
            item.put("remark", remark == null ? "" : remark);
            all.put(iccId, item);
            prefs.edit().putString(KEY_CONFIGS, all.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    /**
     * 按卡槽保存：自动解析该槽当前卡的 ICCID 后落库。
     * 拿不到 ICCID 时不做任何事（调用方仍可按槽保存，保持旧行为）。
     */
    public static void saveForSlot(Context context, SharedPreferences prefs, int slot,
                                   String prefix, String number, String remark) {
        String iccId = iccIdForSlot(context, slot);
        if (TextUtils.isEmpty(iccId)) return;
        saveForIccId(prefs, iccId, prefix, number, remark);
    }

    private static JSONObject readAll(SharedPreferences prefs) {
        String raw = prefs.getString(KEY_CONFIGS, "");
        if (TextUtils.isEmpty(raw)) return new JSONObject();
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static String emptyToNull(String value) {
        return TextUtils.isEmpty(value) ? null : value;
    }

    private static String normalize(String value) {
        if (TextUtils.isEmpty(value)) return "";
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
        }
        return sb.toString();
    }
}
