package com.linflame.xposedsmscode.xp.hook.code.action;

import android.content.Context;
import android.content.SharedPreferences;

import com.linflame.xposedsmscode.core.log.SmsTrace;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.SmsTrace.Step;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

/**
 * 异步副作用任务。调度时和实际执行时都必须允许该操作。
 */
public abstract class RunnableAction {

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

    protected abstract Result action(SharedPreferences current);

    /** Bind before submission: a UI task can finish before dispatch returns. */
    public final Runnable traced(SmsTrace trace, Step step) {
        trace.mark(step, Result.PENDING);
        return () -> {
            Result outcome;
            try {
                SharedPreferences current = PrefBridge.latest(xsp);
                outcome = XSPUtils.isEnabled(current) ? action(current) : Result.DISABLED;
            } catch (SecurityException denied) {
                outcome = Result.DENIED;
            } catch (Throwable failure) {
                outcome = Result.FAILED;
            }
            trace.mark(step, outcome);
        };
    }
}
