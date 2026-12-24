package com.linflame.xposedsmscode.core.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.constant.NotificationConst;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;

public final class NotificationUtils {

    private NotificationUtils() {
    }

    /** Render the adaptive launcher icon without relying on BitmapFactory for vectors. */
    private static android.graphics.Bitmap createLargeIcon(Context context) {
        android.graphics.drawable.Drawable drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher);
        if (drawable == null) return null;
        int size = Math.max(1, Math.round(48 * context.getResources().getDisplayMetrics().density));
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        drawable.setBounds(0, 0, size, size);
        drawable.draw(new android.graphics.Canvas(bitmap));
        return bitmap;
    }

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
        if (context == null) return;
        try {
            createNotificationChannel(context,
                    NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION,
                    context.getString(R.string.channel_name_smscode_notification),
                    NotificationManager.IMPORTANCE_HIGH);
        } catch (Throwable t) {
            XLog.w("Create notification channel failed (%s)", t.getClass().getSimpleName());
        }
    }

    /**
     * 由模块 App 自己发出验证码通知。
     *
     * @return 是否成功发出（无通知权限或异常时为 false）
     */
    public static boolean notifyCode(Context context, String title, String content,
                                     String code, int notificationId, long autoCancelMs) {
        if (context == null) return false;
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            XLog.w("POST_NOTIFICATIONS is not granted, skip app notification");
            return false;
        }
        ensureCodeNotificationChannel(context);
        return postCode(context, context, title, content, code,
                new CodeNotificationSpec(notificationId, autoCancelMs));
    }

    /** 两条发送路径共享系统超时和点击规则。owner 决定通知归属，资源可来自模块包。 */
    @SuppressLint("MissingPermission") // App 入口已检查权限；电话进程使用自身的通知渠道。
    public static boolean postCode(Context owner, Context resources, String title, String content,
                                   String code, CodeNotificationSpec spec) {
        if (owner == null || code == null || code.isEmpty()) return false;
        NotificationManager manager = owner.getSystemService(NotificationManager.class);
        if (manager == null) return false;

        try {
            boolean hasResources = resources != null
                    && BuildConfig.APPLICATION_ID.equals(resources.getPackageName());
            NotificationCompat.Builder builder = new NotificationCompat.Builder(
                    hasResources ? resources : owner, NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION)
                    .setWhen(System.currentTimeMillis())
                    .setContentTitle(title)
                    .setContentText(content)
                    .setContentIntent(CopyCodeReceiver.pendingIntent(owner, spec, code))
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setSmallIcon(hasResources ? R.drawable.ic_notification_small : android.R.drawable.sym_action_chat)
                    .setGroup(NotificationConst.GROUP_KEY_SMSCODE_NOTIFICATION);
            if (hasResources) {
                try {
                    builder.setColor(ContextCompat.getColor(resources, R.color.brand_accent))
                            .setLargeIcon(createLargeIcon(resources));
                } catch (RuntimeException ignored) {
                    // 可选配色和大图标失败时仍可发布文本通知。
                }
            }
            if (spec.timeoutMs > 0) builder.setTimeoutAfter(spec.timeoutMs);
            manager.notify(spec.tag, spec.id, builder.build());
            return true;
        } catch (Throwable t) {
            XLog.e("Failed to post notification (%s)", t.getClass().getSimpleName());
            return false;
        }
    }
}
