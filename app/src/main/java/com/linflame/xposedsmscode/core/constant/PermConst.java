package com.linflame.xposedsmscode.core.constant;

import android.Manifest;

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

        List<String> phonePermissions = new ArrayList<>();
        // permission for InputManager#injectInputEvent();
        phonePermissions.add("android.permission.INJECT_EVENTS");

        // permission for kill background process - ActivityManagerService#killBackgroundProcesses()
        phonePermissions.add(Manifest.permission.KILL_BACKGROUND_PROCESSES);

        // READ_SMS for Mark SMS as read & Delete extracted verification SMS
        phonePermissions.add(Manifest.permission.READ_SMS);
        phonePermissions.add("android.permission.WRITE_SMS");

        PACKAGE_PERMISSIONS.put(ANDROID_PHONE_PACKAGE, phonePermissions);
    }

}
