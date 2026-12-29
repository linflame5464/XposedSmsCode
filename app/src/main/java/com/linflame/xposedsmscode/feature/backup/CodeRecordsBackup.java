package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.net.Uri;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.linflame.xposedsmscode.core.sim.SimSlotUtils;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
                writer.name(BackupConst.KEY_SIM_SLOT).value(record.getSimSlot());
                writer.name(BackupConst.KEY_SUB_ID).value(record.getSubId());
                writer.name(BackupConst.KEY_SIM_NUMBER).value(record.getSimNumber());
                writer.name(BackupConst.KEY_FAVORITE).value(record.isFavorite());
                writer.name(BackupConst.KEY_ICON_PACKAGE).value(record.getIconPackage());
                String remark = SimSlotUtils.INSTANCE.remark(context, record.getSimSlot());
                if (remark != null && !remark.isEmpty()) {
                    writer.name(BackupConst.KEY_SIM_REMARK).value(remark);
                }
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
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                context.getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            return restore(context, readRecords(reader), List.of());
        } catch (Throwable t) {
            XLog.e("Import code records failed", t);
            return -1;
        }
    }

    static List<SmsMsg> readRecords(JsonReader reader) throws Exception {
        List<SmsMsg> records = new ArrayList<>();
        reader.beginObject();
        while (reader.hasNext()) {
            if (!BackupConst.KEY_RECORDS.equals(reader.nextName())) {
                reader.skipValue();
                continue;
            }
            reader.beginArray();
            while (reader.hasNext()) records.add(readRecord(reader));
            reader.endArray();
        }
        reader.endObject();
        if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("Trailing backup data");
        return records;
    }

    static int restore(Context context, List<SmsMsg> records, List<SmsCodeRule> rules) throws Exception {
        if (records.isEmpty() && rules.isEmpty()) return 0;
        DBManager db = DBManager.get(context);
        return db.inTransaction(() -> {
            if (!rules.isEmpty()) db.addSmsCodeRules(rules);
            return records.isEmpty() ? 0 : mergeRecords(db, records);
        });
    }

    private static int mergeRecords(DBManager dbManager, List<SmsMsg> records) {
        Map<String, SmsMsg> existing = new LinkedHashMap<>();
        for (SmsMsg record : dbManager.queryAllSmsMsg()) {
            existing.put(uniqueKey(record), record);
        }
        List<SmsMsg> toInsert = new ArrayList<>();
        for (SmsMsg record : records) {
            String key = uniqueKey(record);
            SmsMsg old = existing.get(key);
            if (old == null) {
                existing.put(key, record);
                toInsert.add(record);
                continue;
            }
            // 同一条记录已存在：补全旧版本缺失的 SIM 路由，不产生重复记录。
            boolean changed = false;
            if (old.getSimSlot() == null && record.getSimSlot() != null) {
                old.setSimSlot(record.getSimSlot());
                changed = true;
            }
            if (old.getSubId() == null && record.getSubId() != null) {
                old.setSubId(record.getSubId());
                changed = true;
            }
            if (old.getSimNumber() == null && record.getSimNumber() != null) {
                old.setSimNumber(record.getSimNumber());
                changed = true;
            }
            if (!old.isFavorite() && record.isFavorite()) {
                old.setFavorite(true);
                changed = true;
            }
            if (old.getIconPackage() == null && record.getIconPackage() != null) {
                old.setIconPackage(record.getIconPackage());
                changed = true;
            }
            if (changed && old.getId() != null) {
                dbManager.updateImportedMetadata(old);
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
                case BackupConst.KEY_SIM_SLOT:
                    record.setSimSlot(nextInteger(reader));
                    break;
                case BackupConst.KEY_SUB_ID:
                    record.setSubId(nextInteger(reader));
                    break;
                case BackupConst.KEY_SIM_NUMBER:
                    record.setSimNumber(nextString(reader));
                    break;
                case BackupConst.KEY_FAVORITE:
                    record.setFavorite(reader.nextBoolean());
                    break;
                case BackupConst.KEY_ICON_PACKAGE:
                    record.setIconPackage(nextString(reader));
                    break;
                case BackupConst.KEY_SIM_REMARK:
                    reader.skipValue();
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

    private static Integer nextInteger(JsonReader reader) throws Exception {
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull();
            return null;
        }
        if (reader.peek() == JsonToken.NUMBER) return reader.nextInt();
        reader.skipValue();
        return null;
    }

    private static String uniqueKey(SmsMsg record) {
        return String.format(Locale.US, "%s|%s|%d",
                record.getSender(), record.getBody(), record.getDate());
    }
}
