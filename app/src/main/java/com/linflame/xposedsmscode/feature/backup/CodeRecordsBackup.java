package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.net.Uri;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 导出 / 导入验证码历史记录。
 */
public final class CodeRecordsBackup {

    private CodeRecordsBackup() {
    }

    public static boolean exportRecords(Context context, Uri uri) {
        List<SmsMsg> records = DBManager.get(context).queryAllSmsMsg();
        try (JsonWriter writer = new JsonWriter(new OutputStreamWriter(
                context.getContentResolver().openOutputStream(uri), StandardCharsets.UTF_8))) {
            writer.setIndent("\t");
            writer.beginObject();
            writer.name(BackupConst.KEY_VERSION).value(BackupConst.BACKUP_VERSION);
            writer.name(BackupConst.KEY_RECORDS).beginArray();
            for (SmsMsg record : records) {
                writer.beginObject();
                writer.name(BackupConst.KEY_SENDER).value(record.getSender());
                writer.name(BackupConst.KEY_BODY).value(record.getBody());
                writer.name(BackupConst.KEY_DATE).value(record.getDate());
                writer.name(BackupConst.KEY_COMPANY).value(record.getCompany());
                writer.name(BackupConst.KEY_SMS_CODE).value(record.getSmsCode());
                writer.endObject();
            }
            writer.endArray();
            writer.endObject();
            return true;
        } catch (Throwable t) {
            XLog.e("Export code records failed", t);
            return false;
        }
    }

    /**
     * @return 新导入的记录数；失败返回 -1
     */
    public static int importRecords(Context context, Uri uri) {
        List<SmsMsg> records = new ArrayList<>();
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                context.getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (BackupConst.KEY_VERSION.equals(name)) {
                    reader.skipValue();
                } else if (BackupConst.KEY_RECORDS.equals(name)) {
                    reader.beginArray();
                    while (reader.hasNext()) {
                        SmsMsg record = readRecord(reader);
                        if (record != null) {
                            records.add(record);
                        }
                    }
                    reader.endArray();
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();
        } catch (Throwable t) {
            XLog.e("Import code records failed", t);
            return -1;
        }

        DBManager dbManager = DBManager.get(context);
        Set<String> exists = new HashSet<>();
        for (SmsMsg record : dbManager.queryAllSmsMsg()) {
            exists.add(uniqueKey(record));
        }
        List<SmsMsg> toInsert = new ArrayList<>();
        for (SmsMsg record : records) {
            if (exists.add(uniqueKey(record))) {
                toInsert.add(record);
            }
        }
        if (!toInsert.isEmpty()) {
            dbManager.addSmsMsgList(toInsert);
        }
        return toInsert.size();
    }

    private static SmsMsg readRecord(JsonReader reader) throws Exception {
        SmsMsg record = new SmsMsg();
        reader.beginObject();
        while (reader.hasNext()) {
            String name = reader.nextName();
            switch (name) {
                case BackupConst.KEY_SENDER:
                    record.setSender(nextString(reader));
                    break;
                case BackupConst.KEY_BODY:
                    record.setBody(nextString(reader));
                    break;
                case BackupConst.KEY_DATE:
                    record.setDate(reader.peek() == JsonToken.NUMBER
                            ? reader.nextLong() : 0L);
                    break;
                case BackupConst.KEY_COMPANY:
                    record.setCompany(nextString(reader));
                    break;
                case BackupConst.KEY_SMS_CODE:
                    record.setSmsCode(nextString(reader));
                    break;
                default:
                    reader.skipValue();
                    break;
            }
        }
        reader.endObject();
        return record;
    }

    private static String nextString(JsonReader reader) throws Exception {
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull();
            return null;
        }
        return reader.nextString();
    }

    private static String uniqueKey(SmsMsg record) {
        return String.format(Locale.US, "%s|%s|%d",
                record.getSender(), record.getBody(), record.getDate());
    }
}
