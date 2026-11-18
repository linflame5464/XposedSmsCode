package com.linflame.xposedsmscode.xp.hook.code;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.TextUtils;

import com.linflame.xposedsmscode.common.utils.XLog;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * 验证码短信被成功拦截后，负责把它从短信数据库里彻底清除。
 *
 * <p>短信在派发（SMS_DELIVER）之前会先写入 Telephony 的 {@code raw} 表，
 * 系统在开机时由 {@code SmsBroadcastUndelivered} 扫描该表并重新派发所有
 * {@code deleted != 1} 的记录。如果拦截后只压掉广播、没有清理 raw 表，
 * 这些短信就会在下次开机的瞬间被全部重新派发，于是所有历史验证码
 * 一次性“疯狂冲出来”。</p>
 *
 * <p>因此本类做三件事：</p>
 * <ol>
 *     <li>拦截成功时，按系统自己给出的删除条件（{@code mDeleteWhere}）删除 raw 记录；</li>
 *     <li>条件拿不到（部分 ROM 改了字段名）时，按短信内容在 raw 表里兜底匹配删除；</li>
 *     <li>手机进程启动时以及最多每 24 小时清理一次 3 天前的 raw 表记录，
 *     避免 raw 表长期积累；已经处理过的短信由 {@link ProcessedSmsStore}
 *     指纹跳过，不再按验证码内容提前删除。</li>
 * </ol>
 *
 * <p>注意：这里只使用普通的反射与 ContentResolver，不依赖 Xposed API，
 * 因此同时适用于旧版 Xposed 入口与新版 LibXposed 入口。</p>
 */
public final class SmsRawTableCleaner {

    /** content://sms/raw —— 短信落库前的原始缓存表 */
    private static final Uri RAW_CONTENT_URI = Uri.withAppendedPath(Telephony.Sms.CONTENT_URI, "raw");

    private static final String COL_ID = "_id";
    private static final String COL_ADDRESS = "address";
    private static final String COL_BODY = "body";
    /** HyperOS/MIUI 的 raw 表把正文放在 message_body，没有 body 列。 */
    private static final String COL_BODY_ALT = "message_body";
    private static final String COL_DATE = "date";
    private static final String COL_READ = "read";
    private static final String COL_DELETED = "deleted";

    /** 按「同号码 + 时间接近」兜底匹配时允许的偏差 */
    private static final long RAW_TIME_MATCH_WINDOW_MS = 15 * 1000L;

    /** 清理收件箱副本时，只匹配最近 2 分钟内收到的短信，避免误删内容相同的旧短信 */
    private static final long INBOX_MATCH_WINDOW_MS = 2 * 60 * 1000L;

    /** 按内容兜底匹配时，raw 行文本短于该长度则要求完全相等，避免误删 */
    private static final int MIN_FUZZY_BODY_LENGTH = 6;

    /** raw 表只保留最近 3 天，避免长期积累 */
    private static final long RAW_MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000;
    private static final long RAW_CLEAN_INTERVAL_MS = 24L * 60 * 60 * 1000;

    /**
     * 已经派发过的 raw 记录最多留 30 分钟：正常短信几秒内就会派发完，
     * 超过这个时间还没被系统删掉的，基本是拦截后没能清干净的残留。
     */
    private static final long RAW_STALE_AGE_MS = 30L * 60 * 1000L;
    private static final long RAW_STALE_INTERVAL_MS = 60L * 60 * 1000L;
    private static final Object RAW_CLEAN_LOCK = new Object();
    private static long sLastRawCleanMs = 0L;
    private static long sLastStaleCleanMs = 0L;

    private SmsRawTableCleaner() {
    }

    // ---------------------------------------------------------------------
    // 1. 拦截成功后清理当前这条短信
    // ---------------------------------------------------------------------

