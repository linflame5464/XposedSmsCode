package com.linflame.xposedsmscode.core.util;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.core.constant.NotificationConst;

/** Runtime permission, app-wide switch and channel are independent checks. */
public enum AppNotificationAccess {
    READY, NEEDS_PERMISSION, APP_DISABLED, CHANNEL_DISABLED, UNAVAILABLE;

    public static boolean hasRuntimePermission(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        == PackageManager.PERMISSION_GRANTED;
    }

    public static AppNotificationAccess read(Context context) {
        try {
            if (!hasRuntimePermission(context)) return NEEDS_PERMISSION;
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return UNAVAILABLE;
            NotificationChannel channel = manager.getNotificationChannel(NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION);
            return resolve(manager.areNotificationsEnabled(), channel == null ? null : channel.getImportance());
        } catch (RuntimeException unavailable) {
            return UNAVAILABLE;
        }
    }

    static AppNotificationAccess resolve(boolean enabled, Integer importance) {
        if (!enabled) return APP_DISABLED;
        if (importance == null || importance < NotificationManager.IMPORTANCE_NONE) return UNAVAILABLE;
        return importance == NotificationManager.IMPORTANCE_NONE ? CHANNEL_DISABLED : READY;
    }
}
