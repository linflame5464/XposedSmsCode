package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.core.prefs.PrefSyncUtils;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.AppInfo;
import com.linflame.xposedsmscode.feature.store.EntityStoreManager;
import com.linflame.xposedsmscode.feature.store.EntityType;
import android.content.pm.PackageManager;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 导出 / 导入模块的设置项（SharedPreferences）。
 */
public final class SettingsBackup {

    private SettingsBackup() {
    }

    public static boolean exportSettings(Context context, Uri uri) {
        return exportSettings(context, uri, false);
    }

    /** Include WebDAV configuration only when the user opts in for a local backup. */
    public static boolean exportSettings(Context context, Uri uri, boolean includeWebDav) {
        SharedPreferences sp = getPreferences(context);
        android.os.Bundle supportedSettings = com.linflame.xposedsmscode.core.prefs.PrefDefaults.newBundle();
        try (JsonWriter writer = new JsonWriter(new OutputStreamWriter(
                context.getContentResolver().openOutputStream(uri), StandardCharsets.UTF_8))) {
            writer.setIndent("\t");
            writer.beginObject();
            writer.name(BackupConst.KEY_VERSION).value(BackupConst.BACKUP_VERSION);
            writer.name(BackupConst.KEY_SETTINGS).beginObject();
            for (Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
                // Keep WebDAV credentials out of cloud exports and local backups by default.
                if (isSimSettingKey(entry.getKey())
                        || (!includeWebDav && entry.getKey().startsWith("pref_webdav_"))) continue;
                if (supportedSettings.containsKey(entry.getKey())
                        || "ui_night_mode".equals(entry.getKey())) {
                    writeValue(writer, entry.getKey(), entry.getValue());
                }
            }
            writer.endObject();
            writer.name(BackupConst.KEY_SIM_CARDS).beginArray();
            for (int slot = 0; slot < 2; slot++) {
                String prefix = getString(sp, prefixKey(slot));
                String number = getString(sp, numberKey(slot));
                String remark = getString(sp, remarkKey(slot));
                if (number.isEmpty()) {
                    // 号码可能只存在「按卡（ICCID）」配置里，导出时补上，避免云端丢号码
                    com.linflame.xposedsmscode.core.sim.SimCardConfigStore.Config cfg =
                            com.linflame.xposedsmscode.core.sim.SimCardConfigStore
                                    .configForIccId(sp,
                                            com.linflame.xposedsmscode.core.sim.SimCardConfigStore
                                                    .iccIdForSlot(context, slot));
                    if (cfg != null && cfg.hasNumber()) {
                        prefix = cfg.prefix;
                        number = cfg.number;
                        if (remark.isEmpty()) {
                            remark = cfg.remark;
                        }
                    }
                }
                String full = prefix + number;
                if (full.isEmpty() && remark.isEmpty()) continue;
                writer.beginObject();
                writer.name(BackupConst.KEY_SLOT).value(slot);
                if (!full.isEmpty()) {
                    writer.name(BackupConst.KEY_SAVER).value(full);
                    writer.name(BackupConst.KEY_PREFIX).value(prefix);
                    writer.name(BackupConst.KEY_NUMBER).value(number);
                }
                if (!remark.isEmpty()) writer.name(BackupConst.KEY_SIM_REMARK).value(remark);
                writer.endObject();
            }
            writer.endArray();
            writer.name(BackupConst.KEY_BLOCKED_APPS).beginArray();
            for (AppInfo app : DBManager.get(context).queryAllBlockedApps()) {
                if (app.getPackageName() != null && !app.getPackageName().trim().isEmpty()) {
                    writer.value(app.getPackageName());
                }
            }
            writer.endArray();
            writer.endObject();
            return true;
        } catch (Throwable t) {
            XLog.e("Export settings failed", t);
            return false;
        }
    }