    /**
     * 把被拦截的验证码短信从短信数据库中删除。
     *
     * @param context     手机进程（com.android.phone）的 Context
     * @param smsReceiver 系统派发短信时使用的 BroadcastReceiver，
     *                    正常情况下带有 mDeleteWhere / mDeleteWhereArgs 字段
     * @param intent      SMS_DELIVER 的 Intent，用于兜底匹配
     * @return 被删除（或标记为已删除）的记录数
     */
    public static int purgeBlockedSms(Context context, Object smsReceiver, Intent intent) {
        if (context == null) {
            return 0;
        }
        int total = 0;
        long token = Binder.clearCallingIdentity();
        try {
            ContentResolver resolver = context.getContentResolver();

            // 1) 优先使用系统为这条短信准备好的删除条件，最精确
            String where = getStringField(smsReceiver, "mDeleteWhere");
            String[] whereArgs = getStringArrayField(smsReceiver, "mDeleteWhereArgs");
            if (!TextUtils.isEmpty(where)) {
                total += deleteRawRows(resolver, where, whereArgs);
            }

            // 2) 再按短信内容匹配一遍：多段短信的各个分片、以及删除条件不适配的 ROM
            //    都靠这一步兜底（已经删掉的行不会重复计数）
            total += deleteRawRowsByContent(resolver, intent);

            // 3) 拦截成功的短信不应该再出现在短信收件箱里，顺手清理副本
            total += deleteInboxCopy(resolver, intent);
        } catch (Throwable t) {
            XLog.e("Failed to purge the blocked SMS from the SMS database", t);
        } finally {
            Binder.restoreCallingIdentity(token);
        }
        return total;
    }

    // ---------------------------------------------------------------------
    // 2. 定期清理 raw 表历史数据（不按验证码特征删除）
    // ---------------------------------------------------------------------

    /**
     * 只删除 3 天前的 raw 表记录，保留最近尚未派发的短信。
     * 已处理短信的去重由 {@link ProcessedSmsStore} 指纹负责，不再按内容删除。
     */
    public static int purgeOldRawRows(Context context) {
        if (context == null) return 0;
        long now = System.currentTimeMillis();
        synchronized (RAW_CLEAN_LOCK) {
            if (now - sLastRawCleanMs < RAW_CLEAN_INTERVAL_MS) {
                return 0;
            }
            sLastRawCleanMs = now;
        }

        int rows = 0;
        long token = Binder.clearCallingIdentity();
        try {
            ContentResolver resolver = context.getContentResolver();
            List<String> ids = new ArrayList<>();
            long before = now - RAW_MAX_AGE_MS;
            Cursor cursor = queryRawRows(resolver, new String[]{COL_ID, COL_DATE});
            if (cursor != null) {
                try {
                    int idIndex = cursor.getColumnIndex(COL_ID);
                    int dateIndex = cursor.getColumnIndex(COL_DATE);
                    while (cursor.moveToNext()) {
                        if (dateIndex < 0) continue;
                        long date = cursor.getLong(dateIndex);
                        if (date > 0 && date < 100000000000L) date *= 1000L;
                        if (date <= 0 || date >= before) continue;
                        String id = idIndex >= 0 ? cursor.getString(idIndex) : null;
                        if (!TextUtils.isEmpty(id)) ids.add(id);
                    }
                } finally {
                    cursor.close();
                }
            }
            if (!ids.isEmpty()) {
                rows = deleteRawRows(resolver, buildIdSelection(ids.size()), ids.toArray(new String[0]));
                XLog.i("Purged %d raw SMS row(s) older than 3 days", rows);
            }
        } catch (Throwable t) {
            XLog.w("Purge old raw SMS rows failed: %s", t.getMessage());
        } finally {
            Binder.restoreCallingIdentity(token);
        }
        return rows;
    }

