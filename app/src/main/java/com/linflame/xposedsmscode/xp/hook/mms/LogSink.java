package com.linflame.xposedsmscode.xp.hook.mms;

/** 短信 App hook 的日志出口，由 ModernHookEntry 接到模块自己的 log 上 */
public interface LogSink {

    void log(int priority, String message);
}
