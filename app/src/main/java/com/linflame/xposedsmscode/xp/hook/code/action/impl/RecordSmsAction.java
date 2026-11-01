package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;

import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;
import com.linflame.xposedsmscode.ui.record.CodeRecordRestoreManager;
import com.linflame.xposedsmscode.xp.hook.code.action.CallableAction;

import android.content.SharedPreferences;

/**
 * 记录验证码短信
 */
public class RecordSmsAction extends CallableAction {

    public RecordSmsAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    @Override
    public Bundle action() {
        if (XSPUtils.recordSmsCodeEnabled(xsp)) {
            recordSmsMsg(mSmsMsg);
        }
        return null;
    }

    private void recordSmsMsg(SmsMsg smsMsg) {
        try {
            Uri smsMsgUri = DBProvider.SMS_MSG_CONTENT_URI;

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

            Context ctx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
            if (ctx == null) return;
            ContentResolver resolver = ctx.getContentResolver();
            resolver.insert(smsMsgUri, values);
            XLog.d("Add code record succeed by content provider");
        } catch (Exception e1) {
            // ContentProvider dead.
            // Write file to do data transition
            if (CodeRecordRestoreManager.exportToFile(smsMsg)) {
                XLog.d("Export code record to file succeed");
            }
        }
    }
}
