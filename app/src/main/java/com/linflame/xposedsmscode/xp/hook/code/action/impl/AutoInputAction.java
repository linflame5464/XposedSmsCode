package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;

import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.AppInfoDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;
import com.linflame.xposedsmscode.xp.hook.code.helper.InputHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * 自动输入验证码
 */
public class AutoInputAction extends RunnableAction {

    public AutoInputAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.autoInputCodeEnabled(current)) return Result.DISABLED;
        if (mPhoneContext == null) return Result.UNAVAILABLE;
        if (mPhoneContext.checkSelfPermission("android.permission.INJECT_EVENTS")
                != PackageManager.PERMISSION_GRANTED) return Result.DENIED;
        KeyguardManager keyguard = mPhoneContext.getSystemService(KeyguardManager.class);
        if (keyguard == null) return Result.UNAVAILABLE;
        if (keyguard.isKeyguardLocked()) return Result.LOCKED;
        Result reason = inputSkipReason();
        if (reason != null) return reason;
        try {
            InputHelper.sendText(mPhoneContext, mSmsMsg.getSmsCode());
            return Result.INPUT_REQUESTED;
        } catch (Throwable throwable) {
            return Result.FAILED;
        }
    }

    // Only return a fixed diagnostic reason; never pass an application name to the log.
    private Result inputSkipReason() {
        try {
            List<String> blockedAppList = new ArrayList<>();
            // A stale file cannot tell us whether the user has just excluded another app.
            ContentResolver resolver = mPhoneContext.getContentResolver();
            String packageColumn = AppInfoDao.Properties.PackageName.columnName;
            String selection = AppInfoDao.Properties.Blocked.columnName + " = ?";
            try (Cursor cursor = resolver.query(DBProvider.APP_INFO_URI, new String[]{packageColumn},
                    selection, new String[]{"1"}, null)) {
                if (cursor == null) return Result.CHECK_FAILED;
                int index = cursor.getColumnIndexOrThrow(packageColumn);
                while (cursor.moveToNext()) {
                    blockedAppList.add(cursor.getString(index));
                }
            }

            if (blockedAppList.isEmpty()) {
                return null;
            }

            List<ActivityManager.RunningTaskInfo> runningTasks = getRunningTasks(mPhoneContext);
            String topPkgPrimary = null;
            if (runningTasks != null && runningTasks.size() > 0) {
                topPkgPrimary = runningTasks.get(0).topActivity.getPackageName();
            }

            if (topPkgPrimary == null) return Result.UNKNOWN_APP;
            if (blockedAppList.contains(topPkgPrimary)) return Result.EXCLUDED;

            // RunningAppProcess 判断当前的进程不是很准确，所以用作次要参考
            List<ActivityManager.RunningAppProcessInfo> appProcesses = getRunningAppProcesses(mPhoneContext);
            if (appProcesses == null) {
                return null;
            }

            String[] topPkgSecondary = appProcesses.get(0).pkgList;
            String topProcessSecondary = appProcesses.get(0).processName;

            if (blockedAppList.contains(topProcessSecondary)) return Result.EXCLUDED;
            for (String topPackage : topPkgSecondary) {
                if (blockedAppList.contains(topPackage)) return Result.EXCLUDED;
            }
        } catch (Throwable t) {
            return Result.CHECK_FAILED;
        }
        return null;
    }

    private List<ActivityManager.RunningAppProcessInfo> getRunningAppProcesses(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        return am == null ? null : am.getRunningAppProcesses();
    }

    @SuppressWarnings("deprecation")
    private List<ActivityManager.RunningTaskInfo> getRunningTasks(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        return am == null ? null : am.getRunningTasks(10);
    }
}
