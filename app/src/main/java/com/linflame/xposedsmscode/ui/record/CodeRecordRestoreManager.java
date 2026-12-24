package com.linflame.xposedsmscode.ui.record;

import android.content.Context;
import android.database.Cursor;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.core.util.JsonUtils;
import com.linflame.xposedsmscode.core.util.StorageUtils;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.DBProvider;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.data.db.entity.SmsMsgDao;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class CodeRecordRestoreManager {
    private CodeRecordRestoreManager() {}

    public static boolean exportToFile(SmsMsg smsMsg) {
        if (!valid(smsMsg)) return false;
        try {
            return RecordRecoveryFiles.save(StorageUtils.getFilesDir(), smsMsg.getDate(),
                    JsonUtils.toJson(smsMsg, true));
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
    }

    public static synchronized boolean importToDatabase(Context context) {
        if (context == null || !BuildConfig.APPLICATION_ID.equals(context.getPackageName())) return false;
        try {
            boolean complete = RecordRecoveryFiles.restore(StorageUtils.getFilesDir(), (date, json) -> {
                SmsMsg record = JsonUtils.entityFromJson(json, SmsMsg.class, true);
                return valid(record) && record.getDate() == date && restoreOne(context, record);
            });
            if (!complete) XLog.w("Some pending records could not be restored; files retained");
            return complete;
        } catch (RuntimeException ignored) {
            XLog.w("Local record recovery unavailable");
            return false;
        }
    }

    public static File[] getRecordFiles() {
        try {
            return RecordRecoveryFiles.list(StorageUtils.getFilesDir());
        } catch (RuntimeException ignored) {
            return new File[0];
        }
    }

    private static boolean valid(SmsMsg record) {
        return record != null && record.getId() == null && record.getDate() > 0
                && record.getSender() != null && !record.getSender().isEmpty()
                && record.getBody() != null && !record.getBody().isEmpty()
                && record.getSmsCode() != null && !record.getSmsCode().isEmpty();
    }

    private static boolean restoreOne(Context context, SmsMsg record) {
        // 仅在模块进程做精确存在性检查，处理提交之后进程退出、文件尚未删除的情况。
        // 不加载历史列表，也不比较用户可编辑的收藏、名称或图标。
        StringBuilder where = new StringBuilder();
        List<String> args = new ArrayList<>();
        match(where, args, SmsMsgDao.Properties.Date.columnName, record.getDate());
        match(where, args, SmsMsgDao.Properties.Sender.columnName, record.getSender());
        match(where, args, SmsMsgDao.Properties.Body.columnName, record.getBody());
        match(where, args, SmsMsgDao.Properties.SmsCode.columnName, record.getSmsCode());
        match(where, args, SmsMsgDao.Properties.SimSlot.columnName, record.getSimSlot());
        match(where, args, SmsMsgDao.Properties.SubId.columnName, record.getSubId());
        match(where, args, SmsMsgDao.Properties.SimNumber.columnName, record.getSimNumber());
        try (Cursor cursor = context.getContentResolver().query(DBProvider.SMS_MSG_CONTENT_URI,
                new String[]{SmsMsgDao.Properties.Id.columnName}, where.toString(), args.toArray(new String[0]), null)) {
            if (cursor == null) return false;
            if (cursor.moveToFirst()) return cursor.getLong(0) > 0;
        }
        // JSON 不导入主键；只有本次独立写入真正返回正数行号才能清除原文件。
        return DBManager.get(context).insertOrReplace(SmsMsg.class, record) > 0;
    }

    private static void match(StringBuilder where, List<String> args, String column, Object value) {
        if (where.length() != 0) where.append(" AND ");
        where.append(column);
        if (value == null) {
            where.append(" IS NULL");
        } else {
            where.append(" = ?");
            args.add(value.toString());
        }
    }
}
