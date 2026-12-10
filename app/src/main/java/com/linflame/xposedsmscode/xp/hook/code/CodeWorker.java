package com.linflame.xposedsmscode.xp.hook.code;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.AutoInputAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.CancelNotifyAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.CopyToClipboardAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.KillMeAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.NotifyAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.OperateSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.RecordSmsAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.SmsParseAction;
import com.linflame.xposedsmscode.xp.hook.code.action.impl.ToastAction;
import com.linflame.xposedsmscode.xp.hook.sms.MessageSink;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.TimeUnit;

import android.content.SharedPreferences;

public class CodeWorker {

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

    public CodeWorker(Context pluginContext, Context phoneContext, Intent smsIntent) {
        this(pluginContext, phoneContext, smsIntent, com.linflame.xposedsmscode.common.utils.PrefBridge.loadPreferences(phoneContext != null ? phoneContext : pluginContext));
    }

    public CodeWorker(Context pluginContext, Context phoneContext, Intent smsIntent, SharedPreferences sp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        xsp = (sp != null) ? sp : com.linflame.xposedsmscode.common.utils.PrefBridge.loadPreferences(phoneContext != null ? phoneContext : pluginContext);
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
    public CodeWorker(Context pluginContext, Context phoneContext, String sender, String body,
                      long timestampMillis, Integer subId, Integer simSlot, SharedPreferences sp) {
        mPluginContext = pluginContext;
        mPhoneContext = phoneContext;
        xsp = (sp != null) ? sp : com.linflame.xposedsmscode.common.utils.PrefBridge.loadPreferences(phoneContext != null ? phoneContext : pluginContext);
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

        SmsParseAction smsParseAction = new SmsParseAction(mPluginContext, mPhoneContext, null, xsp);
        if (mFromParts) {
            smsParseAction.setSmsParts(mPartsSender, mPartsBody, mPartsTimestamp, mPartsSubId, mPartsSimSlot);
        } else {
            smsParseAction.setSmsIntent(mSmsIntent);
        }
        ScheduledFuture<Bundle> smsParseFuture = mScheduledExecutor.schedule(smsParseAction, 0, TimeUnit.MILLISECONDS);

        final SmsMsg smsMsg;
        try {
            Bundle parseBundle = smsParseFuture.get(PARSE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (parseBundle == null) {
                // the SMS message doesn't contain verification code
                return null;
            }

            boolean duplicated = parseBundle.getBoolean(SmsParseAction.SMS_DUPLICATED, false);
            if (duplicated) {
                return buildParseResult();
            }

            smsMsg = parseBundle.getParcelable(SmsParseAction.SMS_MSG);
        } catch (TimeoutException e) {
            // fail-open：解析卡住时放行短信，避免因为模块处理慢而丢消息
            smsParseFuture.cancel(true);
            XLog.e("SmsParseAction timeout after " + PARSE_TIMEOUT_MS + "ms, deliver without blocking", e);
            return null;
        } catch (Exception e) {
            XLog.e("Error occurs when get SmsParseAction call value", e);
            return null;
        }


        MessageSink.dispatch(mPluginContext, mPhoneContext, smsMsg, xsp, mScheduledExecutor, mUIHandler);

        return buildParseResult();
    }

    private ParseResult buildParseResult() {
        ParseResult parseResult = new ParseResult();
        parseResult.setBlockSms(XSPUtils.blockSmsEnabled(xsp));
        return parseResult;
    }
}
