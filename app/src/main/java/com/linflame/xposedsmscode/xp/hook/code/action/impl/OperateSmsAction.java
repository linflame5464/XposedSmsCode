package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.Telephony;

import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

/** A delayed action must not modify old, sent, truncated, ambiguous or other-SIM messages. */
public final class OperateSmsAction extends RunnableAction {

    public OperateSmsAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (mSmsMsg == null || mPhoneContext == null || XSPUtils.blockSmsEnabled(current)) return Result.SKIPPED;
        boolean read = XSPUtils.markAsReadEnabled(xsp) && XSPUtils.markAsReadEnabled(current);
        boolean delete = XSPUtils.deleteSmsEnabled(xsp) && XSPUtils.deleteSmsEnabled(current);
        if (!read && !delete) return Result.DISABLED;

        String[] args = InboxMatch.selection(mSmsMsg.getDate(), System.currentTimeMillis(), mSmsMsg.getSubId(),
                mSmsMsg.getSender(), mSmsMsg.getBody());
        if (args == null) return Result.SKIPPED;
        if (mPhoneContext.checkSelfPermission(Manifest.permission.READ_SMS)
                != PackageManager.PERMISSION_GRANTED) return Result.DENIED;
        ContentResolver resolver = mPhoneContext.getContentResolver();
        boolean marked = false;
        try {
            long id;
            try (Cursor cursor = resolver.query(Telephony.Sms.CONTENT_URI,
                    new String[]{Telephony.Sms._ID}, InboxMatch.WHERE, args, null)) {
                if (cursor == null || !cursor.moveToFirst()) return Result.NO_ROW;
                id = cursor.getLong(0);
                if (!InboxMatch.unique(id, cursor.moveToNext())) return Result.NO_ROW;
            }
            // Repeat the same bounds at mutation time; a reused row ID alone is not sufficient.
            String where = InboxMatch.WHERE + " AND _id=?";
            String[] exact = java.util.Arrays.copyOf(args, args.length + 1);
            exact[args.length] = Long.toString(id);
            if (read) {
                ContentValues flags = new ContentValues();
                flags.put(Telephony.Sms.READ, 1);
                flags.put(Telephony.Sms.SEEN, 1);
                if (resolver.update(Telephony.Sms.CONTENT_URI, flags, where, exact) != 1) return Result.UNKNOWN_WRITE;
                marked = true;
            }
            if (delete && resolver.delete(Telephony.Sms.CONTENT_URI, where, exact) != 1) {
                return marked ? Result.DELETE_FAILED : Result.UNKNOWN_WRITE;
            }
            if (!delete) return Result.READ;
            return marked ? Result.READ_DELETED : Result.DELETED;
        } catch (RuntimeException error) {
            if (marked) return Result.DELETE_FAILED;
            return error instanceof SecurityException ? Result.DENIED : Result.FAILED;
        }
    }
}
