package com.linflame.xposedsmscode.xp.hook.permission;

import android.os.Build;
import android.os.UserHandle;

import androidx.annotation.RequiresApi;

import com.linflame.xposedsmscode.common.utils.XLog;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

import static com.linflame.xposedsmscode.common.constant.PermConst.PACKAGE_PERMISSIONS;

/**
 * 各 Android 版本授予安装权限的 hook，合并到同一个文件，按 SDK 选择实现。
 *
 * <p>逻辑与原 PermissionManagerServiceHook / 30 / 31 / 33 / 34 保持一致，仅做文件合并。</p>
 */
public final class PermissionManagerServiceHooks {

    private PermissionManagerServiceHooks() {
    }

    private abstract static class Impl {
        protected final ClassLoader mClassLoader;

        Impl(ClassLoader classLoader) {
            mClassLoader = classLoader;
        }

        abstract void startHook();
    }

    public static void start(ClassLoader classLoader) {
        try {
            final int sdkInt = Build.VERSION.SDK_INT;
            Impl impl;
            if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                impl = new V34(classLoader);
            } else if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                impl = new V33(classLoader);
            } else if (sdkInt >= Build.VERSION_CODES.S) {
                impl = new V31(classLoader);
            } else if (sdkInt >= Build.VERSION_CODES.R) {
                impl = new V30(classLoader);
            } else {
                impl = new VP(classLoader);
            }
            impl.startHook();
        } catch (Throwable t) {
            XLog.e("Failed to hook system server permissions", t);
        }
    }

static final class VP extends Impl {
    // IMPORTANT: There are two types of permissions: install and runtime.

    // for Android 28+
    private static final String CLASS_PERMISSION_MANAGER_SERVICE = "com.android.server.pm.permission.PermissionManagerService";
    private static final String CLASS_PERMISSION_CALLBACK = "com.android.server.pm.permission.PermissionManagerInternal.PermissionCallback";
    private static final String CLASS_PACKAGE_PARSER_PACKAGE = "android.content.pm.PackageParser.Package";

    // for MIUI 10 Android Q
    private static final String CLASS_PERMISSION_CALLBACK_Q = "com.android.server.pm.permission.PermissionManagerServiceInternal.PermissionCallback";

