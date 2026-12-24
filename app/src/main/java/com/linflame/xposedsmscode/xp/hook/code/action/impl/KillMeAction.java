package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.content.Context;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

import android.content.SharedPreferences;

public class KillMeAction extends RunnableAction {

    public KillMeAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    @SuppressLint("MissingPermission")
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.killMeEnabled(current) || XSPUtils.notifyFromApp(current)) return Result.SKIPPED;
        ActivityManager manager = (ActivityManager) mPluginContext.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager == null) return Result.UNAVAILABLE;
        manager.killBackgroundProcesses(BuildConfig.APPLICATION_ID);
        return Result.REQUESTED;
    }
}