    /**
     * 清理「已经派发过、但没被系统删掉」的 raw 残留（超过 30 分钟）。
     *
     * <p>只在确实有新短信到达时调用：此时开机补发早已结束，
     * 老记录不可能是待派发短信，删掉是安全的。</p>
     */
    public static int purgeStaleRawRows(Context context) {
        if (context == null) return 0;
        long now = System.currentTimeMillis();
        synchronized (RAW_CLEAN_LOCK) {
            if (now - sLastStaleCleanMs < RAW_STALE_INTERVAL_MS) {
                return 0;
            }
            sLastStaleCleanMs = now;
        }

        int rows = 0;
        long token = Binder.clearCallingIdentity();
        try {
            ContentResolver resolver = context.getContentResolver();
            List<String> ids = new ArrayList<>();
            long before = now - RAW_STALE_AGE_MS;
            Cursor cursor = queryRawRows(resolver, null);
            if (cursor != null) {
                try {
                    int idIndex = cursor.getColumnIndex(COL_ID);
                    int dateIndex = cursor.getColumnIndex(COL_DATE);
                    while (cursor.moveToNext()) {
                        if (dateIndex < 0 || idIndex < 0) continue;
                        long date = cursor.getLong(dateIndex);
                        if (date > 0 && date < 100000000000L) date *= 1000L;
                        if (date <= 0 || date >= before) continue;
                        String id = cursor.getString(idIndex);
                        if (!TextUtils.isEmpty(id)) ids.add(id);
                    }
                } finally {
                    cursor.close();
                }
            }
            if (!ids.isEmpty()) {
                rows = deleteRawRows(resolver, buildIdSelection(ids.size()),
                        ids.toArray(new String[0]));
                XLog.i("Raw purge: matched=%d deleted=%d ids=%s", ids.size(), rows, ids);
            } else {
                XLog.d("Raw purge: no stale row matched");
            }
        } catch (Throwable t) {
            XLog.w("Purge stale raw SMS rows failed: %s", t.getMessage());
        } finally {
            Binder.restoreCallingIdentity(token);
        }
        return rows;
    }

    // ---------------------------------------------------------------------
    // 内部实现
    // ---------------------------------------------------------------------

    private static int deleteRawRowsByContent(ContentResolver resolver, Intent intent) {
        if (intent == null) {
            return 0;
        }
        List<String> ids;
        try {
            ids = findRawIdsForMessage(resolver, intent);
        } catch (Throwable t) {
            XLog.w("Match raw SMS rows by content failed: %s", t.getMessage());
            return 0;
        }
        if (ids.isEmpty()) {
            return 0;
        }
        return deleteRawRows(resolver, buildIdSelection(ids.size()), ids.toArray(new String[0]));
    }

    private static List<String> findRawIdsForMessage(ContentResolver resolver, Intent intent) {
        List<String> ids = new ArrayList<>();
        List<String> addresses = new ArrayList<>();
        String fullBody = joinMessageBody(intent, addresses);
        long smsTimestamp = com.linflame.xposedsmscode.common.utils.SmsMessageUtils
                .getTimestampMillis(intent);

        // 不要写死列名：各 ROM 的 raw 表结构不同（HyperOS 用 message_body）。
        // 直接取全部列再按存在的列名取值。
        Cursor cursor = queryRawRows(resolver, null);
        if (cursor == null) {
            return ids;
        }
        try {
            int idIndex = cursor.getColumnIndex(COL_ID);
            int addressIndex = cursor.getColumnIndex(COL_ADDRESS);
            int dateIndex = cursor.getColumnIndex(COL_DATE);
            int bodyIndex = cursor.getColumnIndex(COL_BODY);
            if (bodyIndex < 0) {
                bodyIndex = cursor.getColumnIndex(COL_BODY_ALT);
            }
            while (cursor.moveToNext()) {
                String body = bodyIndex >= 0 ? cursor.getString(bodyIndex) : null;
                String address = addressIndex >= 0 ? cursor.getString(addressIndex) : null;

                boolean addressMatch = isSameAddress(address, addresses);
                if (!addressMatch) {
                    continue;
                }

                boolean matched;
                if (!TextUtils.isEmpty(fullBody) && !TextUtils.isEmpty(body)) {
                    matched = isSameBody(fullBody, body);
                } else {
                    // 正文列不可用时，退化为「同号码 + 时间接近」
                    long date = dateIndex >= 0 ? cursor.getLong(dateIndex) : 0L;
                    if (date > 0 && date < 100000000000L) {
                        date *= 1000L;
                    }
                    matched = smsTimestamp > 0 && date > 0
                            && Math.abs(date - smsTimestamp) <= RAW_TIME_MATCH_WINDOW_MS;
                }
                if (!matched) {
                    continue;
                }

                String id = idIndex >= 0 ? cursor.getString(idIndex) : null;
                if (!TextUtils.isEmpty(id)) {
                    ids.add(id);
                }
            }
        } finally {
            cursor.close();
        }
        return ids;
    }

