package com.linflame.xposedsmscode.common.utils;

import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;


public class XLog {

    private static final String LOG_TAG = BuildConfig.LOG_TAG;
    private static int sLogLevel = BuildConfig.LOG_LEVEL;

    /**
     * 是否把日志同时写一份到 LSPosed 的日志面板（tag=LSPosed-Bridge）。
     *
     * <p>默认关闭：只写一个 tag，避免同一个进程里出现两行重复日志、
     * 也降低被 ROM 的 logd 节流丢掉的可能。</p>
     *
     * <p>由「Verbose logging」开关（PrefConst.KEY_VERBOSE_LOG_MODE）决定，
     * 开启后恢复双写，方便在 LSPosed 面板里排查。</p>
     */
    private static volatile boolean sLogToXposed = false;

    private XLog() {
    }

    private static void log(int priority, String message, Object... args) {
        if (priority < sLogLevel)
            return;

        message = String.format(message, args);

        if (args.length > 0 && args[args.length - 1] instanceof Throwable) {
            Throwable throwable = (Throwable) args[args.length - 1];
            String stacktraceStr = Log.getStackTraceString(throwable);
            message += '\n' + stacktraceStr;
        }

        // 默认只写这一个 tag
        Log.println(priority, LOG_TAG, message);

        // 开了详细日志模式才同时写到 LSPosed 面板
        if (sLogToXposed && BuildConfig.LOG_TO_XPOSED) {
            Log.println(priority, "LSPosed-Bridge", LOG_TAG + ": " + message);
        }
    }

    public static void v(String message, Object... args) {
        log(Log.VERBOSE, message, args);
    }

    public static void d(String message, Object... args) {
        log(Log.DEBUG, message, args);
    }

    public static void i(String message, Object... args) {
        log(Log.INFO, message, args);
    }

    public static void w(String message, Object... args) {
        log(Log.WARN, message, args);
    }

    public static void e(String message, Object... args) {
        log(Log.ERROR, message, args);
    }

    public static void setLogLevel(int logLevel) {
        sLogLevel = logLevel;
    }

    /**
     * 是否同时把日志写到 LSPosed 面板。由「Verbose logging」开关控制。
     */
    public static void setLogToXposed(boolean enabled) {
        sLogToXposed = enabled;
    }
}
