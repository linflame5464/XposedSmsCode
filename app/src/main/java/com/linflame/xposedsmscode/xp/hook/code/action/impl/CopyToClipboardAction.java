package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.Context;

import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.util.ClipboardUtils;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

import android.content.SharedPreferences;

/**
 * 将验证码复制到剪切板
 */
public class CopyToClipboardAction extends RunnableAction {

    public CopyToClipboardAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.copyToClipboardEnabled(current)) return Result.DISABLED;
        Context targetContext = (mPhoneContext != null) ? mPhoneContext : mPluginContext;
        if (targetContext == null || mSmsMsg == null) return Result.UNAVAILABLE;
        return ClipboardUtils.copyToClipboard(targetContext, mSmsMsg.getSmsCode())
                ? Result.COPIED : Result.UNAVAILABLE;
    }
}
