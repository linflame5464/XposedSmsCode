package com.linflame.xposedsmscode.xp.hook.permission;

import android.os.Build;
import android.os.UserHandle;

import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.xp.util.XpReflection;

import java.lang.reflect.Method;
import java.util.List;

import io.github.libxposed.api.XposedInterface;

import static com.linflame.xposedsmscode.core.constant.PermConst.PACKAGE_PERMISSIONS;

/**
 * 安装权限 Hook，使用 LibXposed API 102 拦截器，并按 Android 8–14+ 的权限服务结构选择实现。
 */
public final class PermissionManagerServiceHooks {

    private static final String PMS_26 = "com.android.server.pm.PackageManagerService";
    private static final String PMS_28 = "com.android.server.pm.permission.PermissionManagerService";
    private static final String PMS_33 = "com.android.server.pm.permission.PermissionManagerServiceImpl";
    private static final String PKG_LEGACY = "android.content.pm.PackageParser$Package";
    private static final String PKG_MODERN = "com.android.server.pm.parsing.pkg.AndroidPackage";
    private static final String PKG_34 = "com.android.server.pm.pkg.AndroidPackage";

    private PermissionManagerServiceHooks() {
    }

    public static void start(ClassLoader classLoader, XposedInterface xposed) {
        try {
            final int sdk = Build.VERSION.SDK_INT;
            if (sdk >= Build.VERSION_CODES.TIRAMISU) {
                hookAfter(xposed, findMethod(PMS_33, "restorePermissionState",
                        sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ? PKG_34 : PKG_MODERN, 5, classLoader),
                        PermissionManagerServiceHooks::afterModern);
            } else if (sdk >= Build.VERSION_CODES.S) {
                hookAfter(xposed, findMethod(PMS_28, "restorePermissionState", PKG_MODERN, 5, classLoader),
                        PermissionManagerServiceHooks::afterAndroid12);
            } else if (sdk >= Build.VERSION_CODES.R) {
                hookAfter(xposed, findMethod(PMS_28, "restorePermissionState", PKG_MODERN, 4, classLoader),
                        PermissionManagerServiceHooks::afterAndroid11);
            } else if (sdk >= Build.VERSION_CODES.P) {
                Method method = findMethod(PMS_28, "grantPermissions", PKG_LEGACY, 4, classLoader);
                if (method == null) {
                    method = findMethod(PMS_28, "restorePermissionState", PKG_LEGACY, 4, classLoader);
                }
                hookAfter(xposed, method, PermissionManagerServiceHooks::afterLegacy);
            } else {
                Method method = findMethod(PMS_26, "grantPermissionsLPw", PKG_LEGACY, 3, classLoader);
                hookAfter(xposed, method, PermissionManagerServiceHooks::afterLegacy);
            }
        } catch (Throwable t) {
            XLog.e("Failed to hook system server permissions", t);
        }
    }

    private interface AfterHook {
        void run(XposedInterface.Chain chain) throws Throwable;
    }

    private static void hookAfter(XposedInterface xposed, Method method, AfterHook after) {
        if (method == null) {
            XLog.e("Cannot find the permission method to hook");
            return;
        }
        xposed.hook(method).intercept(chain -> {
            Object result = chain.proceed();
            try {
                after.run(chain);
            } catch (Throwable t) {
                XLog.e("Error in permission hook", t);
            }
            return result;
        });
    }

    private static Method findMethod(String className, String methodName, String packageClass,
                                     int parameterCount, ClassLoader classLoader) throws Throwable {
        Class<?> owner = Class.forName(className, false, classLoader);
        for (Method method : owner.getDeclaredMethods()) {
            if (!method.getName().equals(methodName)) continue;
            Class<?>[] params = method.getParameterTypes();
            if (params.length != parameterCount
                    || !params[0].getName().equals(packageClass)
                    || params[1] != boolean.class
                    || params[2] != String.class) continue;
            if (parameterCount == 4 && !params[3].getName().contains("PermissionCallback")) continue;
            if (parameterCount == 5 && (!params[3].getName().contains("PermissionCallback")
                    || params[4] != int.class)) continue;
            method.setAccessible(true);
            return method;
        }
        return null;
    }

    private static boolean targeted(String packageName) {
        return packageName != null && PACKAGE_PERMISSIONS.containsKey(packageName);
    }

    private static void grantInstallPermissions(Object permissionsState, Object permissions,
                                                List<String> requestedPermissions, List<String> toGrant)
            throws Throwable {
        for (String permission : toGrant) {
            if (requestedPermissions.contains(permission)) continue;
            if ((Boolean) XpReflection.callMethod(permissionsState, "hasInstallPermission", permission)) continue;
            Object basePermission = XpReflection.callMethod(permissions, "get", permission);
            XpReflection.callMethod(permissionsState, "grantInstallPermission", basePermission);
        }
    }

    /** Android 8–10: PackageParser.Package + PackageSetting/PermissionsState. */
    @SuppressWarnings("unchecked")
    private static void afterLegacy(XposedInterface.Chain chain) throws Throwable {
        Object pkg = chain.getArgs().get(0);
        String packageName = packageName(pkg);
        if (!targeted(packageName)) return;

        Object extras = XpReflection.getObjectField(pkg, "mExtras");
        Object permissionsState = XpReflection.callMethod(extras, "getPermissionsState");
        List<String> requested = requestedPermissions(pkg);
        Object settings = XpReflection.getObjectField(chain.getThisObject(), "mSettings");
        Object permissions = XpReflection.getObjectField(settings, "mPermissions");
        grantInstallPermissions(permissionsState, permissions, requested, PACKAGE_PERMISSIONS.get(packageName));
    }