    VP(ClassLoader classLoader) {
        super(classLoader);
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @Override
    public void startHook() {
        try {
            hookGrantPermissions();
        } catch (Throwable e) {
            XLog.e("Failed to hook PermissionManagerService", e);
        }
    }

    private void hookGrantPermissions() {
        Method method = findTargetMethod();
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    afterGrantPermissionsSinceP(param);
                } catch (Throwable t) {
                    XLog.e("Error in permission hook", t);
                }
            }
        });
    }

    private Method findTargetMethod() {
        Class<?> pmsClass = XposedHelpers.findClass(CLASS_PERMISSION_MANAGER_SERVICE, mClassLoader);
        Class<?> packageClass = XposedHelpers.findClass(CLASS_PACKAGE_PARSER_PACKAGE, mClassLoader);
        Class<?> callbackClass = XposedHelpers.findClassIfExists(CLASS_PERMISSION_CALLBACK, mClassLoader);
        if (callbackClass == null) {
            // Android Q PermissionCallback 不一样
            callbackClass = XposedHelpers.findClass(CLASS_PERMISSION_CALLBACK_Q, mClassLoader);
        }

        Method method = XposedHelpers.findMethodExactIfExists(pmsClass, "grantPermissions",
                /* PackageParser.Package pkg   */ packageClass,
                /* boolean replace             */ boolean.class,
                /* String packageOfInterest    */ String.class,
                /* PermissionCallback callback */ callbackClass);

        if (method == null) { // method grantPermissions() not found
            // Android Q
            method = XposedHelpers.findMethodExactIfExists(pmsClass, "restorePermissionState",
                    /* PackageParser.Package pkg   */ packageClass,
                    /* boolean replace             */ boolean.class,
                    /* String packageOfInterest    */ String.class,
                    /* PermissionCallback callback */ callbackClass);
            if (method == null) { // method restorePermissionState() not found
                Method[] _methods = XposedHelpers.findMethodsByExactParameters(pmsClass, Void.TYPE,
                        /* PackageParser.Package pkg   */ packageClass,
                        /* boolean replace             */ boolean.class,
                        /* String packageOfInterest    */ String.class,
                        /* PermissionCallback callback */ callbackClass);
                if (_methods != null && _methods.length > 0) {
                    method = _methods[0];
                }
            }
        }
        return method;
    }

    @SuppressWarnings("unchecked")
    private void afterGrantPermissionsSinceP(XC_MethodHook.MethodHookParam param) {
        // android.content.pm.PackageParser.Package 对象
        Object pkg = param.args[0];

        final String _packageName = (String) XposedHelpers.getObjectField(pkg, "packageName");

        Set<String> packageSet = PACKAGE_PERMISSIONS.keySet();
        for (String packageName : packageSet) {
            if (packageName.equals(_packageName)) {
                // PackageParser$Package.mExtras 实际上是 com.android.server.pm.PackageSetting mExtras 对象
                final Object extras = XposedHelpers.getObjectField(pkg, "mExtras");
                // com.android.server.pm.permission.PermissionsState 对象
                final Object permissionsState = XposedHelpers.callMethod(extras, "getPermissionsState");

                // Manifest.xml 中声明的permission列表
                final List<String> requestedPermissions = (List<String>)
                        XposedHelpers.getObjectField(pkg, "requestedPermissions");

                // com.android.server.pm.permission.PermissionSettings mSettings 对象
                final Object settings = XposedHelpers.getObjectField(param.thisObject, "mSettings");
                // ArrayMap<String, com.android.server.pm.permission.BasePermission> mPermissions 对象
                final Object permissions = XposedHelpers.getObjectField(settings, "mPermissions");

                List<String> permissionsToGrant = PACKAGE_PERMISSIONS.get(packageName);
                for (String permissionToGrant : permissionsToGrant) {
                    if (!requestedPermissions.contains(permissionToGrant)) {
                        boolean granted = (boolean) XposedHelpers.callMethod(
                                permissionsState, "hasInstallPermission", permissionToGrant);
                        // grant permissions
                        if (!granted) {
                            // com.android.server.pm.permission.BasePermission bpToGrant
                            final Object bpToGrant = XposedHelpers.callMethod(permissions, "get", permissionToGrant);
                            int result = (int) XposedHelpers.callMethod(permissionsState, "grantInstallPermission", bpToGrant);
                        } else {
                        }
                        // revoke permissions
                        // if (!granted) {
                        //     XLog.d("Don't have " + permissionToGrant + " permission");
                        // } else {
                        //     XLog.d("Already have " + permissionToGrant + " permission");
                        //     // com.android.server.pm.permission.BasePermission bpToGrant
                        //     final Object bpToGrant = XposedHelpers.callMethod(permissions, "get", permissionToGrant);
                        //     int result = (int) XposedHelpers.callMethod(permissionsState, "revokeInstallPermission", bpToGrant);
                        //     XLog.d("Remove permission " + bpToGrant + "; result = " + result);
                        // }
                    }
                }
            }
        }
    }


}

static final class V30 extends Impl {
    // IMPORTANT: There are two types of permissions: install and runtime.

    // Android 11, API 30
    private static final String CLASS_PERMISSION_MANAGER_SERVICE = "com.android.server.pm.permission.PermissionManagerService";

    private static final String CLASS_ANDROID_PACKAGE = "com.android.server.pm.parsing.pkg.AndroidPackage";
    private static final String CLASS_PERMISSION_CALLBACK = "com.android.server.pm.permission.PermissionManagerServiceInternal.PermissionCallback";



    V30(ClassLoader classLoader) {
        super(classLoader);
    }

    @RequiresApi(30)
    @Override
    public void startHook() {
        try {
            hookGrantPermissions();
        } catch (Throwable e) {
            XLog.e("Failed to hook PermissionManagerService", e);
        }
    }