    /**
     * @return 成功写入的设置项数量；失败返回 -1
     */
    public static int importSettings(Context context, Uri uri) {
        SharedPreferences prefs = getPreferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        android.os.Bundle defaults = com.linflame.xposedsmscode.core.prefs.PrefDefaults.newBundle();
        List<SimCardBackup> simCards = new ArrayList<>();
        List<String> blockedApps = null;
        int count = 0;
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                context.getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (BackupConst.KEY_VERSION.equals(name)) {
                    reader.skipValue();
                } else if (BackupConst.KEY_SETTINGS.equals(name)) {
                    reader.beginObject();
                    while (reader.hasNext()) {
                        String key = reader.nextName();
                        if (readValue(reader, key, editor, defaults)) {
                            count++;
                        }
                    }
                    reader.endObject();
                } else if (BackupConst.KEY_SIM_CARDS.equals(name)) {
                    readSimCards(reader, simCards);
                } else if (BackupConst.KEY_BLOCKED_APPS.equals(name)) {
                    blockedApps = new ArrayList<>();
                    reader.beginArray();
                    while (reader.hasNext()) {
                        blockedApps.add(reader.nextString());
                    }
                    reader.endArray();
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();
            applySimCards(context, editor, simCards);
            applyBlockedApps(context, blockedApps);
            editor.apply();
            if (blockedApps != null) {
                PrefSyncUtils.broadcastPreferences(context);
            }
            return count;
        } catch (Throwable t) {
            XLog.e("Import settings failed", t);
            return -1;
        }
    }

    /** 用备份中的包名列表覆盖本机屏蔽输入列表；应用未安装时保留包名，安装后自然出现在列表中。 */
    private static void applyBlockedApps(Context context, List<String> packages) {
        if (packages == null) return;
        DBManager db = DBManager.get(context);
        List<AppInfo> existing = db.queryAllBlockedApps();
        if (!existing.isEmpty()) db.removeBlockedApps(existing);
        List<AppInfo> apps = new ArrayList<>();
        PackageManager pm = context.getPackageManager();
        Set<String> seen = new HashSet<>();
        for (String raw : packages) {
            if (raw == null) continue;
            String pkg = raw.trim();
            if (pkg.isEmpty() || !seen.add(pkg)) continue;
            String label = pkg;
            try {
                label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
            } catch (Throwable ignored) {
                // 新手机尚未安装该应用时只保存包名，不阻塞恢复。
            }
            apps.add(new AppInfo(pkg, label, true));
        }
        if (!apps.isEmpty()) db.insertOrReplaceInTx(AppInfo.class, apps);
        EntityStoreManager.storeEntitiesToFile(EntityType.BLOCKED_APP, db.queryAllBlockedApps());
    }

    private static void writeValue(JsonWriter writer, String key, Object value) throws Exception {
        if (value instanceof Boolean) {
            writer.name(key).value((Boolean) value);
        } else if (value instanceof Integer) {
            writer.name(key).value((Integer) value);
        } else if (value instanceof Long) {
            writer.name(key).value((Long) value);
        } else if (value instanceof Float) {
            writer.name(key).value((Float) value);
        } else if (value instanceof String) {
            writer.name(key).value((String) value);
        }
    }

    private static boolean readValue(JsonReader reader, String key, SharedPreferences.Editor editor, android.os.Bundle defaults)
            throws Exception {
        if (isSimSettingKey(key)) {
            reader.skipValue();
            return false;
        }
        Object expected = defaults.get(key);
        if ("ui_night_mode".equals(key)) {
            if (reader.peek() != JsonToken.NUMBER) throw new IllegalArgumentException("Invalid theme value");
            int mode = reader.nextInt();
            if (mode != -1 && mode != 1 && mode != 2) throw new IllegalArgumentException("Invalid theme mode");
            editor.putInt(key, mode);
            return true;
        }
        if (expected == null) { reader.skipValue(); return false; }

        if (expected instanceof Boolean) {
            if (reader.peek() != JsonToken.BOOLEAN) {
                throw new IllegalArgumentException("Invalid preference type: " + key);
            }
            editor.putBoolean(key, reader.nextBoolean());
            return true;
        }

        if (expected instanceof String) {
            String text;
            if (reader.peek() == JsonToken.STRING) {
                text = reader.nextString();
            } else if (reader.peek() == JsonToken.NUMBER) {
                // 旧备份可能把数字设置保存为 JSON number；按字符串配置读取。
                text = reader.nextString();
            } else {
                throw new IllegalArgumentException("Invalid preference type: " + key);
            }
            if (PrefConst.KEY_UI_STYLE.equals(key) && !PrefConst.UI_STYLE_MIUIX.equals(text)
                    && !PrefConst.UI_STYLE_MATERIAL3.equals(text)
                    && !"material".equals(text)) throw new IllegalArgumentException("Invalid UI style");
            if (PrefConst.KEY_WEBDAV_SCHEDULE_SCOPE.equals(key)
                    && !"settings".equals(text) && !"records".equals(text)
                    && !"all".equals(text)) throw new IllegalArgumentException("Invalid schedule scope");
            if (PrefConst.KEY_SMSCODE_KEYWORDS.equals(key)) java.util.regex.Pattern.compile(text);
            if (PrefConst.KEY_AUTO_INPUT_CODE_DELAY.equals(key) || PrefConst.KEY_NOTIFICATION_RETENTION_TIME.equals(key)) {
                double number = Double.parseDouble(text);
                if (!Double.isFinite(number) || number < 0) throw new IllegalArgumentException("Invalid duration");
            }
            editor.putString(key, text);
            return true;
        }

        if (reader.peek() != JsonToken.NUMBER) {
            throw new IllegalArgumentException("Invalid preference type: " + key);
        }
        String number = reader.nextString();
        if (expected instanceof Integer) {
            if (number.contains(".") || number.contains("e") || number.contains("E")) {
                throw new IllegalArgumentException("Invalid integer preference: " + key);
            }
            editor.putInt(key, Integer.parseInt(number));
        } else if (expected instanceof Long) {
            if (number.contains(".") || number.contains("e") || number.contains("E")) {
                throw new IllegalArgumentException("Invalid long preference: " + key);
            }
            editor.putLong(key, Long.parseLong(number));
        } else if (expected instanceof Float) {
            float value = Float.parseFloat(number);
            if (!Float.isFinite(value)) throw new IllegalArgumentException("Invalid float preference: " + key);
            editor.putFloat(key, value);
        } else {
            reader.skipValue();
            return false;
        }
        return true;
    }

