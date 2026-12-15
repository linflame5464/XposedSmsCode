package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.net.Uri;

import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.data.db.DBManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 应用设置 + 验证码记录的组合备份。
 * 文件仍是单个 JSON，便于长按“全部数据”一次备份/恢复。
 */
public final class AllDataBackup {

    private AllDataBackup() {
    }

    public static boolean exportAll(Context context, Uri target) {
        return exportAll(context, target, false);
    }

    /** Include WebDAV configuration only when requested by the local backup dialog. */
    public static boolean exportAll(Context context, Uri target, boolean includeWebDav) {
        File settings = new File(context.getCacheDir(), "settings-export.json");
        File records = new File(context.getCacheDir(), "records-export.json");
        File rules = new File(context.getCacheDir(), "rules-export.json");
        try {
            if (!SettingsBackup.exportSettings(context, Uri.fromFile(settings), includeWebDav)) return false;
            if (!CodeRecordsBackup.exportRecords(context, Uri.fromFile(records))) return false;
            try (RuleExporter exporter = new RuleExporter(rules)) {
                exporter.doExport(DBManager.get(context).queryAllSmsCodeRules());
            }
            JSONObject settingsJson = new JSONObject(readFile(settings));
            JSONObject recordsJson = new JSONObject(readFile(records));
            JSONObject rulesJson = new JSONObject(readFile(rules));
            JSONObject all = new JSONObject();
            all.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            all.put(BackupConst.KEY_SETTINGS, settingsJson.optJSONObject(BackupConst.KEY_SETTINGS));
            JSONArray simCards = settingsJson.optJSONArray(BackupConst.KEY_SIM_CARDS);
            if (simCards != null) all.put(BackupConst.KEY_SIM_CARDS, simCards);
            JSONArray blockedApps = settingsJson.optJSONArray(BackupConst.KEY_BLOCKED_APPS);
            if (blockedApps != null) all.put(BackupConst.KEY_BLOCKED_APPS, blockedApps);
            all.put(BackupConst.KEY_RECORDS, recordsJson.optJSONArray(BackupConst.KEY_RECORDS));
            all.put(BackupConst.KEY_RULES, rulesJson.optJSONArray(BackupConst.KEY_RULES));
            try (OutputStream out = context.getContentResolver().openOutputStream(target)) {
                if (out == null) return false;
                out.write(all.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Throwable t) {
            XLog.e("Export all data failed", t);
            return false;
        } finally {
            settings.delete();
            records.delete();
            rules.delete();
        }
    }

    public static int importAll(Context context, Uri source) {
        File settings = new File(context.getCacheDir(), "settings-import.json");
        File records = new File(context.getCacheDir(), "records-import.json");
        File rules = new File(context.getCacheDir(), "rules-import.json");
        try {
            JSONObject all = new JSONObject(readUri(context, source));
            JSONObject settingsWrapper = new JSONObject();
            settingsWrapper.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            settingsWrapper.put(BackupConst.KEY_SETTINGS,
                    all.optJSONObject(BackupConst.KEY_SETTINGS));
            JSONArray simCards = all.optJSONArray(BackupConst.KEY_SIM_CARDS);
            if (simCards != null) {
                settingsWrapper.put(BackupConst.KEY_SIM_CARDS, simCards);
            }
            JSONArray blockedApps = all.optJSONArray(BackupConst.KEY_BLOCKED_APPS);
            if (blockedApps != null) {
                settingsWrapper.put(BackupConst.KEY_BLOCKED_APPS, blockedApps);
            }
            JSONObject recordsWrapper = new JSONObject();
            recordsWrapper.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            JSONArray array = all.optJSONArray(BackupConst.KEY_RECORDS);
            recordsWrapper.put(BackupConst.KEY_RECORDS, array != null ? array : new JSONArray());
            writeFile(settings, settingsWrapper.toString());
            writeFile(records, recordsWrapper.toString());
            JSONArray rulesArray = all.optJSONArray(BackupConst.KEY_RULES);
            if (rulesArray != null) {
                JSONObject rulesWrapper = new JSONObject();
                rulesWrapper.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
                rulesWrapper.put(BackupConst.KEY_RULES, rulesArray);
                writeFile(rules, rulesWrapper.toString());
                try (RuleImporter importer = new RuleImporter(rules)) {
                    importer.doImport(context, true);
                }
            }
            int settingsCount = SettingsBackup.importSettings(context, Uri.fromFile(settings));
            int recordsCount = CodeRecordsBackup.importRecords(context, Uri.fromFile(records));
            if (settingsCount < 0 || recordsCount < 0) return -1;
            return settingsCount + recordsCount;
        } catch (Throwable t) {
            XLog.e("Import all data failed", t);
            return -1;
        } finally {
            settings.delete();
            records.delete();
            rules.delete();
        }
    }

    /**
     * 只合并验证码记录，不改动本机设置。用于 WebDAV 拉取同步。
     *
     * @return 新导入的记录数；失败返回 -1
     */
    public static int importRecords(Context context, Uri source) {
        File records = new File(context.getCacheDir(), "records-import.json");
        try {
            JSONObject all = new JSONObject(readUri(context, source));
            JSONObject recordsWrapper = new JSONObject();
            recordsWrapper.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            JSONArray array = all.optJSONArray(BackupConst.KEY_RECORDS);
            recordsWrapper.put(BackupConst.KEY_RECORDS, array != null ? array : new JSONArray());
            writeFile(records, recordsWrapper.toString());
            return CodeRecordsBackup.importRecords(context, Uri.fromFile(records));
        } catch (Throwable t) {
            XLog.e("Import code records from all data failed", t);
            return -1;
        } finally {
            records.delete();
        }
    }

    private static String readFile(File file) throws Exception {
        try (InputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int offset = 0;
            while (offset < data.length) {
                int read = in.read(data, offset, data.length - offset);
                if (read <= 0) break;
                offset += read;
            }
            return new String(data, 0, offset, StandardCharsets.UTF_8);
        }
    }

    private static String readUri(Context context, Uri uri) throws Exception {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot open backup file");
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static void writeFile(File file, String content) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}