    private void hookGrantPermissions() {
        Method method = findTargetMethod();
        if (method == null) {
            XLog.e("Cannot find the method to grant relevant permission");
        }
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    afterGrantPermissionsSinceAndroid11(param);
                } catch (Throwable t) {
                    XLog.e("Error in permission hook", t);
                }
            }
        });
    }

    private Method findTargetMethod() {
        Class<?> pmsClass = XposedHelpers.findClass(CLASS_PERMISSION_MANAGER_SERVICE, mClassLoader);
        Class<?> androidPackageClass = XposedHelpers.findClass(CLASS_ANDROID_PACKAGE, mClassLoader);
        Class<?> callbackClass = XposedHelpers.findClassIfExists(CLASS_PERMISSION_CALLBACK, mClassLoader);

        Method method = XposedHelpers.findMethodExactIfExists(pmsClass, "restorePermissionState",
                /* AndroidPackage pkg   */ androidPackageClass,
                /* boolean replace             */ boolean.class,
                /* String packageOfInterest    */ String.class,
                /* PermissionCallback callback */ callbackClass);

        if (method == null) { // method restorePermissionState() not found
            Method[] _methods = XposedHelpers.findMethodsByExactParameters(pmsClass, Void.TYPE,
                    /* AndroidPackage pkg   */ androidPackageClass,
                    /* boolean replace             */ boolean.class,
                    /* String packageOfInterest    */ String.class,
                    /* PermissionCallback callback */ callbackClass);
            if (_methods != null && _methods.length > 0) {
                method = _methods[0];
            }
        }
        return method;
    }

    @SuppressWarnings("unchecked")
    private void afterGrantPermissionsSinceAndroid11(XC_MethodHook.MethodHookParam param) {
        // com.android.server.pm.parsing.pkg.AndroidPackage 对象
        Object pkg = param.args[0];

        // final String _packageName = (String) XposedHelpers.getObjectField(pkg, "packageName");
        final String _packageName = (String) XposedHelpers.callMethod(pkg, "getPackageName");

        Set<String> packageSet = PACKAGE_PERMISSIONS.keySet();
        for (String packageName : packageSet) {
            if (packageName.equals(_packageName)) {

                // PermissionManagerService 对象
                Object permissionManagerService = param.thisObject;
                // PackageManagerInternal 对象 mPackageManagerInt
                Object mPackageManagerInt = XposedHelpers.getObjectField(permissionManagerService, "mPackageManagerInt");

                // PackageSetting 对象 ps
                // final PackageSetting ps = (PackageSetting) mPackageManagerInt.getPackageSetting(pkg.getPackageName());
                final Object ps = XposedHelpers.callMethod(mPackageManagerInt, "getPackageSetting", packageName);

                // com.android.server.pm.permission.PermissionsState 对象
                final Object permissionsState = XposedHelpers.callMethod(ps, "getPermissionsState");

                // Manifest.xml 中声明的permission列表
                // List<String> requestPermissions = pkg.getRequestPermissions();
                final List<String> requestedPermissions = (List<String>)
                        XposedHelpers.callMethod(pkg, "getRequestedPermissions");

                // com.android.server.pm.permission.PermissionSettings mSettings 对象
                final Object settings = XposedHelpers.getObjectField(permissionManagerService, "mSettings");
                // ArrayMap<String, com.android.server.pm.permission.BasePermission> mPermissions 对象
                final Object permissions = XposedHelpers.getObjectField(settings, "mPermissions");

                List<String> permissionsToGrant = PACKAGE_PERMISSIONS.get(packageName);
                for (String permissionToGrant : permissionsToGrant) {
                    if (!requestedPermissions.contains(permissionToGrant)) {
                        boolean granted = (boolean) XposedHelpers.callMethod(
                                permissionsState, "hasInstallPermission", permissionToGrant);
                        // grant permissions
                        if (!granted) {
                            // com.android.server.pm.permission.BasePermission bpToGrant
                            final Object bpToGrant = XposedHelpers.callMethod(permissions, "get", permissionToGrant);
                            int result = (int) XposedHelpers.callMethod(permissionsState, "grantInstallPermission", bpToGrant);
                        } else {
                        }
                        // revoke permissions
                        // if (!granted) {
                        //     XLog.d("Don't have " + permissionToGrant + " permission");
                        // } else {
                        //     XLog.d("Already have " + permissionToGrant + " permission");
                        //     // com.android.server.pm.permission.BasePermission bpToGrant
                        //     final Object bpToGrant = XposedHelpers.callMethod(permissions, "get", permissionToGrant);
                        //     int result = (int) XposedHelpers.callMethod(permissionsState, "revokeInstallPermission", bpToGrant);
                        //     XLog.d("Remove permission " + bpToGrant + "; result = " + result);
                        // }
                    }
                }
            }
        }
    }


}

static final class V31 extends Impl {
    // IMPORTANT: There are two types of permissions: install and runtime.

