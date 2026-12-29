package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.net.Uri;

import com.google.gson.stream.JsonReader;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 应用设置、识别规则和验证码记录的组合备份。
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
        return exportAll(context, target, includeWebDav, Collections.emptyList());
    }

    static boolean exportAll(Context context, Uri target, boolean includeWebDav, List<SmsCodeRule> cloudRules) {
        File settings = new File(context.getCacheDir(), "settings-export.json");
        File records = new File(context.getCacheDir(), "records-export.json");
        try {
            if (!SettingsBackup.exportSettings(context, Uri.fromFile(settings), includeWebDav)) return false;
            if (!CodeRecordsBackup.exportRecords(context, Uri.fromFile(records))) return false;
            ByteArrayOutputStream rules = new ByteArrayOutputStream();
            try (RuleExporter exporter = new RuleExporter(rules)) {
                List<SmsCodeRule> local = DBManager.get(context).queryAllSmsCodeRules();
                // Merge cloud-only custom rules into the outgoing file, never the running matcher.
                if (!cloudRules.isEmpty()) {
                    LinkedHashSet<SmsCodeRule> seen = new LinkedHashSet<>(local);
                    for (SmsCodeRule rule : cloudRules) {
                        if (RuleDefaults.CUSTOM.equals(rule.getKind()) && seen.add(rule)) local.add(rule);
                    }
                }
                exporter.doExport(local);
            }
            JSONObject settingsJson = new JSONObject(readFile(settings));
            JSONObject recordsJson = new JSONObject(readFile(records));
            JSONObject all = new JSONObject(rules.toString(StandardCharsets.UTF_8.name()));
            all.put(BackupConst.KEY_SETTINGS, settingsJson.optJSONObject(BackupConst.KEY_SETTINGS));
            JSONArray simCards = settingsJson.optJSONArray(BackupConst.KEY_SIM_CARDS);
            if (simCards != null) all.put(BackupConst.KEY_SIM_CARDS, simCards);
            JSONArray blockedApps = settingsJson.optJSONArray(BackupConst.KEY_BLOCKED_APPS);
            if (blockedApps != null) all.put(BackupConst.KEY_BLOCKED_APPS, blockedApps);
            all.put(BackupConst.KEY_RECORDS, recordsJson.optJSONArray(BackupConst.KEY_RECORDS));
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
        }
    }

    public static int importAll(Context context, Uri source) {
        File settings = new File(context.getCacheDir(), "settings-import.json");
        try {
            JSONObject all = new JSONObject(readUri(context, source));
            // Only local combined backups historically allowed a missing version.
            if (!all.has(BackupConst.KEY_VERSION)) all.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            List<SmsCodeRule> rules = readRules(all);
            List<SmsMsg> records = readRecords(all);
            JSONObject settingsWrapper = new JSONObject();
            settingsWrapper.put(BackupConst.KEY_VERSION, BackupConst.BACKUP_VERSION);
            settingsWrapper.put(BackupConst.KEY_SETTINGS, all.opt(BackupConst.KEY_SETTINGS));
            settingsWrapper.put(BackupConst.KEY_SIM_CARDS, all.opt(BackupConst.KEY_SIM_CARDS));
            settingsWrapper.put(BackupConst.KEY_BLOCKED_APPS, all.opt(BackupConst.KEY_BLOCKED_APPS));
            writeFile(settings, settingsWrapper.toString());
            int settingsCount = SettingsBackup.importSettings(context, Uri.fromFile(settings));
            if (settingsCount < 0) return -1;
            return settingsCount + CodeRecordsBackup.restore(context, records, rules);
        } catch (Throwable t) {
            XLog.e("Import all data failed", t);
            return -1;
        } finally {
            settings.delete();
        }
    }

    /** Parse only the two rule arrays, not the entire SMS history, with the standalone importer. */
    static List<SmsCodeRule> readRules(JSONObject all) throws Exception {
        if (!all.has(BackupConst.KEY_RULES) && !all.has(BackupConst.KEY_EXTRA_RULES)) {
            return Collections.emptyList();
        }
        JSONObject wrapper = new JSONObject();
        wrapper.put(BackupConst.KEY_VERSION, all.opt(BackupConst.KEY_VERSION));
        wrapper.put(BackupConst.KEY_RULES, all.opt(BackupConst.KEY_RULES));
        wrapper.put(BackupConst.KEY_EXTRA_RULES, all.opt(BackupConst.KEY_EXTRA_RULES));
        byte[] data = wrapper.toString().getBytes(StandardCharsets.UTF_8);
        try (RuleImporter importer = new RuleImporter(new ByteArrayInputStream(data))) {
            return importer.readRules();
        }
    }

    /** Validate selected records before changing settings or rules. Missing sections are optional. */
    static List<SmsMsg> readRecords(JSONObject all) throws Exception {
        if (!all.has(BackupConst.KEY_RECORDS)) return Collections.emptyList();
        JSONObject wrapper = new JSONObject().put(BackupConst.KEY_RECORDS, all.getJSONArray(BackupConst.KEY_RECORDS));
        try (JsonReader reader = new JsonReader(new StringReader(wrapper.toString()))) {
            return CodeRecordsBackup.readRecords(reader);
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
            ByteArrayOutputStream out = new ByteArrayOutputStream();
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
