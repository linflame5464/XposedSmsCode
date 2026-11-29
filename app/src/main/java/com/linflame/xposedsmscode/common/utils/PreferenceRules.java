package com.linflame.xposedsmscode.common.utils;

import android.content.SharedPreferences;

/**
 * 各开关互相独立：短信通道和服务号通道是两条链路，
 * 拦截、标记已读、删除可以同时开启（执行顺序：先已读，最后删除）。
 */
public final class PreferenceRules {
    private PreferenceRules() {}

    public static void setBoolean(SharedPreferences prefs, String key, boolean value) {
        prefs.edit().putBoolean(key, value).apply();
    }
}