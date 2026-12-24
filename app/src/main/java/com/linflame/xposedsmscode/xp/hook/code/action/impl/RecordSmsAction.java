package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteAccessPermException;
import android.net.Uri;

import com.linflame.xposedsmscode.core.log.SmsTrace.Result;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;
import com.linflame.xposedsmscode.ui.record.CodeRecordRestoreManager;
import com.linflame.xposedsmscode.xp.hook.code.action.RunnableAction;

/**
 * 记录验证码短信
 */
public class RecordSmsAction extends RunnableAction {

    public RecordSmsAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    protected Result action(SharedPreferences current) {
        if (!XSPUtils.recordSmsCodeEnabled(current)) return Result.DISABLED;
        SmsMsg smsMsg = mSmsMsg;
        if (mPhoneContext == null || smsMsg == null) return Result.UNAVAILABLE;
        Uri collection = DBProvider.SMS_MSG_CONTENT_URI;
        ContentValues values = new ContentValues();
        values.put(SmsMsgDao.Properties.Body.columnName, smsMsg.getBody());
        values.put(SmsMsgDao.Properties.Company.columnName, smsMsg.getCompany());
        values.put(SmsMsgDao.Properties.Date.columnName, smsMsg.getDate());
        values.put(SmsMsgDao.Properties.Sender.columnName, smsMsg.getSender());
        values.put(SmsMsgDao.Properties.SmsCode.columnName, smsMsg.getSmsCode());
        values.put(SmsMsgDao.Properties.SimSlot.columnName, smsMsg.getSimSlot());
        values.put(SmsMsgDao.Properties.SubId.columnName, smsMsg.getSubId());
        values.put(SmsMsgDao.Properties.SimNumber.columnName, smsMsg.getSimNumber());
        values.put(SmsMsgDao.Properties.Favorite.columnName, smsMsg.isFavorite() ? 1 : 0);
        values.put(SmsMsgDao.Properties.IconPackage.columnName, smsMsg.getIconPackage());

        try {
            ContentResolver resolver = mPhoneContext.getContentResolver();
            Uri result = resolver.insert(collection, values);
            RecordInsertResult status = RecordInsertResult.check(collection.toString(),
                    result == null ? null : result.toString());
            if (status == RecordInsertResult.SAVED) return Result.SAVED;
            if (status == RecordInsertResult.UNCONFIRMED) return Result.UNKNOWN_WRITE;
        } catch (RuntimeException e) {
            if (e instanceof SQLiteAccessPermException || !RecordInsertResult.canUseFallback(e)) {
                return Result.DENIED;
            }
        }
        return CodeRecordRestoreManager.exportToFile(smsMsg) ? Result.DEFERRED : Result.NOT_SAVED;
    }
}
