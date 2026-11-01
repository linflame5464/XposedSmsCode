package com.linflame.xposedsmscode.common.utils;

import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsMessageUtils {

    private static final int SMS_CHARACTER_LIMIT = 160;

    private SmsMessageUtils() {
    }

    public static SmsMessage[] fromIntent(Intent intent) {
        return Telephony.Sms.Intents.getMessagesFromIntent(intent);
    }

    public static long getTimestampMillis(Intent intent) {
        try {
            SmsMessage[] parts = fromIntent(intent);
            if (parts != null && parts.length > 0 && parts[0] != null) {
                long timestamp = parts[0].getTimestampMillis();
                if (timestamp > 0) return timestamp;
            }
        } catch (Throwable ignored) {
        }
        return System.currentTimeMillis();
    }

    public static String getMessageBody(SmsMessage[] messageParts) {
        if (messageParts.length == 1) {
            return messageParts[0].getDisplayMessageBody();
        } else {
            StringBuilder sb = new StringBuilder(SMS_CHARACTER_LIMIT * messageParts.length);
            for (SmsMessage messagePart : messageParts) {
                sb.append(messagePart.getDisplayMessageBody());
            }
            return sb.toString();
        }
    }

}
