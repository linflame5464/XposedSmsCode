package com.linflame.xposedsmscode.xp.hook.code.action;

import android.content.Context;
import android.os.Bundle;

import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import java.util.concurrent.Callable;

import android.content.SharedPreferences;

/**
 * Action + Callable
 */
public abstract class CallableAction implements Action<Bundle>, Callable<Bundle> {

    protected Context mPluginContext;
    protected Context mPhoneContext;
    protected SmsMsg mSmsMsg;
    protected SharedPreferences xsp;

    public CallableAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        mSmsMsg = smsMsg;
        this.xsp = xsp;
    }

    @Override
    public Bundle call() {
        try {
            return action();
        } catch (Throwable t) {
            XLog.e("Error in CallableAction#call()", t);
            return null;
        }
    }
}
