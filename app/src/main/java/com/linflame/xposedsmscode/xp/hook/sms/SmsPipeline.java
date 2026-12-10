package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.linflame.xposedsmscode.common.utils.SmsRoutingUtils;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.xp.hook.code.CodeWorker;
import com.linflame.xposedsmscode.xp.hook.code.ParseResult;
import com.linflame.xposedsmscode.xp.hook.code.SmsRawTableCleaner;

import java.lang.reflect.Method;

/**
 * 短信处理链：来源归一 → 快速路由 → 清理 → 解析 → 投递副作用/拦截。
 *
 * <p>契约：任何异常都必须返回 false（放行消息），绝不因为模块处理失败丢短信。</p>
 */
public final class SmsPipeline {

    private SmsPipeline() {
    }

    /**
     * @return true 表示已拦截（调用方不要再 proceed），false 表示放行
     */
    public static boolean process(Context pluginContext, Context phoneContext, Intent intent,
                                  Object inboundSmsHandler, Object receiver,
                                  SharedPreferences sp, int broadcastCompleteEvent) {
        try {
            SmsEnvelope envelope = SmsEnvelope.fromIntent(intent);
            if (!SmsRouter.shouldProcess(envelope, sp)) {
                return false;
            }

            try {
                SmsRawTableCleaner.purgeOldRawRows(phoneContext);
                SmsRawTableCleaner.purgeStaleRawRows(phoneContext);
            } catch (Throwable t) {
                XLog.e("Raw purge failed (continue parsing)", t);
            }

            SmsRoutingUtils.enrichFromHandler(intent, inboundSmsHandler);
            XLog.i("SMS_DELIVER received, parsing");

            CodeWorker worker = new CodeWorker(pluginContext, phoneContext, intent, sp);
            ParseResult parseResult = worker.parse();
            XLog.i("CodeWorker result: " + (parseResult == null ? "no code" : "code parsed"));

            if (parseResult != null && parseResult.isBlockSms()) {
                deleteRawTableAndSendMessage(phoneContext, inboundSmsHandler, receiver, intent,
                        broadcastCompleteEvent);
                XLog.i("SMS message blocked by XposedSmsCode (dispatchIntent)");
                return true;
            }
        } catch (Throwable t) {
            // fail-open：解析/拦截链路出错时放行
            XLog.e("SmsPipeline failed (message will be delivered)", t);
        }
        return false;
    }

    private static void deleteRawTableAndSendMessage(Context phoneContext, Object inboundSmsHandler,
                                                     Object receiver, Intent intent,
                                                     int broadcastCompleteEvent) {
        try {
            int rows = SmsRawTableCleaner.purgeBlockedSms(phoneContext, receiver, intent);
            XLog.i("Blocked code SMS, %d row(s) purged from SMS database", rows);
        } catch (Throwable e) {
            XLog.e("Error when purging the blocked SMS", e);
        }

        try {
            Method sendMessageMethod =
                    inboundSmsHandler.getClass().getMethod("sendMessage", int.class);
            sendMessageMethod.invoke(inboundSmsHandler, broadcastCompleteEvent);
            XLog.d("Sent EVENT_BROADCAST_COMPLETE");
        } catch (Throwable t) {
            XLog.e("Failed to send EVENT_BROADCAST_COMPLETE", t);
        }
    }
}