    private static int deleteInboxCopy(ContentResolver resolver, Intent intent) {
        if (intent == null) {
            return 0;
        }
        try {
            List<String> ids = findInboxIdsForMessage(resolver, intent);
            if (ids.isEmpty()) {
                return 0;
            }
            int rows = resolver.delete(Telephony.Sms.CONTENT_URI,
                    buildIdSelection(ids.size()), ids.toArray(new String[0]));
            if (rows > 0) {
                XLog.d("Removed %d blocked SMS from the SMS inbox", rows);
            }
            return rows;
        } catch (Throwable t) {
            XLog.w("Remove blocked SMS from the inbox failed: %s", t.getMessage());
            return 0;
        }
    }

    private static List<String> findInboxIdsForMessage(ContentResolver resolver, Intent intent) {
        List<String> ids = new ArrayList<>();
        List<String> addresses = new ArrayList<>();
        String fullBody = joinMessageBody(intent, addresses);
        if (TextUtils.isEmpty(fullBody)) {
            return ids;
        }

        long since = System.currentTimeMillis() - INBOX_MATCH_WINDOW_MS;
        Cursor cursor;
        try {
            cursor = resolver.query(Telephony.Sms.CONTENT_URI,
                    new String[]{COL_ID, COL_ADDRESS, COL_BODY, COL_DATE, COL_READ},
                    COL_DATE + " >= ?",
                    new String[]{String.valueOf(since)},
                    COL_DATE + " DESC");
        } catch (Throwable t) {
            XLog.w("Query SMS inbox failed: %s", t.getMessage());
            return ids;
        }
        if (cursor == null) {
            return ids;
        }
        try {
            int idIndex = cursor.getColumnIndex(COL_ID);
            int addressIndex = cursor.getColumnIndex(COL_ADDRESS);
            int bodyIndex = cursor.getColumnIndex(COL_BODY);
            int readIndex = cursor.getColumnIndex(COL_READ);
            while (cursor.moveToNext()) {
                // 只清理刚收到、还没被用户读过的短信
                if (readIndex >= 0 && cursor.getInt(readIndex) != 0) {
                    continue;
                }
                String body = bodyIndex >= 0 ? cursor.getString(bodyIndex) : null;
                if (!isSameBody(fullBody, body)) {
                    continue;
                }
                String address = addressIndex >= 0 ? cursor.getString(addressIndex) : null;
                if (!isSameAddress(address, addresses)) {
                    continue;
                }
                String id = idIndex >= 0 ? cursor.getString(idIndex) : null;
                if (!TextUtils.isEmpty(id)) {
                    ids.add(id);
                }
            }
        } finally {
            cursor.close();
        }
        return ids;
    }

