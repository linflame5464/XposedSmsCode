package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.xp.hook.code.ParseResult;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 解析工作线程：在后台线程池解析短信，超时按“未识别到验证码”放行，
 * 解析结果交给 {@link MessageSink} 处理副作用。
 */
public final class SmsParseWorker {

    /** 解析超时（毫秒）：超时按未识别到验证码处理，绝不阻塞短信投递。 */
    private static final long PARSE_TIMEOUT_MS = 3000L;

    private final Context mPhoneContext;
    private final Context mPluginContext;
    private final SharedPreferences xsp;
    private final Intent mSmsIntent;

    // 非 Intent 通道（厂商云短信直接写 Provider）
    private final boolean mFromParts;
    private final String mPartsSender;
    private final String mPartsBody;
    private final long mPartsTimestamp;
    private final Integer mPartsSubId;
    private final Integer mPartsSimSlot;

    private final Handler mUIHandler;
    private final ScheduledExecutorService mScheduledExecutor;

    public SmsParseWorker(Context pluginContext, Context phoneContext, Intent smsIntent) {
        this(pluginContext, phoneContext, smsIntent,
                PrefBridge.loadPreferences(phoneContext != null ? phoneContext : pluginContext));
    }

    public SmsParseWorker(Context pluginContext, Context phoneContext, Intent smsIntent,
                          SharedPreferences sp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        xsp = (sp != null) ? sp : PrefBridge.loadPreferences(
                phoneContext != null ? phoneContext : pluginContext);
        mSmsIntent = smsIntent;

        mFromParts = false;
        mPartsSender = null;
        mPartsBody = null;
        mPartsTimestamp = 0L;
        mPartsSubId = null;
        mPartsSimSlot = null;

        mUIHandler = new Handler(Looper.getMainLooper());
        mScheduledExecutor = Executors.newSingleThreadScheduledExecutor();
    }

    /**
     * 没有 SMS_DELIVER Intent 的通道（部分厂商的副卡云短信由短信 App 直接写 Provider）。
     */
    public SmsParseWorker(Context pluginContext, Context phoneContext, String sender, String body,
                          long timestampMillis, Integer subId, Integer simSlot,
                          SharedPreferences sp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        xsp = (sp != null) ? sp : PrefBridge.loadPreferences(
                phoneContext != null ? phoneContext : pluginContext);
        mSmsIntent = null;

        mFromParts = true;
        mPartsSender = sender;
        mPartsBody = body;
        mPartsTimestamp = timestampMillis;
        mPartsSubId = subId;
        mPartsSimSlot = simSlot;

        mUIHandler = new Handler(Looper.getMainLooper());
        mScheduledExecutor = Executors.newSingleThreadScheduledExecutor();
    }

    public ParseResult parse() {
        if (!XSPUtils.isEnabled(xsp)) {
            XLog.i("XposedSmsCode disabled, exiting");
            return null;
        }

        boolean verboseLog = XSPUtils.isVerboseLogMode(xsp);
        // 文件日志常开；这里只决定 logcat 的详细程度
        if (verboseLog) {
            XLog.setLogLevel(Log.VERBOSE);
        } else {
            XLog.setLogLevel(BuildConfig.LOG_LEVEL);
        }

        Future<SmsParser.Parsed> future = mScheduledExecutor.submit(
                () -> mFromParts
                        ? SmsParser.parseParts(mPluginContext, mPhoneContext, mPartsSender,
                                mPartsBody, mPartsTimestamp, mPartsSubId, mPartsSimSlot, xsp)
                        : SmsParser.parseIntent(mPluginContext, mPhoneContext, mSmsIntent, xsp)
        );

        final SmsParser.Parsed parsed;
        try {
            parsed = future.get(PARSE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            // fail-open：解析卡住时放行短信，避免因为模块处理慢而丢消息
            future.cancel(true);
            XLog.e("SmsParser timeout after " + PARSE_TIMEOUT_MS + "ms, deliver without blocking", e);
            return null;
        } catch (Exception e) {
            XLog.e("Error occurs when parsing SMS", e);
            return null;
        }

        if (parsed == null) {
            // the SMS message doesn't contain verification code
            return null;
        }
        if (parsed.duplicated) {
            return buildParseResult();
        }

        MessageSink.dispatch(mPluginContext, mPhoneContext, parsed.msg, xsp,
                mScheduledExecutor, mUIHandler);

        return buildParseResult();
    }

    private ParseResult buildParseResult() {
        ParseResult parseResult = new ParseResult();
        parseResult.setBlockSms(XSPUtils.blockSmsEnabled(xsp));
        return parseResult;
    }
}
