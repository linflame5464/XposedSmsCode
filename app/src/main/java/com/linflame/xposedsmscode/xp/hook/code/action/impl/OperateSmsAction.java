package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.Telephony;

import androidx.annotation.IntDef;
import androidx.core.content.ContextCompat;

import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.CallableAction;

import android.content.SharedPreferences;
import android.os.Bundle;

/**
 * 将验证码短信删除或者标记为已读
 *
 * <p>注意：开启“拦截验证码短信”后，短信根本不会写入短信收件箱，
 * 此时的清理工作由 {@code SmsRawTableCleaner} 在派发阶段直接完成；
 * 本 Action 只负责“短信已经进入收件箱”的普通场景。</p>
 */
public class OperateSmsAction extends CallableAction {

    private static final int OP_DELETE = 0;
    private static final int OP_MARK_AS_READ = 1;

    /** 每次查询最近的若干条短信 */
    private static final int MAX_QUERY_COUNT = 20;
    /** 短信落库可能略有延迟，没找到时重试几次 */
    private static final int MAX_RETRY_TIMES = 5;
    private static final long RETRY_INTERVAL_MS = 400L;
    /** 号码至少匹配 7 位数字，避免误匹配 */
    private static final int MIN_ADDRESS_MATCH_LENGTH = 7;

    @IntDef({OP_DELETE, OP_MARK_AS_READ})
    private @interface SmsOp {
    }

    public OperateSmsAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    public Bundle action() {
        if (mSmsMsg == null) {
            return null;
        }
        boolean delete = XSPUtils.deleteSmsEnabled(xsp);
        boolean markAsRead = !delete && XSPUtils.markAsReadEnabled(xsp);
        if (!delete && !markAsRead) {
            return null;
        }

        String sender = mSmsMsg.getSender();
        String body = mSmsMsg.getBody();
        @SmsOp final int smsOp = delete ? OP_DELETE : OP_MARK_AS_READ;
        // 拦截模式下短信不会写入收件箱，没有必要反复重试
        final int maxRetry = XSPUtils.blockSmsEnabled(xsp) ? 0 : MAX_RETRY_TIMES;

        int rows = 0;
        for (int attempt = 0; attempt <= maxRetry; attempt++) {
            if (attempt > 0) {
                try {
                    Thread.sleep(RETRY_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            rows = operateSms(sender, body, smsOp);
            if (rows > 0) {
                break;
            }
        }

        if (rows > 0) {
            XLog.i(smsOp == OP_DELETE
                    ? "Delete SMS succeed, %d row(s) affected"
                    : "Mark SMS as read succeed, %d row(s) affected", rows);
        } else if (XSPUtils.blockSmsEnabled(xsp)) {
            // 拦截模式下短信不会进入收件箱, 由 SmsRawTableCleaner 负责清理 raw 表
            XLog.d("Code SMS was blocked, nothing to operate in the inbox");
        } else {
            XLog.i(smsOp == OP_DELETE ? "Delete SMS failed, message not found" : "Mark SMS as read failed, message not found");
        }
        return null;
    }

    /**
     * 在短信收件箱中找到刚收到的这条验证码短信并执行操作。
     *
     * @return 受影响的行数，找不到返回 0
     */
    private int operateSms(String sender, String body, @SmsOp int smsOp) {
        Cursor cursor = null;
        try {
            Context context = resolveContext();
            if (context == null) {
                XLog.e("Don't have permission to read/write sms");
                return 0;
            }
            ContentResolver resolver = context.getContentResolver();
            String[] projection = new String[]{
                    Telephony.Sms._ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.READ,
                    Telephony.Sms.DATE
            };
            // 只看最近收到的若干条短信
            String sortOrder = Telephony.Sms.DATE + " DESC LIMIT " + MAX_QUERY_COUNT;
            cursor = resolver.query(Telephony.Sms.CONTENT_URI, projection, null, null, sortOrder);
            if (cursor == null) {
                XLog.d("Cursor is null");
                return 0;
            }
            while (cursor.moveToNext()) {
                String curAddress = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                String curBody = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY));
                int curRead = cursor.getInt(cursor.getColumnIndexOrThrow(Telephony.Sms.READ));
                if (!isSameAddress(curAddress, sender)) {
                    continue;
                }
                if (!isSameBody(curBody, body)) {
                    continue;
                }
                if (smsOp == OP_MARK_AS_READ && curRead != 0) {
                    continue;
                }
                String smsMessageId = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms._ID));
                String where = Telephony.Sms._ID + " = ?";
                String[] selectionArgs = new String[]{smsMessageId};
                if (smsOp == OP_DELETE) {
                    return resolver.delete(Telephony.Sms.CONTENT_URI, where, selectionArgs);
                }
                ContentValues values = new ContentValues();
                values.put(Telephony.Sms.READ, true);
                return resolver.update(Telephony.Sms.CONTENT_URI, values, where, selectionArgs);
            }
        } catch (Throwable e) {
            XLog.e("Operate SMS failed: ", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return 0;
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
