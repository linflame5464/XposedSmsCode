package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Intent;
import android.provider.Telephony;

/**
 * 统一封装一条待处理的短信来源。
 *
 * 保留来源用于限制副作用。服务号候选不能触发系统收件箱操作。
 */
public final class SmsEnvelope {

    public enum Source {
        INTENT,
        PARTS,
        MMS,
    }

    private final Source source;
    private final Intent intent;
    private final String sender;
    private final String body;
    private final long timestamp;
    private final Integer subId;
    private final Integer simSlot;

    private SmsEnvelope(Source source, Intent intent, String sender, String body,
                        long timestamp, Integer subId, Integer simSlot) {
        this.source = source;
        this.intent = intent;
        this.sender = sender;
        this.body = body;
        this.timestamp = timestamp;
        this.subId = subId;
        this.simSlot = simSlot;
    }

    public static SmsEnvelope fromIntent(Intent intent) {
        return new SmsEnvelope(
                Source.INTENT,
                intent != null ? new Intent(intent) : null,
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

    public static SmsEnvelope fromMms(String sender, String body, long timestamp,
                                      Integer subId, Integer simSlot) {
        return new SmsEnvelope(Source.MMS, null, sender, body, timestamp, subId, simSlot);
    }

    public boolean isDeliverAction() {
        return source == Source.INTENT && intent != null
                && Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(intent.getAction());
    }

    public Source getSource() {
        return source;
    }

    Intent getIntent() {
        return intent;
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
