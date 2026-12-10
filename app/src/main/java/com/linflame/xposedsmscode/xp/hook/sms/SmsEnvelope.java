package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Intent;
import android.provider.Telephony;

/**
 * 统一封装一条待处理的短信来源。
 *
 * <p>目前有两条通道：{@code SMS_DELIVER} Intent（正常短信）和厂商云短信直接写 Provider
 * （由 {@code ContentProvider$Transport#insert} 兜底）。后续统一走这里，避免在 hook
 * 里到处判断来源。</p>
 */
public final class SmsEnvelope {

    public enum Source {
        INTENT,
        PARTS,
    }

    private final Source source;
    private final String action;
    private final String sender;
    private final String body;
    private final long timestamp;
    private final Integer subId;
    private final Integer simSlot;

    private SmsEnvelope(Source source, String action, String sender, String body,
                        long timestamp, Integer subId, Integer simSlot) {
        this.source = source;
        this.action = action;
        this.sender = sender;
        this.body = body;
        this.timestamp = timestamp;
        this.subId = subId;
        this.simSlot = simSlot;
    }

    public static SmsEnvelope fromIntent(Intent intent) {
        return new SmsEnvelope(
                Source.INTENT,
                intent != null ? intent.getAction() : null,
                null,
                null,
                0L,
                null,
                null
        );
    }

    public static SmsEnvelope fromParts(String sender, String body, long timestamp,
                                        Integer subId, Integer simSlot) {
        return new SmsEnvelope(Source.PARTS, null, sender, body, timestamp, subId, simSlot);
    }

    public boolean isDeliverAction() {
        return source == Source.INTENT
                && Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(action);
    }

    public Source getSource() {
        return source;
    }

    public String getAction() {
        return action;
    }

    public String getSender() {
        return sender;
    }

    public String getBody() {
        return body;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public Integer getSubId() {
        return subId;
    }

    public Integer getSimSlot() {
        return simSlot;
    }
}
