package com.linflame.xposedsmscode.xp.hook.code;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.text.TextUtils;

import com.linflame.xposedsmscode.common.utils.SmsCodeUtils;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;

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
 *     <li>手机进程启动时，扫一遍 raw 表，把上一版本残留下来的验证码短信先清掉，
 *     避免它们被系统重新派发。</li>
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
    private static final String COL_DATE = "date";
    private static final String COL_READ = "read";
    private static final String COL_DELETED = "deleted";

    /** 清理收件箱副本时，只匹配最近 2 分钟内收到的短信，避免误删内容相同的旧短信 */
    private static final long INBOX_MATCH_WINDOW_MS = 2 * 60 * 1000L;

    /** 按内容兜底匹配时，raw 行文本短于该长度则要求完全相等，避免误删 */
    private static final int MIN_FUZZY_BODY_LENGTH = 6;

    /**
     * 开机清理时只处理“收到超过这么久”的记录：刚开机时真正正在接收的短信
     * （例如关机期间到达、开机后马上派发的）留给正常的拦截流程处理，
     * 避免把还没提取过的验证码直接删掉。
     */
    private static final long PENDING_GRACE_MS = 60 * 1000L;

    private static final Object STARTUP_LOCK = new Object();
    private static boolean sStartupSweepDone = false;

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
    // 2. 手机进程启动时清理历史遗留数据（阻止开机重放）
    // ---------------------------------------------------------------------

    /**
     * 手机进程启动时清理 raw 表中残留的验证码短信。
     *
     * <p>只清理“能被识别为验证码短信”的记录，其它待派发短信保持原样，
     * 因此不会影响普通短信的正常接收；并且仅在“拦截验证码短信”打开时执行。</p>
     *
     * @return 被清理的记录数
     */
    public static int purgePendingCodeSms(Context context, SharedPreferences sp) {
        if (context == null || sp == null) {
            return 0;
        }
        if (!XSPUtils.blockSmsEnabled(sp)) {
            return 0;
        }
        // 每个进程只扫一次；清理失败时保持未完成状态，下次调用可以重试
        synchronized (STARTUP_LOCK) {
            if (sStartupSweepDone) {
                return 0;
            }
        }

        int rows = 0;
        long token = Binder.clearCallingIdentity();
        try {
            ContentResolver resolver = context.getContentResolver();
            List<String> ids = new ArrayList<>();
            long staleBefore = System.currentTimeMillis() - PENDING_GRACE_MS;

            Cursor cursor = queryRawRows(resolver, new String[]{COL_ID, COL_ADDRESS, COL_BODY, COL_DATE});
            if (cursor != null) {
                try {
                    int idIndex = cursor.getColumnIndex(COL_ID);
                    int bodyIndex = cursor.getColumnIndex(COL_BODY);
                    int dateIndex = cursor.getColumnIndex(COL_DATE);
                    while (cursor.moveToNext()) {
                        String body = bodyIndex >= 0 ? cursor.getString(bodyIndex) : null;
                        if (TextUtils.isEmpty(body)) {
                            continue;
                        }
                        if (dateIndex >= 0) {
                            long date = cursor.getLong(dateIndex);
                            if (date > staleBefore) {
                                // 刚收到的短信，交给正常的拦截流程处理
                                continue;
                            }
                        }
                        String code;
                        try {
                            code = SmsCodeUtils.parseSmsCodeIfExists(context, body, sp);
                        } catch (Throwable t) {
                            continue;
                        }
                        if (TextUtils.isEmpty(code)) {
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
            }

            if (ids.isEmpty()) {
                XLog.d("No stale undelivered code SMS in raw table");
                sStartupSweepDone = true;
                return 0;
            }

            rows = deleteRawRows(resolver, buildIdSelection(ids.size()), ids.toArray(new String[0]));
            XLog.i("Purged %d stale undelivered code SMS before boot re-dispatch", rows);
            sStartupSweepDone = true;
        } catch (Throwable t) {
            XLog.e("Failed to purge stale undelivered code SMS", t);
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
        if (TextUtils.isEmpty(fullBody)) {
            return ids;
        }

        Cursor cursor = queryRawRows(resolver, new String[]{COL_ID, COL_ADDRESS, COL_BODY});
        if (cursor == null) {
            return ids;
        }
        try {
            int idIndex = cursor.getColumnIndex(COL_ID);
            int addressIndex = cursor.getColumnIndex(COL_ADDRESS);
            int bodyIndex = cursor.getColumnIndex(COL_BODY);
            while (cursor.moveToNext()) {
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