    private static boolean isSimSettingKey(String key) {
        return PrefConst.KEY_SIM_SLOT1_REMARK.equals(key)
                || PrefConst.KEY_SIM_SLOT2_REMARK.equals(key)
                || PrefConst.KEY_SIM_SLOT1_PREFIX.equals(key)
                || PrefConst.KEY_SIM_SLOT2_PREFIX.equals(key)
                || PrefConst.KEY_SIM_SLOT1_NUMBER.equals(key)
                || PrefConst.KEY_SIM_SLOT2_NUMBER.equals(key);
    }

    private static String remarkKey(int slot) {
        return slot == 0 ? PrefConst.KEY_SIM_SLOT1_REMARK : PrefConst.KEY_SIM_SLOT2_REMARK;
    }

    private static String prefixKey(int slot) {
        return slot == 0 ? PrefConst.KEY_SIM_SLOT1_PREFIX : PrefConst.KEY_SIM_SLOT2_PREFIX;
    }

    private static String numberKey(int slot) {
        return slot == 0 ? PrefConst.KEY_SIM_SLOT1_NUMBER : PrefConst.KEY_SIM_SLOT2_NUMBER;
    }

    private static String getString(SharedPreferences prefs, String key) {
        return key == null ? "" : prefs.getString(key, "").trim();
    }

