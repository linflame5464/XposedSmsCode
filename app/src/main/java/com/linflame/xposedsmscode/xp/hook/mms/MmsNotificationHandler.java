package com.linflame.xposedsmscode.xp.hook.mms;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

import com.linflame.xposedsmscode.common.utils.XSPUtils;

/**
 * 短信 App 通知的统一处理入口：
 * 提取通知文本 → 用厂商适配器读原始正文 → 判重 → 转发给电话进程 →
 * 按偏好标记已读/压掉通知。
 */
public final class MmsNotificationHandler {

    private final LogSink log;
    private final MmsAppAdapter[] adapters;

    public MmsNotificationHandler(LogSink log) {
        this.log = log;
        this.adapters = new MmsAppAdapter[]{
                new OplusMmsAdapter(log),
                new MiuiMmsAdapter(log),
        };
    }

    /** 当前设备的 com.android.mms 是否属于已适配的厂商；否则保持原有通用行为 */
    public boolean isSupported() {
        return findAdapter() != null;
    }

    /**
     * @return true 表示不调用原 notify（压掉这条通知）
     */
    public boolean handle(Notification notification, String tag) {
        if (notification == null || notification.extras == null) {
            return false;
        }
        Bundle extras = notification.extras;
        String title = MmsUtils.charSequenceToString(
                extras.getCharSequence(Notification.EXTRA_TITLE));
        String text = MmsUtils.charSequenceToString(
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (TextUtils.isEmpty(text)) {
            text = MmsUtils.charSequenceToString(
                    extras.getCharSequence(Notification.EXTRA_TEXT));
        }
        String subText = MmsUtils.charSequenceToString(
                extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        String conversationTitle = MmsUtils.charSequenceToString(
                extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        String summary = MmsUtils.charSequenceToString(
                extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT));

        // 消息正文（不含按钮标题），用于判断是否与系统短信库里的短信重复
        StringBuilder messageTextBuilder = new StringBuilder();
        MmsUtils.appendPart(messageTextBuilder, text);
        MmsUtils.appendPart(messageTextBuilder, subText);
        MmsUtils.appendPart(messageTextBuilder, summary);
        String messageText = messageTextBuilder.toString().trim();

        // 通知可见的全部文本（含"复制验证码/删除信息"等按钮标题），验证码可能只在按钮里
        StringBuilder body = new StringBuilder(messageText);
        if (notification.actions != null) {
            for (Notification.Action action : notification.actions) {
                if (action != null) {
                    MmsUtils.appendPart(body, MmsUtils.charSequenceToString(action.title));
                }
            }
        }
        String fullBody = body.toString().trim();
        if (TextUtils.isEmpty(fullBody) || !MmsUtils.containsDigitRun(fullBody, 4)) {
            return false;
        }

        Context context = MmsUtils.currentApplicationContext();
        if (context == null) {
            return false;
        }

        // 通知正文可能是系统提取后的文本，原始正文（带【公司名】）在厂商自己的库里；
        // 读出来做判重和归类都更准
        MmsAppAdapter adapter = findAdapter();
        String dbBody = adapter == null ? null : adapter.readOriginalBody(context, notification, tag);
        String effectiveMessageText = TextUtils.isEmpty(dbBody) ? messageText : dbBody;
        String effectiveBody = TextUtils.isEmpty(dbBody) ? fullBody : dbBody;
        if (!MmsUtils.containsDigitRun(effectiveBody, 4)) {
            return false;
        }

        // 先判断是否真的是验证码消息，非验证码不转发、也不读偏好，省一次 DB 查询
        if (!MmsUtils.looksLikeCodeMessage(effectiveMessageText)) {
            return false;
        }

        // 普通短信由电话进程的 SMS 通道处理，这里不再转发（避免重复处理）；
        // 但「标记已读」仍要处理——短信通知是短信 App 自己发的
        boolean knownSms = MmsUtils.isKnownSmsBody(context, effectiveMessageText);
        if (!knownSms) {
            forwardToPhone(context, title, conversationTitle, effectiveBody, notification.when,
                    notification.extras);
        }

        SharedPreferences sp = MmsPrefs.load(context, log);
        if (sp == null || adapter == null) {
            return false;
        }

        boolean markRead = XSPUtils.markAsReadEnabled(sp);
        boolean delete = XSPUtils.deleteSmsEnabled(sp);
        boolean block = XSPUtils.blockSmsEnabled(sp);
        boolean suppressed = false;

        if (markRead && adapter.markRead(context, notification, tag)) {
            suppressed = true;
        }

        // 服务号消息不在系统短信库里，由适配器从对方 App 的库中删除；
        // 普通短信的删除交给电话进程的 OperateSmsAction（先已读、后删除）
        if ((delete || block) && !knownSms) {
            if (adapter.deleteMessage(context, notification, tag)) {
                log.log(Log.INFO, "Deleted mms service message, notification suppressed");
                suppressed = true;
            }
        }

        if (block) {
            // 拦截开启：普通短信根本到不了短信 App；服务号消息已尽量删除，通知一律压掉
            log.log(Log.INFO, "Suppressed mms code notification (SMS blocking enabled)");
            suppressed = true;
        }
        return suppressed;
    }

    private void forwardToPhone(Context context, String title, String conversationTitle,
                                String body, long when, Bundle extras) {
        String sender = !TextUtils.isEmpty(title) ? title : conversationTitle;
        if (TextUtils.isEmpty(sender)) {
            sender = MmsConst.PACKAGE;
        }
        try {
            Intent intent = new Intent(MmsConst.ACTION_CODE).setPackage(MmsConst.PHONE_PACKAGE);
            intent.putExtra("sender", sender);
            intent.putExtra("body", body);
            MmsUtils.SubInfo subInfo = MmsUtils.resolveSubInfo(extras);
            int subId = subInfo.subId;
            int simSlot = MmsUtils.slotOf(subId);
            log.log(Log.INFO, "mms subId=" + subId + " slot=" + simSlot
                    + " source=" + subInfo.source);
            if (subId >= 0) {
                intent.putExtra("subId", subId);
            }
            if (simSlot >= 0) {
                intent.putExtra("simSlot", simSlot);
            }
            intent.putExtra("time", when > 0 ? when : System.currentTimeMillis());
            context.sendBroadcast(intent);
            log.log(Log.INFO, "Forwarded mms notification code candidate: sender=" + sender);
        } catch (Throwable t) {
            log.log(Log.WARN, "Failed to forward mms notification: " + t.getMessage());
        }
    }

    private MmsAppAdapter findAdapter() {
        for (MmsAppAdapter adapter : adapters) {
            if (adapter.matches()) {
                return adapter;
            }
        }
        return null;
    }
}