    // Android 12, API 31
    private static final String CLASS_PERMISSION_MANAGER_SERVICE = "com.android.server.pm.permission.PermissionManagerService";

    private static final String CLASS_ANDROID_PACKAGE = "com.android.server.pm.parsing.pkg.AndroidPackage";
    private static final String CLASS_PERMISSION_CALLBACK = "com.android.server.pm.permission.PermissionManagerService.PermissionCallback";


    V31(ClassLoader classLoader) {
        super(classLoader);
    }

    @RequiresApi(31)
    @Override
    public void startHook() {
        try {
            hookGrantPermissions();
        } catch (Throwable e) {
            XLog.e("Failed to hook PermissionManagerService", e);
        }
    }

    private void hookGrantPermissions() {
        Method method = findTargetMethod();
        if (method == null) {
            XLog.e("Cannot find the method to grant relevant permission");
        }
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    afterGrantPermissionsSinceAndroid12(param);
                } catch (Throwable t) {
                    XLog.e("Error in permission hook", t);
                }
            }
        });
    }

    private Method findTargetMethod() {
        Class<?> pmsClass = XposedHelpers.findClass(CLASS_PERMISSION_MANAGER_SERVICE, mClassLoader);
        Class<?> androidPackageClass = XposedHelpers.findClass(CLASS_ANDROID_PACKAGE, mClassLoader);
        Class<?> callbackClass = XposedHelpers.findClassIfExists(CLASS_PERMISSION_CALLBACK, mClassLoader);

        // 精确匹配
        Method method = XposedHelpers.findMethodExactIfExists(pmsClass, "restorePermissionState",
                /* AndroidPackage pkg          */ androidPackageClass,
                /* boolean replace             */ boolean.class,
                /* String packageOfInterest    */ String.class,
                /* PermissionCallback callback */ callbackClass,
                /* int filterUserId            */ int.class);

        if (method == null) { // method restorePermissionState() not found
            // 参数类型精确匹配
            Method[] _methods = XposedHelpers.findMethodsByExactParameters(pmsClass, Void.TYPE,
                    /* AndroidPackage pkg          */ androidPackageClass,
                    /* boolean replace             */ boolean.class,
                    /* String packageOfInterest    */ String.class,
                    /* PermissionCallback callback */ callbackClass,
                    /* int filterUserId            */ int.class);
            if (_methods != null && _methods.length > 0) {
                method = _methods[0];
            }
        }
        return method;
    }

    @SuppressWarnings("unchecked")
    private void afterGrantPermissionsSinceAndroid12(XC_MethodHook.MethodHookParam param) {
        // com.android.server.pm.parsing.pkg.AndroidPackage 对象
        Object pkg = param.args[0];

        final String _packageName = (String) XposedHelpers.callMethod(pkg, "getPackageName");

        Set<String> packageSet = PACKAGE_PERMISSIONS.keySet();
        for (String packageName : packageSet) {
            if (packageName.equals(_packageName)) {

                // PermissionManagerService 对象
                Object permissionManagerService = param.thisObject;
                // PackageManagerInternal 对象 mPackageManagerInt
                Object mPackageManagerInt = XposedHelpers.getObjectField(permissionManagerService, "mPackageManagerInt");

                // PackageSetting 对象 ps
                // final PackageSetting ps = (PackageSetting) mPackageManagerInt.getPackageSetting(pkg.getPackageName());
                final Object ps = XposedHelpers.callMethod(mPackageManagerInt, "getPackageSetting", packageName);

                // Manifest.xml 中声明的permission列表
                // List<String> requestPermissions = pkg.getRequestPermissions();
                final List<String> requestedPermissions = (List<String>)
                        XposedHelpers.callMethod(pkg, "getRequestedPermissions");

                // com.android.server.pm.permission.DevicePermissionState 对象
                final Object mState = XposedHelpers.getObjectField(permissionManagerService, "mState");

                // UserHandle.USER_ALL
                int filterUserId = (int) param.args[4];
                final int USER_ALL = XposedHelpers.getStaticIntField(UserHandle.class, "USER_ALL");
                final int[] userIds = filterUserId == USER_ALL
                        ? (int[]) XposedHelpers.callMethod(permissionManagerService, "getAllUserIds")
                        : new int[]{filterUserId};

                List<String> permissionsToGrant = PACKAGE_PERMISSIONS.get(packageName);

                if (userIds != null) {
                    for (final int userId : userIds) {
                        // com.android.server.pm.permission.UserPermissionState 对象
                        Object userState = XposedHelpers.callMethod(mState, "getOrCreateUserState", userId);
                        int appId = (int) XposedHelpers.callMethod(ps, "getAppId");
                        //  com.android.server.pm.permission.UidPermissionState 对象
                        Object uidState = XposedHelpers.callMethod(userState, "getOrCreateUidState", appId);

                        // com.android.server.pm.permission.PermissionRegistry 对象
                        Object mRegistry = XposedHelpers.getObjectField(permissionManagerService, "mRegistry");

                        for (String permissionToGrant : permissionsToGrant) {
                            if (!requestedPermissions.contains(permissionToGrant)) {
                                boolean granted = (boolean) XposedHelpers.callMethod(uidState, "isPermissionGranted", permissionToGrant);
                                if (!granted) {
                                    // permission not grant before
                                    final Object bpToGrant = XposedHelpers.callMethod(mRegistry, "getPermission", permissionToGrant);
                                    boolean result = (boolean) XposedHelpers.callMethod(uidState, "grantPermission", bpToGrant);
                                } else {
                                    // permission has been granted already
                                }
                            }
                        }
                    }
                }
            }
        }
    }


}