    private static String joinMessageBody(Intent intent, List<String> addresses) {
        SmsMessage[] parts;
        try {
            parts = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        } catch (Throwable t) {
            XLog.w("Read SMS parts from intent failed: %s", t.getMessage());
            return null;
        }
        if (parts == null || parts.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (SmsMessage part : parts) {
            if (part == null) {
                continue;
            }
            String body;
            try {
                body = part.getDisplayMessageBody();
            } catch (Throwable t) {
                body = null;
            }
            if (body != null) {
                sb.append(body);
            }
            addAddress(addresses, part);
        }
        return sb.toString();
    }

    private static void addAddress(List<String> addresses, SmsMessage part) {
        try {
            String address = part.getOriginatingAddress();
            if (!TextUtils.isEmpty(address) && !addresses.contains(address)) {
                addresses.add(address);
            }
        } catch (Throwable ignored) {
        }
        try {
            String displayAddress = part.getDisplayOriginatingAddress();
            if (!TextUtils.isEmpty(displayAddress) && !addresses.contains(displayAddress)) {
                addresses.add(displayAddress);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 引用的完整短信内容（多段短信为各段拼接）与数据库中的单行内容是否属于同一条短信。
     */
    private static boolean isSameBody(String expected, String actual) {
        if (TextUtils.isEmpty(expected) || TextUtils.isEmpty(actual)) {
            return false;
        }
        if (actual.equals(expected)) {
            return true;
        }
        // 多段短信在 raw 表中按段存储，每一段都是完整内容的一部分
        return actual.length() >= MIN_FUZZY_BODY_LENGTH && expected.contains(actual);
    }

    private static boolean isSameAddress(String address, List<String> candidates) {
        if (TextUtils.isEmpty(address) || candidates == null || candidates.isEmpty()) {
            return false;
        }
        String actual = normalizeAddress(address);
        if (TextUtils.isEmpty(actual)) {
            return false;
        }
        for (String candidate : candidates) {
            String expected = normalizeAddress(candidate);
            if (TextUtils.isEmpty(expected)) {
                continue;
            }
            if (actual.equals(expected)) {
                return true;
            }
            // 部分 ROM 会在号码前加国家码 / 去掉前缀，用后缀匹配
            if (actual.length() >= 7 && expected.length() >= 7
                    && (actual.endsWith(expected) || expected.endsWith(actual))) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeAddress(String address) {
        if (TextUtils.isEmpty(address)) {
            return "";
        }
        StringBuilder sb = new StringBuilder(address.length());
        for (int i = 0; i < address.length(); i++) {
            char c = address.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static Cursor queryRawRows(ContentResolver resolver, String[] projection) {
        try {
            return resolver.query(RAW_CONTENT_URI, projection, null, null, null);
        } catch (Throwable t) {
            XLog.w("Query raw SMS table failed: %s", t.getMessage());
            return null;
        }
    }

    private static String buildIdSelection(int count) {
        StringBuilder sb = new StringBuilder(COL_ID).append(" IN (");
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        return sb.append(')').toString();
    }

    private static int deleteRawRows(ContentResolver resolver, String where, String[] whereArgs) {
        if (resolver == null || TextUtils.isEmpty(where)) {
            return 0;
        }
        int rows = 0;
        try {
            rows = resolver.delete(RAW_CONTENT_URI, where, whereArgs);
        } catch (Throwable t) {
            XLog.w("Delete raw SMS rows failed: %s", t.getMessage());
        }
        if (rows <= 0) {
            // 部分 ROM 不允许直接删除，只允许标记 deleted=1；
            // 效果一样：开机扫描会跳过这些记录，不会再被派发
            try {
                ContentValues values = new ContentValues();
                values.put(COL_DELETED, 1);
                rows = resolver.update(RAW_CONTENT_URI, values, where, whereArgs);
            } catch (Throwable t) {
                XLog.w("Mark raw SMS rows as deleted failed: %s", t.getMessage());
            }
        }
        return rows;
    }

    private static String getStringField(Object target, String fieldName) {
        Object value = getField(target, fieldName);
        return value instanceof String ? (String) value : null;
    }

    private static String[] getStringArrayField(Object target, String fieldName) {
        Object value = getField(target, fieldName);
        return value instanceof String[] ? (String[]) value : null;
    }

    private static Object getField(Object target, String fieldName) {
        if (target == null || TextUtils.isEmpty(fieldName)) {
            return null;
        }
        Class<?> clazz = target.getClass();
        while (clazz != null && clazz != Object.class) {
            try {
                Field field = clazz.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }
}
