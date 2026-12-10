package com.linflame.xposedsmscode.core.util;

import com.linflame.xposedsmscode.core.log.XLog;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.common.constant.NotificationConst;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;

public class NotificationUtils {

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    /** 同一验证码的通知去重窗口：防止双通道/重放让手表端收到两条推送。 */
    private static final long POST_DEDUP_WINDOW_MS = 15_000L;
    private static final java.util.Map<String, Long> RECENT_POSTS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private NotificationUtils() {
    }

    /**
     * 该验证码在去重窗口内是否还没发过通知。
     *
     * <p>小米运动/手表通过 NotificationListenerService 镜像通知，每一次
     * {@code notify()} 都可能变成一条手表推送；同一验证码被处理两次
     * （双通道、重放、代理重试）就会出现"通知栏只有一条、手表两条"。</p>
     */
    public static boolean shouldPostCode(String code) {
        if (code == null || code.isEmpty()) return true;
        long now = System.currentTimeMillis();
        Long last = RECENT_POSTS.get(code);
        if (last != null && now - last < POST_DEDUP_WINDOW_MS) {
            XLog.d("Skip duplicated code notification for %s", code);
            return false;
        }
        RECENT_POSTS.put(code, now);
        if (RECENT_POSTS.size() > 32) {
            RECENT_POSTS.entrySet().removeIf(e -> now - e.getValue() > POST_DEDUP_WINDOW_MS);
        }
        return true;
    }

    /** Render the adaptive launcher icon without relying on BitmapFactory for vectors. */
    public static android.graphics.Bitmap createLargeIcon(Context context) {
        android.graphics.drawable.Drawable drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher);
        if (drawable == null) return null;
        int size = Math.max(1, Math.round(48 * context.getResources().getDisplayMetrics().density));
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        drawable.setBounds(0, 0, size, size);
        drawable.draw(new android.graphics.Canvas(bitmap));
        return bitmap;
    }
    @RequiresApi(api = Build.VERSION_CODES.O)
    public static void createNotificationChannel(Context context, String channelId,
                                          String channelName, int importance) {
        NotificationChannel channel = new NotificationChannel(channelId, channelName, importance);
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }

    /**
     * 确保验证码通知渠道已创建。渠道归属于调用方所在的包：
     * 电话进程创建的是 com.android.phone 的渠道，模块 App 创建的是自己的渠道。
     */
    public static void ensureCodeNotificationChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        try {
            createNotificationChannel(context,
                    NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION,
                    context.getString(R.string.channel_name_smscode_notification),
                    NotificationManager.IMPORTANCE_HIGH);
        } catch (Throwable t) {
            XLog.w("Create notification channel failed: %s", t.getMessage());
        }
    }

    /**
     * 由模块 App 自己发出验证码通知。
     *
     * @return 是否成功发出（无通知权限或异常时为 false）
     */
    public static boolean notifyCode(Context context, String title, String content,
                                     String code, int notificationId, long autoCancelMs) {
        if (context == null) {
            return false;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            XLog.w("POST_NOTIFICATIONS is not granted, skip app notification");
            return false;
        }

        if (!shouldPostCode(code)) {
            return true;
        }

        ensureCodeNotificationChannel(context);

        Intent copyCodeIntent = CopyCodeReceiver.createIntent(code);
        copyCodeIntent.setPackage(context.getPackageName());
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent =
                PendingIntent.getBroadcast(context, notificationId, copyCodeIntent, pendingFlags);

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION)
                        .setWhen(System.currentTimeMillis())
                        .setContentTitle(title)
                        .setContentText(content)
                        .setContentIntent(contentIntent)
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(true)
                        .setSmallIcon(R.drawable.ic_notification_small)
                        .setGroup(NotificationConst.GROUP_KEY_SMSCODE_NOTIFICATION)
                        .setColor(ContextCompat.getColor(context, R.color.brand_accent));
        try {
            builder.setLargeIcon(
                    createLargeIcon(context));
        } catch (Throwable ignored) {
        }

        if (autoCancelMs > 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // 系统负责定时移除，进程被杀也不受影响
                builder.setTimeoutAfter(autoCancelMs);
            } else {
                MAIN_HANDLER.postDelayed(() -> manager.cancel(notificationId), autoCancelMs);
            }
        }

        try {
            Notification notification = builder.build();
            manager.notify(notificationId, notification);
            XLog.d("Code notification posted by the module app");
            return true;
        } catch (Throwable t) {
            XLog.e("Failed to post code notification from app", t);
            return false;
        }
    }
}