static final class V33 extends Impl {
    // IMPORTANT: There are two types of permissions: install and runtime.

    // Android 13, API 33
    private static final String CLASS_PERMISSION_MANAGER_SERVICE = "com.android.server.pm.permission.PermissionManagerServiceImpl";

    private static final String CLASS_ANDROID_PACKAGE = "com.android.server.pm.parsing.pkg.AndroidPackage";
    private static final String CLASS_PERMISSION_CALLBACK = CLASS_PERMISSION_MANAGER_SERVICE + ".PermissionCallback";


    V33(ClassLoader classLoader) {
        super(classLoader);
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    @Override
    public void startHook() {
        try {
            hookGrantPermissions();
        } catch (Throwable e) {
            XLog.e("Failed to hook PermissionManagerService", e);
        }
    }

    private void hookGrantPermissions() {
        Method method = findTargetMethod();
        if (method == null) {
            XLog.e("Cannot find the method to grant relevant permission");
            return;
        }
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    afterRestorePermissionStateSinceAndroid13(param);
                } catch (Throwable t) {
                    XLog.e("Error in permission hook", t);
                }
            }
        });
    }

    private Method findTargetMethod() {
        Class<?> pmsClass = XposedHelpers.findClass(CLASS_PERMISSION_MANAGER_SERVICE, mClassLoader);
        Class<?> androidPackageClass = XposedHelpers.findClass(CLASS_ANDROID_PACKAGE, mClassLoader);
        Class<?> callbackClass = XposedHelpers.findClassIfExists(CLASS_PERMISSION_CALLBACK, mClassLoader);

        // 精确匹配
        Method method = XposedHelpers.findMethodExactIfExists(pmsClass, "restorePermissionState",
                /* AndroidPackage pkg          */ androidPackageClass,
                /* boolean replace             */ boolean.class,
                /* String packageOfInterest    */ String.class,
                /* PermissionCallback callback */ callbackClass,
                /* int filterUserId            */ int.class);

        if (method == null) { // method restorePermissionState() not found
            // 参数类型精确匹配
            Method[] _methods = XposedHelpers.findMethodsByExactParameters(pmsClass, Void.TYPE,
                    /* AndroidPackage pkg          */ androidPackageClass,
                    /* boolean replace             */ boolean.class,
                    /* String packageOfInterest    */ String.class,
                    /* PermissionCallback callback */ callbackClass,
                    /* int filterUserId            */ int.class);
            if (_methods != null && _methods.length > 0) {
                method = _methods[0];
            }
        }
        return method;
    }

    @SuppressWarnings("unchecked")
    private void afterRestorePermissionStateSinceAndroid13(XC_MethodHook.MethodHookParam param) {
        // com.android.server.pm.parsing.pkg.AndroidPackage 对象
        Object pkg = param.args[0];

        final String _packageName = (String) XposedHelpers.callMethod(pkg, "getPackageName");

        Set<String> packageSet = PACKAGE_PERMISSIONS.keySet();
        for (String packageName : packageSet) {
            if (packageName.equals(_packageName)) {

                // PermissionManagerServiceImpl 对象
                Object pmsImpl = param.thisObject;

                // UserHandle.USER_ALL
                int filterUserId = (int) param.args[4];
                final int USER_ALL = XposedHelpers.getStaticIntField(UserHandle.class, "USER_ALL");
                final int[] userIds = filterUserId == USER_ALL
                        ? (int[]) XposedHelpers.callMethod(pmsImpl, "getAllUserIds")
                        : new int[]{filterUserId};

                List<String> permissionsToGrant = PACKAGE_PERMISSIONS.get(packageName);

                if (userIds != null) {
                    // PackageManagerInternal 对象 mPackageManagerInt
                    Object mPackageManagerInt = XposedHelpers.getObjectField(pmsImpl, "mPackageManagerInt");

                    // PackageStateInternal 对象 ps
                    // final PackageStateInternal ps = mPackageManagerInt.getPackageStateInternal(pkg.getPackageName());
                    final Object ps = XposedHelpers.callMethod(mPackageManagerInt, "getPackageStateInternal", packageName);

                    // Manifest.xml 中声明的permission列表
                    // List<String> requestPermissions = pkg.getRequestedPermissions();
                    final List<String> requestedPermissions = (List<String>)
                            XposedHelpers.callMethod(pkg, "getRequestedPermissions");

                    // com.android.server.pm.permission.DevicePermissionState 对象
                    final Object mState = XposedHelpers.getObjectField(pmsImpl, "mState");

                    // com.android.server.pm.permission.PermissionRegistry 对象
                    Object mRegistry = XposedHelpers.getObjectField(pmsImpl, "mRegistry");

                    for (final int userId : userIds) {
                        // com.android.server.pm.permission.UserPermissionState 对象
                        Object userState = XposedHelpers.callMethod(mState, "getOrCreateUserState", userId);
                        int appId = (int) XposedHelpers.callMethod(ps, "getAppId");
                        //  com.android.server.pm.permission.UidPermissionState 对象
                        Object uidState = XposedHelpers.callMethod(userState, "getOrCreateUidState", appId);

                        for (String permissionToGrant : permissionsToGrant) {
                            if (!requestedPermissions.contains(permissionToGrant)) {
                                boolean granted = (boolean) XposedHelpers.callMethod(uidState, "isPermissionGranted", permissionToGrant);
                                if (!granted) {
                                    // permission not grant before
                                    // final Permission bp = mRegistry.getPermission(permName);
                                    final Object bpToGrant = XposedHelpers.callMethod(mRegistry, "getPermission", permissionToGrant);
                                    // uidState.grantPermission(bp)
                                    boolean result = (boolean) XposedHelpers.callMethod(uidState, "grantPermission", bpToGrant);
                                } else {
                                    // permission has been granted already
                                }
                            }
                        }
                    }
                }
            }
        }
    }


}

