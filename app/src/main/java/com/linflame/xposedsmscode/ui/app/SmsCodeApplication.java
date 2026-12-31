package com.linflame.xposedsmscode.ui.app;

import android.app.ActivityManager;
import android.app.Application;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.util.NotificationUtils;
import com.linflame.xposedsmscode.core.prefs.PrefDefaults;
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils;
import com.linflame.xposedsmscode.core.system.SystemAppModule;
import com.linflame.xposedsmscode.feature.backup.WebDavSyncScheduler;
import com.linflame.xposedsmscode.feature.record.RecordCleaner;
import com.linflame.xposedsmscode.ui.record.CodeRecordRestoreManager;
import com.linflame.xposedsmscode.ui.navigation.BackGestureSettings;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SmsCodeApplication extends Application {
    private boolean isRestartProcess() {
        String restart = getPackageName() + ":restart";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return restart.equals(getProcessName());
        }
        ActivityManager manager = getSystemService(ActivityManager.class);
        if (manager == null) return false;
        java.util.List<ActivityManager.RunningAppProcessInfo> processes = manager.getRunningAppProcesses();
        if (processes == null) return false;
        int pid = android.os.Process.myPid();
        for (ActivityManager.RunningAppProcessInfo process : processes) {
            if (process.pid == pid) return restart.equals(process.processName);
        }
        return false;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (isRestartProcess()) return;
        // 向框架申请缺失的作用域（system / com.android.phone / com.android.mms）
        if (ModulePlatform.supportsIntegration()) {
            com.linflame.xposedsmscode.feature.scope.ScopeRequester.register(this);
        }

        SharedPreferences prefs = getSharedPreferences(PrefConst.PREF_NAME, MODE_PRIVATE);
        BackGestureSettings.INSTANCE.setPredictiveBack(getApplicationInfo(),
                prefs.getBoolean(PrefConst.KEY_ENABLE_PREDICTIVE_BACK, false));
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

        // 清理已经移除的旧设置；底栏模式现在由 pref_bottom_bar_mode 控制。
        prefs.edit()
                .remove("pref_bottom_bar_labels")
                .remove("pref_clipboard_hide_code")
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

        NotificationUtils.ensureCodeNotificationChannel(this);
        // Serial background maintenance also works for a service-only process start.
        // Restore before cleanup; neither file enumeration nor SQLite should delay first draw.
        ExecutorService maintenance = Executors.newSingleThreadExecutor(task -> new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            task.run();
        }, "SmsCode-maintenance"));
        maintenance.execute(() -> {
            if (CodeRecordRestoreManager.getRecordFiles().length > 0) {
                CodeRecordRestoreManager.importToDatabase(this);
            }
        });
        maintenance.execute(() -> RecordCleaner.INSTANCE.cleanupScheduled(this));
        maintenance.execute(() -> WebDavSyncScheduler.INSTANCE.schedule(this, false));
        if (ModulePlatform.supportsIntegration()) {
            maintenance.execute(() -> SystemAppModule.INSTANCE.syncAfterUpdate(this));
        }
        maintenance.shutdown();
        PrefSyncUtils.broadcastPreferences(this);
    }
}
