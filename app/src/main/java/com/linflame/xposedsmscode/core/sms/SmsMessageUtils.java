package com.linflame.xposedsmscode.core.sms;

import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

public final class SmsMessageUtils {

    private SmsMessageUtils() {
    }

    /** Decode PDUs once. The initial date is the carrier timestamp, not the local record time. */
    public static SmsMsg decode(Context context, Intent intent) {
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (parts == null || parts.length == 0 || parts[0] == null) return null;
        String sender = parts[0].getDisplayOriginatingAddress();
        if (sender == null || sender.isEmpty()) return null;
        StringBuilder body = new StringBuilder();
        for (SmsMessage part : parts) {
            if (part == null || !sender.equals(part.getDisplayOriginatingAddress())) return null;
            String text = part.getDisplayMessageBody();
            if (text == null) return null;
            body.append(text);
        }
        int sub = SmsRoutingUtils.readSubId(intent);
        int slot = SmsRoutingUtils.resolveSlot(context, sub, intent);
        SmsMsg decoded = SmsMsg.fromParts(sender, body.toString(), sub >= 0 ? sub : null, slot >= 0 ? slot : null);
        decoded.setDate(parts[0].getTimestampMillis());
        return decoded;
    }

}
