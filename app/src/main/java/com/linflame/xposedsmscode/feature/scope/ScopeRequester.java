package com.linflame.xposedsmscode.feature.scope;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;

import com.linflame.xposedsmscode.core.constant.PrefConst;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

/**
 * 通过 libxposed service 向框架申请模块作用域。
 *
 * <p>旧版本只靠静态 scope.list：模块新增作用域包后，LSPosed 不会自动补上，
 * 需要用户手动勾选或重启。现在 App 启动时检查当前作用域，缺什么就申请什么。</p>
 */
public final class ScopeRequester {

    private static final String TAG = "XSmsCode-Scope";

    /** system_server、电话进程、厂商短信 App（OPPO/一加与小米） */
    private static final List<String> REQUIRED = Arrays.asList(
            "system", "com.android.phone", "com.android.mms");

    private static final String KEY_LAST_REQUEST = "pref_scope_request_time";
    /** 请求被忽略/失败时不至于每次启动都弹 */
    private static final long COOLDOWN_MS = 10 * 60 * 1000L;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private static final ScopeSession<XposedService> SESSION = new ScopeSession<>();

    private ScopeRequester() {
    }

    /** 当前模块作用域（含系统框架伪包 system，调用方自行过滤）。 */
    public static List<String> currentScope() {
        return SESSION.snapshot();
    }

    public static void register(Context context) {
        final Context app = context.getApplicationContext();
        try {
            XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
                @Override
                public void onServiceBind(@NonNull XposedService service) {
                    SESSION.bind(service);
                    EXECUTOR.execute(() -> requestMissing(app, service));
                }

                @Override
                public void onServiceDied(@NonNull XposedService service) {
                    SESSION.died(service);
                    Log.w(TAG, "Xposed service died");
                }
            });
            Log.i(TAG, "Scope listener registered");
        } catch (Throwable t) {
            Log.w(TAG, "Failed to register scope listener", t);
        }
    }

    private static void requestMissing(Context context, XposedService service) {
        try {
            // This is the bound service's version, not the module interface's default version.
            int api = service.getApiVersion();
            if (!SESSION.accepts(service, api)) {
                Log.w(TAG, "Ignoring stale or unsupported scope service, API " + api);
                return;
            }
            List<String> current = service.getScope();
            if (!SESSION.update(service, api, current)) return;
            List<String> missing = new ArrayList<>();
            for (String pkg : REQUIRED) {
                if (!current.contains(pkg)) {
                    missing.add(pkg);
                }
            }
            Log.i(TAG, "current scope=" + current + ", missing=" + missing);
            if (missing.isEmpty() || !cooldownElapsed(context) || !SESSION.accepts(service, api)) {
                return;
            }
            service.requestScope(missing, new XposedService.OnScopeEventListener() {
                @Override
                public void onScopeRequestApproved(@NonNull List<String> approved) {
                    Log.i(TAG, "Scope request approved: " + approved);
                    List<String> merged = new ArrayList<>(current);
                    for (String pkg : approved) {
                        if (!merged.contains(pkg)) merged.add(pkg);
                    }
                    SESSION.update(service, api, merged);
                }

                @Override
                public void onScopeRequestFailed(@NonNull String message) {
                    Log.w(TAG, "Scope request failed: " + message);
                }
            });
            markRequested(context);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to request scope", t);
        }
    }

    private static boolean cooldownElapsed(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
            long last = sp.getLong(KEY_LAST_REQUEST, 0L);
            return System.currentTimeMillis() - last > COOLDOWN_MS;
        } catch (Throwable t) {
            return true;
        }
    }

    private static void markRequested(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
            sp.edit().putLong(KEY_LAST_REQUEST, System.currentTimeMillis()).apply();
        } catch (Throwable ignored) {
        }
    }
}
