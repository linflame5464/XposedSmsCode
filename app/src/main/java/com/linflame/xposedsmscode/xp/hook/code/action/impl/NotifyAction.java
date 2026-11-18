package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.common.constant.NotificationConst;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;
import com.linflame.xposedsmscode.xp.hook.code.action.CallableAction;

import android.content.SharedPreferences;

/**
 * 显示验证码通知
 */
public class NotifyAction extends CallableAction {

    public static final String NOTIFY_RETENTION_TIME = "notify_retention_time";
    public static final String NOTIFY_ID = "notify_id";

    public NotifyAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    public Bundle action() {
        if (!XSPUtils.showCodeNotification(xsp)) {
            return null;
        }
        // 交给模块 App 发通知（App 侧负责权限、渠道与自动清除）；
        // 失败时回退到电话进程自己发，保证通知不丢。
        if (XSPUtils.notifyFromApp(xsp) && notifyFromApp(mSmsMsg)) {
            return null;
        }
        return showCodeNotification(mSmsMsg);
    }

    private boolean notifyFromApp(SmsMsg smsMsg) {
        if (mPhoneContext == null) {
            return false;
        }
        String smsCode = smsMsg.getSmsCode();
        try {
            Bundle data = new Bundle();
            data.putString("title", buildTitle(smsMsg));
            data.putString("content", buildContent(smsCode));
            data.putString("code", smsCode);
            data.putInt("id", smsMsg.hashCode());
            long retentionMs = XSPUtils.autoCancelCodeNotification(xsp)
                    ? XSPUtils.getNotificationRetentionTime(xsp) * 1000L : 0L;
            data.putLong("retention", retentionMs);

            Bundle result = mPhoneContext.getContentResolver()
                    .call(DBProvider.AUTHORITY_URI, "notify_code", null, data);
            if (result != null && result.getBoolean("success", false)) {
                XLog.d("Code notification delegated to module app");
                return true;
            }
        } catch (Throwable t) {
            XLog.w("Delegate code notification to app failed: %s", t.getMessage());
        }
        return false;
    }

    private String buildTitle(SmsMsg smsMsg) {
        String company = smsMsg.getCompany();
        return TextUtils.isEmpty(company) ? smsMsg.getSender() : company;
    }

    private String buildContent(String smsCode) {
        if (mPluginContext != null) {
            try {
                return mPluginContext.getString(R.string.code_notification_content, smsCode);
            } catch (Throwable ignored) {
            }
        }
        return "验证码：" + smsCode;
    }

    @SuppressLint({"UnspecifiedImmutableFlag", "NotificationPermission"})
    private Bundle showCodeNotification(SmsMsg smsMsg) {
        NotificationManager manager = (NotificationManager) mPhoneContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return null;
        }

        String smsCode = smsMsg.getSmsCode();
        // 同一验证码短时间内只发一次：小米运动靠通知监听镜像到手表，
        // 多一次 notify 就可能多一条手表推送。
        if (!com.linflame.xposedsmscode.common.utils.NotificationUtils.shouldPostCode(smsCode)) {
            return null;
        }
        String title = buildTitle(smsMsg);
        String content = buildContent(smsCode);

        int notificationId = smsMsg.hashCode();

        Intent copyCodeIntent = CopyCodeReceiver.createIntent(smsCode);
        final PendingIntent contentIntent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            contentIntent = PendingIntent.getBroadcast(mPhoneContext, 0,
                    copyCodeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            contentIntent = PendingIntent.getBroadcast(mPhoneContext, 0,
                    copyCodeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        } else {
            contentIntent = PendingIntent.getBroadcast(mPhoneContext,
                    0, copyCodeIntent, PendingIntent.FLAG_UPDATE_CURRENT);
        }

        try {
            Context notifContext = (mPluginContext != null) ? mPluginContext : mPhoneContext;
            NotificationCompat.Builder builder = new NotificationCompat.Builder(notifContext, NotificationConst.CHANNEL_ID_SMSCODE_NOTIFICATION)
                    .setWhen(System.currentTimeMillis())
                    .setContentTitle(title)
                    .setContentText(content)
                    .setContentIntent(contentIntent)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setGroup(NotificationConst.GROUP_KEY_SMSCODE_NOTIFICATION);

            if (mPluginContext != null) {
                try {
                    builder.setSmallIcon(R.drawable.ic_notification_small)
                            .setLargeIcon(com.linflame.xposedsmscode.common.utils.NotificationUtils.createLargeIcon(mPluginContext))
                            .setColor(ContextCompat.getColor(mPluginContext, R.color.brand_accent));
                } catch (Throwable ignored) {}
            } else {
                builder.setSmallIcon(android.R.drawable.sym_action_chat);
            }

            manager.notify(notificationId, builder.build());
            XLog.d("Show notification succeed");
        } catch (Throwable t) {
            XLog.e("Failed to show notification", t);
        }

        if (XSPUtils.autoCancelCodeNotification(xsp)) {
            long retentionTime = XSPUtils.getNotificationRetentionTime(xsp) * 1000L;
            Bundle bundle = new Bundle();
            bundle.putLong(NOTIFY_RETENTION_TIME, retentionTime);
            bundle.putInt(NOTIFY_ID, notificationId);
            return bundle;
        }
        return null;
    }
}