    /** Android 11: restorePermissionState with PackageSetting/PermissionsState. */
    @SuppressWarnings("unchecked")
    private static void afterAndroid11(XposedInterface.Chain chain) throws Throwable {
        Object pkg = chain.getArgs().get(0);
        String packageName = packageName(pkg);
        if (!targeted(packageName)) return;

        Object pms = chain.getThisObject();
        Object packageManagerInt = XpReflection.getObjectField(pms, "mPackageManagerInt");
        Object packageSetting = XpReflection.callMethod(packageManagerInt, "getPackageSetting", packageName);
        Object permissionsState = XpReflection.callMethod(packageSetting, "getPermissionsState");
        List<String> requested = requestedPermissions(pkg);
        Object settings = XpReflection.getObjectField(pms, "mSettings");
        Object permissions = XpReflection.getObjectField(settings, "mPermissions");
        grantInstallPermissions(permissionsState, permissions, requested, PACKAGE_PERMISSIONS.get(packageName));
    }

    /** Android 12/12L: per-user UidPermissionState. */
    @SuppressWarnings("unchecked")
    private static void afterAndroid12(XposedInterface.Chain chain) throws Throwable {
        List<Object> args = chain.getArgs();
        Object pkg = args.get(0);
        String packageName = packageName(pkg);
        if (!targeted(packageName)) return;

        Object pms = chain.getThisObject();
        Object packageManagerInt = XpReflection.getObjectField(pms, "mPackageManagerInt");
        Object packageSetting = XpReflection.callMethod(packageManagerInt, "getPackageSetting", packageName);
        List<String> requested = requestedPermissions(pkg);
        Object state = XpReflection.getObjectField(pms, "mState");
        int filterUserId = (Integer) args.get(4);
        int userAll = XpReflection.getStaticIntField(UserHandle.class, "USER_ALL");
        int[] userIds = filterUserId == userAll
                ? (int[]) XpReflection.callMethod(pms, "getAllUserIds")
                : new int[]{filterUserId};
        if (userIds == null) return;
        Object registry = XpReflection.getObjectField(pms, "mRegistry");
        for (int userId : userIds) {
            Object userState = XpReflection.callMethod(state, "getOrCreateUserState", userId);
            int appId = (Integer) XpReflection.callMethod(packageSetting, "getAppId");
            Object uidState = XpReflection.callMethod(userState, "getOrCreateUidState", appId);
            for (String permission : PACKAGE_PERMISSIONS.get(packageName)) {
                if (requested.contains(permission)) continue;
                if ((Boolean) XpReflection.callMethod(uidState, "isPermissionGranted", permission)) continue;
                Object basePermission = XpReflection.callMethod(registry, "getPermission", permission);
                XpReflection.callMethod(uidState, "grantPermission", basePermission);
            }
        }
    }

    /** Android 13+: PermissionManagerServiceImpl per-user UidPermissionState. */
    @SuppressWarnings("unchecked")
    private static void afterModern(XposedInterface.Chain chain) throws Throwable {
        List<Object> args = chain.getArgs();
        Object pkg = args.get(0);
        String packageName = packageName(pkg);
        if (!targeted(packageName)) return;

        Object pms = chain.getThisObject();
        Object packageManagerInt = XpReflection.getObjectField(pms, "mPackageManagerInt");
        Object packageState = XpReflection.callMethod(packageManagerInt, "getPackageStateInternal", packageName);
        List<String> requested = requestedPermissions(pkg);
        Object state = XpReflection.getObjectField(pms, "mState");
        Object registry = XpReflection.getObjectField(pms, "mRegistry");
        int filterUserId = (Integer) args.get(4);
        int userAll = XpReflection.getStaticIntField(UserHandle.class, "USER_ALL");
        int[] userIds = filterUserId == userAll
                ? (int[]) XpReflection.callMethod(pms, "getAllUserIds")
                : new int[]{filterUserId};
        if (userIds == null) return;
        for (int userId : userIds) {
            Object userState = XpReflection.callMethod(state, "getOrCreateUserState", userId);
            int appId = (Integer) XpReflection.callMethod(packageState, "getAppId");
            Object uidState = XpReflection.callMethod(userState, "getOrCreateUidState", appId);
            for (String permission : PACKAGE_PERMISSIONS.get(packageName)) {
                if (requested.contains(permission)) continue;
                if ((Boolean) XpReflection.callMethod(uidState, "isPermissionGranted", permission)) continue;
                Object basePermission = XpReflection.callMethod(registry, "getPermission", permission);
                XpReflection.callMethod(uidState, "grantPermission", basePermission);
            }
        }
    }

    private static String packageName(Object pkg) throws Throwable {
        try {
            return (String) XpReflection.callMethod(pkg, "getPackageName");
        } catch (NoSuchMethodException ignored) {
            return (String) XpReflection.getObjectField(pkg, "packageName");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> requestedPermissions(Object pkg) throws Throwable {
        try {
            return (List<String>) XpReflection.callMethod(pkg, "getRequestedPermissions");
        } catch (NoSuchMethodException ignored) {
            return (List<String>) XpReflection.getObjectField(pkg, "requestedPermissions");
        }
    }
}
