package com.linflame.xposedsmscode.xp.hook.permission;

import android.os.Binder;

import com.linflame.xposedsmscode.core.log.XLog;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;

/**
 * 保留原项目在 InputManagerService 中临时清理调用身份的兼容处理，
 * 使旧系统的自动输入与 Android 13+ 使用同一条输入路径。
 */
public final class InputManagerServiceHooks {

    private static final String CLASS_INPUT_MANAGER_SERVICE = "com.android.server.input.InputManagerService";

    private InputManagerServiceHooks() {
    }

    public static void start(ClassLoader classLoader, XposedInterface xposed) {
        try {
            Class<?> type = Class.forName(CLASS_INPUT_MANAGER_SERVICE, false, classLoader);
            int hooked = 0;
            for (Method method : type.getDeclaredMethods()) {
                String name = method.getName();
                if (!name.startsWith("injectInput") && !name.contains("injectInputEvent")) continue;
                xposed.hook(method).intercept(chain -> {
                    long token = Binder.clearCallingIdentity();
                    try {
                        return chain.proceed();
                    } finally {
                        Binder.restoreCallingIdentity(token);
                    }
                });
                hooked++;
            }
            XLog.i("Hooked InputManagerService inject methods: %d", hooked);
        } catch (Throwable t) {
            XLog.e("Failed to hook InputManagerService", t);
        }
    }
}
