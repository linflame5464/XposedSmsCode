package com.linflame.xposedsmscode.common.constant;

import android.Manifest;
import android.os.Build;

import com.linflame.xposedsmscode.BuildConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Permission Constants
 */
public class PermConst {

    /** 短信 Hook 的目标进程；权限授予按包名匹配。 */
    public static final String ANDROID_PHONE_PACKAGE = "com.android.phone";

    public final static Map<String, List<String>> PACKAGE_PERMISSIONS;

    static {
        PACKAGE_PERMISSIONS = new HashMap<>();

        List<String> smsCodePermissions = new ArrayList<>();

        // Backup import or export
        smsCodePermissions.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        smsCodePermissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);

        String smsCodePackage = BuildConfig.APPLICATION_ID;
        PACKAGE_PERMISSIONS.put(smsCodePackage, smsCodePermissions);

        List<String> phonePermissions = new ArrayList<>();
        // permission for InputManager#injectInputEvent();
        phonePermissions.add("android.permission.INJECT_EVENTS");

        // permission for kill background process - ActivityManagerService#killBackgroundProcesses()
        phonePermissions.add(Manifest.permission.KILL_BACKGROUND_PROCESSES);

        // READ_SMS for Mark SMS as read & Delete extracted verification SMS
        phonePermissions.add(Manifest.permission.READ_SMS);
        // api version < android M
        phonePermissions.add("android.permission.WRITE_SMS");

        // Permission for grant AppOps permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Android P
            phonePermissions.add("android.permission.MANAGE_APP_OPS_MODES");
        } else {
            // android 4.4 ~ 8.1
            phonePermissions.add("android.permission.UPDATE_APP_OPS_STATS");
        }

        PACKAGE_PERMISSIONS.put(ANDROID_PHONE_PACKAGE, phonePermissions);
    }

}
