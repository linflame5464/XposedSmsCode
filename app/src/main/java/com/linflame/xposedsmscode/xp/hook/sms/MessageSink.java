package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;

import com.linflame.xposedsmscode.core.log.SmsTrace;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.SmsTrace.Step;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.AutoInputAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.CopyToClipboardAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.KillMeAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.NotifyAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.OperateSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.RecordSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.ToastAction;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 验证码识别之后的所有“副作用”（复制、通知、记录、自动输入、删除、清理）。
 *
 * <p>只向主线程或线程池提交任务，不在投递线程等待通知、记录等任务完成。</p>
 */
public final class MessageSink {

    private MessageSink() {
    }

    static boolean dispatch(Context pluginContext, Context phoneContext, SmsMsg smsMsg,
                                SharedPreferences sp, ScheduledThreadPoolExecutor executor,
                                Handler uiHandler, boolean inboxEligible, SmsTrace trace) {
        if (smsMsg == null || executor.isShutdown() || executor.getQueue().size() >= 128) return false;
        if (XSPUtils.copyToClipboardEnabled(sp)) {
            if (!uiHandler.post(new CopyToClipboardAction(pluginContext, phoneContext, smsMsg, sp)
                    .traced(trace, Step.COPY))) {
                trace.mark(Step.COPY, Result.FAILED);
                return false;
            }
        } else trace.mark(Step.COPY, Result.DISABLED);
        if (XSPUtils.shouldShowToast(sp) && !uiHandler.post(
                new ToastAction(pluginContext, phoneContext, smsMsg, sp).traced(trace, Step.TOAST))) {
            trace.mark(Step.TOAST, Result.FAILED);
            return false;
        }
        if (XSPUtils.showCodeNotification(sp)) {
            executor.execute(new NotifyAction(pluginContext, phoneContext, smsMsg, sp).traced(trace, Step.NOTIFY));
        } else trace.mark(Step.NOTIFY, Result.DISABLED);
        if (XSPUtils.recordSmsCodeEnabled(sp)) {
            executor.execute(new RecordSmsAction(pluginContext, phoneContext, smsMsg, sp).traced(trace, Step.RECORD));
        } else trace.mark(Step.RECORD, Result.DISABLED);
        if (XSPUtils.autoInputCodeEnabled(sp)) {
            long delay = Math.round(XSPUtils.getAutoInputCodeDelay(sp) * 1000.0);
            executor.schedule(new AutoInputAction(pluginContext, phoneContext, smsMsg, sp)
                    .traced(trace, Step.INPUT), delay, TimeUnit.MILLISECONDS);
        } else trace.mark(Step.INPUT, Result.DISABLED);
        if (inboxEligible && !XSPUtils.blockSmsEnabled(sp)
                && (XSPUtils.markAsReadEnabled(sp) || XSPUtils.deleteSmsEnabled(sp))) {
            executor.schedule(new OperateSmsAction(pluginContext, phoneContext, smsMsg, sp)
                    .traced(trace, Step.INBOX), 3, TimeUnit.SECONDS);
        }
        if (XSPUtils.killMeEnabled(sp) && !XSPUtils.notifyFromApp(sp)) {
            executor.schedule(new KillMeAction(pluginContext, phoneContext, null, sp)
                    .traced(trace, Step.CLEANUP), 4, TimeUnit.SECONDS);
        }
        return true;
    }
}