    private static void readSimCards(JsonReader reader, List<SimCardBackup> out) throws Exception {
        reader.beginArray();
        while (reader.hasNext()) {
            SimCardBackup card = new SimCardBackup();
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                switch (name) {
                    case BackupConst.KEY_SLOT:
                        card.slot = reader.nextInt();
                        break;
                    case BackupConst.KEY_SAVER:
                        card.saver = nextString(reader);
                        break;
                    case BackupConst.KEY_PREFIX:
                        card.prefix = nextString(reader);
                        break;
                    case BackupConst.KEY_NUMBER:
                        card.number = nextString(reader);
                        break;
                    case BackupConst.KEY_SIM_REMARK:
                        card.remark = nextString(reader);
                        break;
                    default:
                        reader.skipValue();
                        break;
                }
            }
            reader.endObject();
            if (card.slot >= 0 || card.fullNumber().length() > 0 || card.remark != null) {
                out.add(card);
            }
        }
        reader.endArray();
    }

    /**
     * 导入 SIM 卡信息：
     * 1. 手机号码优先匹配，号码相同即使备注不同也视为同一张卡；
     * 2. 本机已有备注时保留本机备注，本机没有备注才使用备份备注；
     * 3. 没有匹配时才按原卡槽/空闲卡槽落位，避免产生重复卡。
     */
    private static void applySimCards(Context context, SharedPreferences.Editor editor,
            List<SimCardBackup> cards) {
        if (cards.isEmpty()) return;
        SharedPreferences prefs = getPreferences(context);
        Map<Integer, String> localRemarks = new HashMap<>();
        Map<Integer, String> localNumbers = new HashMap<>();
        for (int slot = 0; slot < 2; slot++) {
            String remark = getString(prefs, remarkKey(slot));
            String prefix = getString(prefs, prefixKey(slot));
            String number = getString(prefs, numberKey(slot));
            if (number.isEmpty()) {
                // 本机号码可能只存在「按卡（ICCID）」配置里：视为本机已有号码，
                // 并把号码写回卡槽配置，避免被云端备份覆盖。
                com.linflame.xposedsmscode.core.sim.SimCardConfigStore.Config cfg =
                        com.linflame.xposedsmscode.core.sim.SimCardConfigStore
                                .configForIccId(prefs,
                                        com.linflame.xposedsmscode.core.sim.SimCardConfigStore
                                                .iccIdForSlot(context, slot));
                if (cfg != null && cfg.hasNumber()) {
                    number = cfg.number;
                    if (prefix.isEmpty()) {
                        prefix = cfg.prefix;
                    }
                    if (remark.isEmpty()) {
                        remark = cfg.remark;
                    }
                    editor.putString(prefixKey(slot), prefix);
                    editor.putString(numberKey(slot), number);
                    if (!remark.isEmpty()) {
                        editor.putString(remarkKey(slot), remark);
                    }
                }
            }
            if (!remark.isEmpty()) localRemarks.put(slot, remark);
            if (!number.isEmpty()) localNumbers.put(slot, number);
        }

        Set<Integer> usedSlots = new HashSet<>();
        Set<String> seenNumbers = new HashSet<>();
        for (SimCardBackup card : cards) {
            String full = card.fullNumber();
            String digits = digits(full);
            String remark = trim(card.remark);
            if (!digits.isEmpty() && !seenNumbers.add(digits)) continue;

            int target = -1;
            if (!digits.isEmpty()) {
                for (int slot = 0; slot < 2; slot++) {
                    String localNumber = localNumbers.get(slot);
                    if (localNumber != null && sameNumber(digits, localNumber)) {
                        target = slot;
                        break;
                    }
                }
            }
            if (target < 0 && card.slot >= 0 && card.slot < 2) {
                String localNumber = localNumbers.get(card.slot);
                // 原卡槽已有另一张号码不同的卡时不能覆盖。
                if (localNumber == null) target = card.slot;
            }
            if (target < 0 && digits.isEmpty() && !remark.isEmpty()) {
                for (int slot = 0; slot < 2; slot++) {
                    if (remark.equalsIgnoreCase(trim(localRemarks.get(slot)))) {
                        target = slot;
                        break;
                    }
                }
            }
            if (target < 0) {
                for (int slot = 0; slot < 2; slot++) {
                    if (!usedSlots.contains(slot) && !localNumbers.containsKey(slot)
                            && !localRemarks.containsKey(slot)) {
                        target = slot;
                        break;
                    }
                }
            }
            if (target < 0 || usedSlots.contains(target)) continue;
            usedSlots.add(target);

            // 本机备注优先；本机没有备注才采用备份备注。
            if (!localRemarks.containsKey(target) && !remark.isEmpty()) {
                editor.putString(remarkKey(target), remark);
            }
            if (!localNumbers.containsKey(target) && !digits.isEmpty()) {
                String prefix = trim(card.prefix);
                String number = trim(card.number);
                if (number.isEmpty()) number = full;
                editor.putString(prefixKey(target), prefix);
                editor.putString(numberKey(target), number);
            }
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String digits(String value) {
        String digits = trim(value).replaceAll("[^0-9]", "");
        return digits.length() > 11 ? digits.substring(digits.length() - 11) : digits;
    }

    private static boolean sameNumber(String a, String b) {
        String da = digits(a);
        String db = digits(b);
        return !da.isEmpty() && da.equals(db);
    }

    private static String nextString(JsonReader reader) throws Exception {
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull();
            return null;
        }
        return reader.nextString();
    }

    private static final class SimCardBackup {
        int slot = -1;
        String saver;
        String prefix;
        String number;
        String remark;

        String fullNumber() {
            if (saver != null && !saver.trim().isEmpty()) return saver.trim();
            return trim(prefix) + trim(number);
        }
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
    }
}

