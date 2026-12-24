package com.linflame.xposedsmscode.xp.hook.code;

import android.content.Context;
import android.net.Uri;
import android.os.Binder;
import android.provider.Telephony;

import java.lang.reflect.Field;
import java.util.regex.Pattern;

/**
 * Accept only an unambiguous selector supplied by the current system delivery.
 * Age, sender, partial body and inbox copies do not establish ownership. Android
 * itself handles pending multipart messages, reboot recovery and historical rows.
 */
public final class SmsRawTableCleaner {
    private static final Pattern SINGLE_ID = Pattern.compile("\\s*_id\\s*=\\s*\\?\\s*", Pattern.CASE_INSENSITIVE);

    private SmsRawTableCleaner() {}

    public static boolean purgeBlockedSms(Context context, Object receiver) throws IllegalAccessException {
        if (context == null || receiver == null) return false;
        Object clause = field(receiver, "mDeleteWhere");
        Object args = field(receiver, "mDeleteWhereArgs");
        if (!(clause instanceof String where) || !(args instanceof String[] values)) return false;
        String[] snapshot = values.clone();
        if (!isSingleDelivery(where, snapshot)) return false;
        Uri raw = Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, "raw");
        long token = Binder.clearCallingIdentity();
        try {
            return context.getContentResolver().delete(raw, where, snapshot) == 1;
        } finally {
            Binder.restoreCallingIdentity(token);
        }
    }

    static boolean isSingleDelivery(String where, String[] args) {
        if (where == null || args == null || args.length != 1 || args[0] == null) return false;
        if (!SINGLE_ID.matcher(where).matches()) return false;
        try {
            long id = Long.parseLong(args[0]);
            return id > 0 && Long.toString(id).equals(args[0]);
        } catch (NumberFormatException invalidId) {
            return false;
        }
    }

    private static Object field(Object target, String name) throws IllegalAccessException {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // Unknown layout is not permission to fall back to matching arbitrary rows.
            }
        }
        return null;
    }
}
