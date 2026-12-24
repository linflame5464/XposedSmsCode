package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;

import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.util.CodeNotificationSpec;
import com.linflame.xposedsmscode.core.util.NotificationUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.CopyCodeReceiver;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

/**
 * 显示验证码通知
 */
public class NotifyAction extends RunnableAction {

    private static final NotificationPostWindow RECENT = new NotificationPostWindow();

    public NotifyAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.showCodeNotification(current)) return Result.DISABLED;
        if (mPhoneContext == null || mSmsMsg == null) return Result.UNAVAILABLE;
        String code = mSmsMsg.getSmsCode();
        if (TextUtils.isEmpty(code)) return Result.SKIPPED;
        String title = buildTitle(mSmsMsg);
        String content = buildContent(code);
        boolean autoCancel = XSPUtils.autoCancelCodeNotification(current);
        CodeNotificationSpec spec = CodeNotificationSpec.create(autoCancel,
                autoCancel ? XSPUtils.getNotificationRetentionTime(current) : 0);

        // 委托之前统一判重，不需要把卡信息发给另一个进程。
        if (!RECENT.reserve(SystemClock.elapsedRealtime(), mSmsMsg.getSubId(), mSmsMsg.getSimSlot(),
                code, spec.tag)) return Result.DUPLICATE;
        boolean posted = false;
        try {
            boolean delegate = XSPUtils.notifyFromApp(current);
            posted = delegate && notifyFromApp(title, content, code, spec);
            if (posted) return Result.APP;
            CopyCodeReceiver.registerMe(mPhoneContext);
            posted = NotificationUtils.postCode(mPhoneContext, mPluginContext, title, content, code, spec);
            if (!posted) return Result.FAILED;
            return delegate ? Result.FALLBACK : Result.PHONE;
        } finally {
            if (!posted) RECENT.release(spec.tag);
        }
    }

    private boolean notifyFromApp(String title, String content, String code, CodeNotificationSpec spec) {
        try {
            Bundle data = new Bundle();
            data.putString("title", title);
            data.putString("content", content);
            data.putString("code", code);
            data.putInt("id", spec.id);
            data.putLong("retention", spec.timeoutMs);

            Bundle result = mPhoneContext.getContentResolver()
                    .call(DBProvider.AUTHORITY_URI, "notify_code", null, data);
            return result != null && result.getBoolean("success", false);
        } catch (Throwable t) {
            XLog.d("Delegate notification failed (%s)", t.getClass().getSimpleName());
            return false;
        }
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
}
