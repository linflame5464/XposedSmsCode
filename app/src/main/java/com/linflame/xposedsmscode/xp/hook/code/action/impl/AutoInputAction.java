package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;

import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.AppInfoDao;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;
import com.linflame.xposedsmscode.xp.hook.code.helper.InputHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * 自动输入验证码。
 *
 * <p>只在应用被用户加入屏蔽输入列表，或系统明确报告已锁屏时跳过。锁屏服务不可用、
 * 权限状态或屏蔽列表暂时读不到时继续尝试输入，由系统输入通道决定能否送达。真正注入
 * 失败会记录 FAILED，不会悄悄把自动输入改成别的操作。</p>
 */
public class AutoInputAction extends RunnableAction {

    public AutoInputAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.autoInputCodeEnabled(current)) return Result.DISABLED;
        if (autoInputBlockedHere()) return Result.EXCLUDED;
        if (isConfirmedLocked()) return Result.LOCKED;
        Context context = mPhoneContext != null ? mPhoneContext : mPluginContext;
        try {
            InputHelper.sendText(context, mSmsMsg.getSmsCode());
            return Result.INPUT_REQUESTED;
        } catch (Throwable throwable) {
            XLog.e("Error occurs when auto input code", throwable);
            return Result.FAILED;
        }
    }

    /** 只有系统明确报告锁屏才跳过；服务不可用或异常时继续尝试。 */
    private boolean isConfirmedLocked() {
        try {
            Context context = mPhoneContext != null ? mPhoneContext : mPluginContext;
            if (context == null) return false;
            KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
            return keyguard != null && keyguard.isKeyguardLocked();
        } catch (Throwable unavailable) {
            XLog.w("Keyguard state unavailable (%s)", unavailable.getClass().getSimpleName());
            return false;
        }
    }

    /** 与 4.8 之前相同：读不到屏蔽列表或前台应用时按未屏蔽处理。 */
    private boolean autoInputBlockedHere() {
        try {
            List<String> blockedAppList = new ArrayList<>();
            Context queryContext = mPluginContext != null ? mPluginContext : mPhoneContext;
            if (queryContext == null) return false;

            ContentResolver resolver = queryContext.getContentResolver();
            String packageColumn = AppInfoDao.Properties.PackageName.columnName;
            String selection = AppInfoDao.Properties.Blocked.columnName + " = ?";
            try (Cursor cursor = resolver.query(DBProvider.APP_INFO_URI, new String[]{packageColumn},
                    selection, new String[]{"1"}, null)) {
                if (cursor != null) {
                    int index = cursor.getColumnIndexOrThrow(packageColumn);
                    while (cursor.moveToNext()) {
                        blockedAppList.add(cursor.getString(index));
                    }
                }
            }

            if (blockedAppList.isEmpty()) return false;

            Context activityContext = mPhoneContext != null ? mPhoneContext : queryContext;
            List<ActivityManager.RunningTaskInfo> runningTasks = getRunningTasks(activityContext);
            String topPkgPrimary = null;
            if (runningTasks != null && !runningTasks.isEmpty() && runningTasks.get(0).topActivity != null) {
                topPkgPrimary = runningTasks.get(0).topActivity.getPackageName();
            }
            if (topPkgPrimary != null && blockedAppList.contains(topPkgPrimary)) {
                return true;
            }

            List<ActivityManager.RunningAppProcessInfo> appProcesses = getRunningAppProcesses(activityContext);
            if (appProcesses == null || appProcesses.isEmpty()) return false;
            ActivityManager.RunningAppProcessInfo topProcess = appProcesses.get(0);
            if (blockedAppList.contains(topProcess.processName)) return true;
            if (topProcess.pkgList != null) {
                for (String packageName : topProcess.pkgList) {
                    if (blockedAppList.contains(packageName)) return true;
                }
            }
        } catch (Throwable t) {
            // 读不到当前应用不等于用户屏蔽了它：保持自动输入可尝试。
            XLog.w("Auto input blocklist unavailable (%s)", t.getClass().getSimpleName());
        }
        return false;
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
