package com.linflame.xposedsmscode.xp.hook.mms;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import com.linflame.xposedsmscode.core.prefs.PrefBridge;
import com.linflame.xposedsmscode.xp.hook.sms.SmsParseWorker;

/**
 * 电话进程这一侧的桥：接收短信 App 转发的验证码候选，
 * 复用 CodeWorker 的复制/自动输入/记录/通知链路。
 */
public final class MmsCodeBridge {

    private static volatile boolean sRegistered;

    private MmsCodeBridge() {
    }

    public static void register(Context phoneContext, Context pluginContext, LogSink log) {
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
                    String from = null;
                    if (Build.VERSION.SDK_INT >= 34) {
                        try {
                            from = getSentFromPackage();
                        } catch (Throwable ignored) {
                        }
                    }
                    if (from != null && !MmsConst.PACKAGE.equals(from)
                            && !"com.android.shell".equals(from)) {
                        log.log(Log.WARN, "mms code broadcast ignored (from " + from + ")");
                        return;
                    }
                    String sender = intent.getStringExtra("sender");
                    String body = intent.getStringExtra("body");
                    long time = intent.getLongExtra("time", 0L);
                    if (TextUtils.isEmpty(body)) {
                        return;
                    }
                    int subId = intent.getIntExtra("subId", -1);
                    int simSlot = intent.getIntExtra("simSlot", -1);
                    runWorker(phoneContext, pluginContext, sender, body, time, subId, simSlot, log);
                }
            };
            IntentFilter filter = new IntentFilter(MmsConst.ACTION_CODE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                phoneContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                phoneContext.registerReceiver(receiver, filter);
            }
            sRegistered = true;
            log.log(Log.INFO, "Registered mms code receiver in phone process");
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to register mms code receiver: " + t.getMessage());
        }
    }

    private static void runWorker(Context phoneContext, Context pluginContext, String sender,
                                  String body, long time, int subId, int simSlot, LogSink log) {
        int effectiveSubId = subId;
        int effectiveSlot = simSlot;
        if (effectiveSubId < 0) {
            try {
                effectiveSubId = android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId();
                effectiveSlot = android.telephony.SubscriptionManager.getSlotIndex(effectiveSubId);
            } catch (Throwable ignored) {
            }
        }
        final Integer workerSubId = effectiveSubId >= 0 ? effectiveSubId : null;
        final Integer workerSlot = effectiveSlot >= 0 ? effectiveSlot : null;
        final String safeSender = TextUtils.isEmpty(sender) ? MmsConst.PACKAGE : sender;
        new Thread(() -> {
            try {
                SharedPreferences sp = PrefBridge.loadPreferences(phoneContext);
                SmsParseWorker worker = new SmsParseWorker(pluginContext, phoneContext, safeSender, body,
                        time > 0 ? time : System.currentTimeMillis(), workerSubId, workerSlot, sp);
                worker.parse();
            } catch (Throwable t) {
                log.log(Log.ERROR, "mms code worker failed: " + t);
            }
        }, "xsmscode-mms").start();
    }
}
