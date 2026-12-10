package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.AutoInputAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.CancelNotifyAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.CopyToClipboardAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.KillMeAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.NotifyAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.OperateSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.RecordSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.ToastAction;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 验证码识别之后的所有“副作用”（复制、通知、记录、自动输入、删除、清理）。
 *
 * <p>全部在后台线程池执行，逐个 Action 自己兜异常；这里再包一层，
 * 保证某个 Action 失败不会回溯到短信投递线程。</p>
 */
public final class MessageSink {

    private MessageSink() {
    }

    public static void dispatch(Context pluginContext, Context phoneContext, SmsMsg smsMsg,
                                SharedPreferences sp, ScheduledExecutorService executor,
                                Handler uiHandler) {
        if (smsMsg == null || executor == null) return;
        try {
            uiHandler.post(new CopyToClipboardAction(pluginContext, phoneContext, smsMsg, sp));
            uiHandler.post(new ToastAction(pluginContext, phoneContext, smsMsg, sp));

            if (XSPUtils.autoInputCodeEnabled(sp)) {
                AutoInputAction autoInputAction =
                        new AutoInputAction(pluginContext, phoneContext, smsMsg, sp);
                long autoInputDelay = Math.round(XSPUtils.getAutoInputCodeDelay(sp) * 1000.0);
                executor.schedule(autoInputAction, autoInputDelay, TimeUnit.MILLISECONDS);
            }

            NotifyAction notifyAction = new NotifyAction(pluginContext, phoneContext, smsMsg, sp);
            ScheduledFuture<Bundle> notificationFuture =
                    executor.schedule(notifyAction, 0, TimeUnit.MILLISECONDS);

            RecordSmsAction recordSmsAction =
                    new RecordSmsAction(pluginContext, phoneContext, smsMsg, sp);
            executor.schedule(recordSmsAction, 0, TimeUnit.MILLISECONDS);

            OperateSmsAction operateSmsAction =
                    new OperateSmsAction(pluginContext, phoneContext, smsMsg, sp);
            executor.schedule(operateSmsAction, 3000, TimeUnit.MILLISECONDS);

            KillMeAction killMeAction = new KillMeAction(pluginContext, phoneContext, smsMsg, sp);
            executor.schedule(killMeAction, 4000, TimeUnit.MILLISECONDS);

            scheduleNotificationCancel(pluginContext, phoneContext, smsMsg, sp, executor,
                    notificationFuture);
        } catch (Throwable t) {
            XLog.e("MessageSink dispatch failed (message already handled)", t);
        }
    }

    private static void scheduleNotificationCancel(Context pluginContext, Context phoneContext,
                                                   SmsMsg smsMsg, SharedPreferences sp,
                                                   ScheduledExecutorService executor,
                                                   ScheduledFuture<Bundle> notificationFuture) {
        try {
            Bundle bundle = notificationFuture.get();
            if (bundle != null && bundle.containsKey(NotifyAction.NOTIFY_RETENTION_TIME)) {
                long delay = bundle.getLong(NotifyAction.NOTIFY_RETENTION_TIME, 0L);
                int notificationId = bundle.getInt(NotifyAction.NOTIFY_ID, 0);
                CancelNotifyAction cancelNotifyAction =
                        new CancelNotifyAction(pluginContext, phoneContext, smsMsg, sp);
                cancelNotifyAction.setNotificationId(notificationId);
                executor.schedule(cancelNotifyAction, delay, TimeUnit.MILLISECONDS);
            }
        } catch (Throwable t) {
            XLog.e("Error in notification future get()", t);
        }
    }
}