static final class V34 extends Impl {
    // IMPORTANT: There are two types of permissions: install and runtime.

    // Android 14, API 34
    private static final String CLASS_PERMISSION_MANAGER_SERVICE = "com.android.server.pm.permission.PermissionManagerServiceImpl";

    private static final String CLASS_ANDROID_PACKAGE = "com.android.server.pm.pkg.AndroidPackage";
    private static final String CLASS_PERMISSION_CALLBACK = CLASS_PERMISSION_MANAGER_SERVICE + ".PermissionCallback";


    V34(ClassLoader classLoader) {
        super(classLoader);
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    @Override
    public void startHook() {
        try {
            hookGrantPermissions();
        } catch (Throwable e) {
            XLog.e("Failed to hook PermissionManagerService", e);
        }
    }

    private void hookGrantPermissions() {
        Method method = findTargetMethod();
        if (method == null) {
            XLog.e("Cannot find the method to grant relevant permission");
            return;
        }
        XposedBridge.hookMethod(method, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    afterRestorePermissionStateSinceAndroid14(param);
                } catch (Throwable t) {
                    XLog.e("Error in permission hook", t);
                }
            }
        });
    }

    private Method findTargetMethod() {
        Class<?> pmsClass = XposedHelpers.findClass(CLASS_PERMISSION_MANAGER_SERVICE, mClassLoader);
        Class<?> androidPackageClass = XposedHelpers.findClass(CLASS_ANDROID_PACKAGE, mClassLoader);
        Class<?> callbackClass = XposedHelpers.findClassIfExists(CLASS_PERMISSION_CALLBACK, mClassLoader);

        // 精确匹配
        Method method = XposedHelpers.findMethodExactIfExists(pmsClass, "restorePermissionState",
                /* AndroidPackage pkg          */ androidPackageClass,
                /* boolean replace             */ boolean.class,
                /* String packageOfInterest    */ String.class,
                /* PermissionCallback callback */ callbackClass,
                /* int filterUserId            */ int.class);

        if (method == null) { // method restorePermissionState() not found
            // 参数类型精确匹配
            Method[] _methods = XposedHelpers.findMethodsByExactParameters(pmsClass, Void.TYPE,
                    /* AndroidPackage pkg          */ androidPackageClass,
                    /* boolean replace             */ boolean.class,
                    /* String packageOfInterest    */ String.class,
                    /* PermissionCallback callback */ callbackClass,
                    /* int filterUserId            */ int.class);
            if (_methods != null && _methods.length > 0) {
                method = _methods[0];
            }
        }
        return method;
    }

    @SuppressWarnings("unchecked")
    private void afterRestorePermissionStateSinceAndroid14(XC_MethodHook.MethodHookParam param) {
        // com.android.server.pm.pkg.AndroidPackage 对象
        Object pkg = param.args[0];

        final String _packageName = (String) XposedHelpers.callMethod(pkg, "getPackageName");

        Set<String> packageSet = PACKAGE_PERMISSIONS.keySet();
        for (String packageName : packageSet) {
            if (packageName.equals(_packageName)) {

                // PermissionManagerServiceImpl 对象
                Object pmsImpl = param.thisObject;

                // UserHandle.USER_ALL
                int filterUserId = (int) param.args[4];
                final int USER_ALL = XposedHelpers.getStaticIntField(UserHandle.class, "USER_ALL");
                final int[] userIds = filterUserId == USER_ALL
                        ? (int[]) XposedHelpers.callMethod(pmsImpl, "getAllUserIds")
                        : new int[]{filterUserId};

                List<String> permissionsToGrant = PACKAGE_PERMISSIONS.get(packageName);

                if (userIds != null) {
                    // PackageManagerInternal 对象 mPackageManagerInt
                    Object mPackageManagerInt = XposedHelpers.getObjectField(pmsImpl, "mPackageManagerInt");

                    // PackageStateInternal 对象 ps
                    // final PackageStateInternal ps = mPackageManagerInt.getPackageStateInternal(pkg.getPackageName());
                    final Object ps = XposedHelpers.callMethod(mPackageManagerInt, "getPackageStateInternal", packageName);

                    // Manifest.xml 中声明的permission列表
                    // List<String> requestPermissions = pkg.getRequestedPermissions();
                    final List<String> requestedPermissions = (List<String>)
                            XposedHelpers.callMethod(pkg, "getRequestedPermissions");

                    // com.android.server.pm.permission.DevicePermissionState 对象
                    final Object mState = XposedHelpers.getObjectField(pmsImpl, "mState");

                    // com.android.server.pm.permission.PermissionRegistry 对象
                    Object mRegistry = XposedHelpers.getObjectField(pmsImpl, "mRegistry");

                    for (final int userId : userIds) {
                        // com.android.server.pm.permission.UserPermissionState 对象
                        Object userState = XposedHelpers.callMethod(mState, "getOrCreateUserState", userId);
                        int appId = (int) XposedHelpers.callMethod(ps, "getAppId");
                        //  com.android.server.pm.permission.UidPermissionState 对象
                        Object uidState = XposedHelpers.callMethod(userState, "getOrCreateUidState", appId);

                        for (String permissionToGrant : permissionsToGrant) {
                            if (!requestedPermissions.contains(permissionToGrant)) {
                                boolean granted = (boolean) XposedHelpers.callMethod(uidState, "isPermissionGranted", permissionToGrant);
                                if (!granted) {
                                    // permission not grant before
                                    // final Permission bp = mRegistry.getPermission(permName);
                                    final Object bpToGrant = XposedHelpers.callMethod(mRegistry, "getPermission", permissionToGrant);
                                    // uidState.grantPermission(bp)
                                    boolean result = (boolean) XposedHelpers.callMethod(uidState, "grantPermission", bpToGrant);
                                } else {
                                    // permission has been granted already
                                }
                            }
                        }
                    }
                }
            }
        }
    }


}

}
