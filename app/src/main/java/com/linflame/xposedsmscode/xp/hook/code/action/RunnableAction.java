package com.linflame.xposedsmscode.xp.hook.code.action;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

/**
 * 在后台线程执行的副作用任务：失败只记日志，绝不影响短信投递。
 */
public abstract class RunnableAction implements Runnable {

    protected final Context mPluginContext;
    protected final Context mPhoneContext;
    protected final SmsMsg mSmsMsg;
    protected final SharedPreferences xsp;

    public RunnableAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg,
                          SharedPreferences xsp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        mSmsMsg = smsMsg;
        this.xsp = xsp;
    }

    public abstract Bundle action();

    @Override
    public void run() {
        try {
            action();
        } catch (Throwable t) {
            XLog.e("Error in action %s", getClass().getSimpleName(), t);
        }
    }
}
