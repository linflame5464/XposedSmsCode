package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.Context;
import android.widget.Toast;

import com.linflame.xposedsmscode.R;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

import android.content.SharedPreferences;

/**
 * 显示验证码Toast
 */
public class ToastAction extends RunnableAction {

    public ToastAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.shouldShowToast(current)) return Result.DISABLED;
        String text;
        if (mPluginContext != null) {
            try {
                text = mPluginContext.getString(R.string.current_sms_code, mSmsMsg.getSmsCode());
            } catch (Throwable t) {
                text = "当前验证码：" + mSmsMsg.getSmsCode();
            }
        } else {
            text = "当前验证码：" + mSmsMsg.getSmsCode();
        }
        Context target = (mPhoneContext != null) ? mPhoneContext : mPluginContext;
        if (target == null) return Result.UNAVAILABLE;
        Toast.makeText(target, text, Toast.LENGTH_LONG).show();
        return Result.REQUESTED;
    }
}
