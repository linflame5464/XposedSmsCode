package com.linflame.xposedsmscode.xp.hook.mms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.xp.hook.sms.SmsEnvelope;
import com.linflame.xposedsmscode.xp.hook.sms.SmsExecutors;
import com.linflame.xposedsmscode.xp.hook.sms.SmsPipeline;

/**
 * 电话进程这一侧的桥：接收短信 App 转发的验证码候选，
 * 与标准短信共用 SmsPipeline，不在广播线程等待解析。
 */
public final class MmsCodeBridge {

    private static volatile boolean sRegistered;

    private MmsCodeBridge() {
    }

    public static void register(Context phoneContext, Context pluginContext, LogSink log) {
        if (!ModulePlatform.supportsIntegration()) return;
        if (sRegistered || phoneContext == null) {
            return;
        }
        try {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null || !MmsConst.ACTION_CODE.equals(intent.getAction())) {
                        return;
                    }
                    try {
                        if (Build.VERSION.SDK_INT >= 34 && !MmsConst.PACKAGE.equals(getSentFromPackage())) return;
                        String sender = intent.getStringExtra("sender");
                        String body = intent.getStringExtra("body");
                        if (TextUtils.isEmpty(body)) return;
                        int sub = intent.getIntExtra("subId", -1);
                        int slot = intent.getIntExtra("simSlot", -1);
                        SmsEnvelope input = SmsEnvelope.fromMms(TextUtils.isEmpty(sender) ? MmsConst.PACKAGE : sender,
                                body, intent.getLongExtra("time", 0L), sub >= 0 ? sub : null, slot >= 0 ? slot : null);
                        SmsExecutors.bridge(() -> {
                            try {
                                SharedPreferences prefs = PrefBridge.loadPreferences(phoneContext);
                                SmsPipeline.process(pluginContext, phoneContext, input, prefs, null);
                            } catch (Throwable error) {
                                log.log(Log.WARN, "MMS processing skipped");
                            }
                        });
                    } catch (RuntimeException ignored) {
                        log.log(Log.WARN, "MMS candidate rejected");
                    }
                }
            };
            IntentFilter filter = new IntentFilter(MmsConst.ACTION_CODE);
            ContextCompat.registerReceiver(phoneContext, receiver, filter, android.Manifest.permission.RECEIVE_SMS,
                    null, ContextCompat.RECEIVER_EXPORTED);
            sRegistered = true;
            log.log(Log.INFO, "Registered mms code receiver in phone process");
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to register mms code receiver");
        }
    }

}
