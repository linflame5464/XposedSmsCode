package com.linflame.xposedsmscode.ui.app;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.common.utils.NotificationUtils;
import com.linflame.xposedsmscode.common.utils.PrefDefaults;
import com.linflame.xposedsmscode.common.utils.PreferenceRules;
import com.linflame.xposedsmscode.common.utils.PrefSyncUtils;
import com.linflame.xposedsmscode.common.utils.PredictiveBack;
import com.linflame.xposedsmscode.common.utils.SystemAppModule;
import com.linflame.xposedsmscode.feature.backup.WebDavSyncScheduler;
import com.linflame.xposedsmscode.feature.record.RecordCleaner;
import com.linflame.xposedsmscode.ui.record.CodeRecordRestoreManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SmsCodeApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        SharedPreferences prefs = getSharedPreferences(PrefConst.PREF_NAME, MODE_PRIVATE);
        // 旧版用 AppCompat 的 ui_night_mode 控制深色；迁移到与 KernelSU 一致的 color mode。
        if (!prefs.contains(PrefConst.KEY_THEME_MODE)) {
            int legacy = prefs.getInt("ui_night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
            int migrated = legacy == AppCompatDelegate.MODE_NIGHT_NO ? 1
                    : legacy == AppCompatDelegate.MODE_NIGHT_YES ? 2 : 0;
            prefs.edit().putInt(PrefConst.KEY_THEME_MODE, migrated).apply();
        }
        int themeMode = prefs.getInt(PrefConst.KEY_THEME_MODE, 0);
        AppCompatDelegate.setDefaultNightMode(
                themeMode == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                        : (themeMode == 2 || themeMode == 5 || themeMode == 6)
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        DynamicColors.applyToActivitiesIfAvailable(this);

        // 三态底栏已在 2.3 的 KernelSU 界面中移除，清理遗留的旧配置键。
        prefs.edit()
                .remove("pref_bottom_bar_mode")
                .remove("pref_bottom_bar_labels")
                .apply();

        SharedPreferences.Editor defaults = prefs.edit();
        Bundle values = PrefDefaults.newBundle();
        for (String key : values.keySet()) {
            if (prefs.contains(key)) continue;
            Object value = values.get(key);
            if (value instanceof Boolean) defaults.putBoolean(key, (Boolean) value);
            else if (value instanceof String) defaults.putString(key, (String) value);
            else if (value instanceof Integer) defaults.putInt(key, (Integer) value);
            else if (value instanceof Float) defaults.putFloat(key, (Float) value);
        }
        defaults.apply();
        PreferenceRules.normalize(prefs);

        // Framework-provided fallback for hooked processes without provider access.
        try {
            getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_WORLD_READABLE);
        } catch (SecurityException ignored) {}

        NotificationUtils.ensureCodeNotificationChannel(this);
        // Recover files written by the current hook when the provider was unavailable.
        if (CodeRecordRestoreManager.getRecordFiles().length > 0) {
            ExecutorService recovery = Executors.newSingleThreadExecutor();
            recovery.execute(() -> CodeRecordRestoreManager.importToDatabase(this));
            recovery.shutdown();
        }
        ExecutorService cleanup = Executors.newSingleThreadExecutor();
        cleanup.execute(() -> RecordCleaner.INSTANCE.cleanupScheduled(this));
        cleanup.shutdown();
        // 应用升级后，若系统固化模块已启用，自动把模块内容刷新到当前版本。
        ExecutorService moduleSync = Executors.newSingleThreadExecutor();
        moduleSync.execute(() -> SystemAppModule.INSTANCE.syncAfterUpdate(this));
        moduleSync.shutdown();
        WebDavSyncScheduler.INSTANCE.schedule(this);
        // 预测性返回手势：Android 14+ 允许在运行时切换，未生效时回退到 manifest 默认值。
        PredictiveBack.INSTANCE.apply(this, prefs.getBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, true));
        PrefSyncUtils.broadcastPreferences(this);
    }
}
