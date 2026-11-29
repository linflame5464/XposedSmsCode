package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.Telephony;

import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.CallableAction;

import android.content.SharedPreferences;
import android.os.Bundle;

/**
 * 处理已经进入收件箱的验证码短信：先标记已读，最后再删除。
 *
 * <p>标记已读和删除是两个独立开关，可以同时开启；顺序固定为「先已读、后删除」。
 * 拦截开启时短信根本不会写入收件箱，这里的查找会落空，清理由
 * {@code SmsRawTableCleaner} 在派发阶段完成。</p>
 */
public class OperateSmsAction extends CallableAction {

    /** 每次查询最近的若干条短信 */
    private static final int MAX_QUERY_COUNT = 20;
    /** 短信落库可能略有延迟，没找到时重试几次 */
    private static final int MAX_RETRY_TIMES = 5;
    private static final long RETRY_INTERVAL_MS = 400L;
    /** 号码至少匹配 7 位数字，避免误匹配 */
    private static final int MIN_ADDRESS_MATCH_LENGTH = 7;

    public OperateSmsAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    public Bundle action() {
        if (mSmsMsg == null) {
            return null;
        }
        final boolean markRead = XSPUtils.markAsReadEnabled(xsp);
        final boolean delete = XSPUtils.deleteSmsEnabled(xsp);
        if (!markRead && !delete) {
            return null;
        }

        String sender = mSmsMsg.getSender();
        String body = mSmsMsg.getBody();
        // 拦截模式下短信不会写入收件箱，没有必要反复重试
        final int maxRetry = XSPUtils.blockSmsEnabled(xsp) ? 0 : MAX_RETRY_TIMES;

        boolean handled = false;
        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(RETRY_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            String smsId = findSmsId(sender, body);
            if (smsId == null) {
                continue;
            }
            // 顺序：先已读，再删除
            if (markRead) {
                markAsRead(smsId);
                XLog.i("Mark SMS as read succeed");
            }
            if (delete) {
                handled = deleteSms(smsId) > 0;
                if (handled) {
                    XLog.i("Delete SMS succeed");
                }
            } else {
                handled = true;
            }
            break;
        }

        if (!handled) {
            if (XSPUtils.blockSmsEnabled(xsp)) {
                XLog.d("Code SMS was blocked, nothing to do in the inbox");
            } else {
                XLog.i("Code SMS not found in inbox (read=%s, delete=%s)", markRead, delete);
            }
        }
        return null;
    }

    /**
     * 在最近收到的短信里找到这条验证码短信。
     *
     * @return 短信的 _id，找不到返回 null
     */
    private String findSmsId(String sender, String body) {
        Cursor cursor = null;
        try {
            Context context = resolveContext();
            if (context == null) {
                XLog.e("Don't have permission to read/write sms");
                return null;
            }
            ContentResolver resolver = context.getContentResolver();
            String[] projection = new String[]{
                    Telephony.Sms._ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE
            };
            // 只看最近收到的若干条短信
            String sortOrder = Telephony.Sms.DATE + " DESC LIMIT " + MAX_QUERY_COUNT;
            cursor = resolver.query(Telephony.Sms.CONTENT_URI, projection, null, null, sortOrder);
            if (cursor == null) {
                XLog.d("Cursor is null");
                return null;
            }
            while (cursor.moveToNext()) {
                String curAddress = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                String curBody = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY));
                if (!isSameAddress(curAddress, sender)) {
                    continue;
                }
                if (!isSameBody(curBody, body)) {
                    continue;
                }
                return cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms._ID));
            }
        } catch (Throwable e) {
            XLog.e("Find SMS failed: ", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return null;
    }

    private void markAsRead(String smsId) {
        try {
            Context context = resolveContext();
            if (context == null) {
                return;
            }
            ContentValues values = new ContentValues();
            values.put(Telephony.Sms.READ, 1);
            values.put(Telephony.Sms.SEEN, 1);
            context.getContentResolver().update(
                    Telephony.Sms.CONTENT_URI,
                    values,
                    Telephony.Sms._ID + " = ?",
                    new String[]{smsId});
        } catch (Throwable e) {
            XLog.e("Mark SMS as read failed: ", e);
        }
    }

    private int deleteSms(String smsId) {
        try {
            Context context = resolveContext();
            if (context == null) {
                XLog.e("Don't have permission to read/write sms");
                return 0;
            }
            return context.getContentResolver().delete(
                    Telephony.Sms.CONTENT_URI,
                    Telephony.Sms._ID + " = ?",
                    new String[]{smsId});
        } catch (Throwable e) {
            XLog.e("Delete SMS failed: ", e);
            return 0;
        }
    }

    /**
     * 优先使用模块自己的 Context（权限由模块授予），不可用时退回电话进程的 Context。
     */
    private Context resolveContext() {
        if (hasSmsPermission(mPluginContext)) {
            return mPluginContext;
        }
        if (hasSmsPermission(mPhoneContext)) {
            return mPhoneContext;
        }
        return null;
    }

    private boolean hasSmsPermission(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isSameAddress(String actualAddress, String expectedAddress) {
        if (actualAddress == null || expectedAddress == null) {
            return false;
        }
        if (actualAddress.equals(expectedAddress)) {
            return true;
        }
        String actual = keepDigits(actualAddress);
        String expected = keepDigits(expectedAddress);
        if (actual.isEmpty() || expected.isEmpty()) {
            return false;
        }
        if (actual.equals(expected)) {
            return true;
        }
        // 部分 ROM 会在号码前加国家码 / 去掉前缀
        return actual.length() >= MIN_ADDRESS_MATCH_LENGTH && expected.length() >= MIN_ADDRESS_MATCH_LENGTH
                && (actual.endsWith(expected) || expected.endsWith(actual));
    }

    private static String keepDigits(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 短信内容可能被系统追加/截断，这里采用包含匹配。
     */
    private static boolean isSameBody(String actualBody, String expectedBody) {
        if (actualBody == null || expectedBody == null || actualBody.isEmpty() || expectedBody.isEmpty()) {
            return false;
        }
        if (actualBody.equals(expectedBody)) {
            return true;
        }
        return actualBody.startsWith(expectedBody) || expectedBody.startsWith(actualBody);
    }

}
