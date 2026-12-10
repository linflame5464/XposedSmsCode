package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.Context;
import android.os.Bundle;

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
    public Bundle action() {
        if (XSPUtils.copyToClipboardEnabled(xsp)) {
            copyToClipboard();
        }
        return null;
    }

    private void copyToClipboard() {
        Context targetContext = (mPhoneContext != null) ? mPhoneContext : mPluginContext;
        if (targetContext != null && mSmsMsg != null) {
            com.linflame.xposedsmscode.core.log.XLog.d("Copying verification code to clipboard");
            ClipboardUtils.copyToClipboard(targetContext, mSmsMsg.getSmsCode());
        } else {
            com.linflame.xposedsmscode.core.log.XLog.e("copyToClipboard skipped: targetContext or mSmsMsg is null");
        }
    }
}
