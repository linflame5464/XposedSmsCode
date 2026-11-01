package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.common.utils.XLog;

import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 导出 / 导入模块的设置项（SharedPreferences）。
 */
public final class SettingsBackup {

    private SettingsBackup() {
    }

    public static boolean exportSettings(Context context, Uri uri) {
        SharedPreferences sp = getPreferences(context);
        android.os.Bundle supportedSettings = com.linflame.xposedsmscode.common.utils.PrefDefaults.newBundle();
        try (JsonWriter writer = new JsonWriter(new OutputStreamWriter(
                context.getContentResolver().openOutputStream(uri), StandardCharsets.UTF_8))) {
            writer.setIndent("\t");
            writer.beginObject();
            writer.name(BackupConst.KEY_VERSION).value(BackupConst.BACKUP_VERSION);
            writer.name(BackupConst.KEY_SETTINGS).beginObject();
            for (Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
                if (supportedSettings.containsKey(entry.getKey())
                        || "ui_night_mode".equals(entry.getKey())) {
                    writeValue(writer, entry.getKey(), entry.getValue());
                }
            }
            writer.endObject();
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
        Map<String, Boolean> importedBooleans = new java.util.HashMap<>();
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
                        if (readValue(reader, key, editor, importedBooleans)) {
                            count++;
                        }
                    }
                    reader.endObject();
                } else {
                    reader.skipValue();
                }
            }
            reader.endObject();
            boolean blockSms = importedBooleans.containsKey(PrefConst.KEY_BLOCK_SMS)
                    ? importedBooleans.get(PrefConst.KEY_BLOCK_SMS)
                    : prefs.getBoolean(PrefConst.KEY_BLOCK_SMS, false);
            if (blockSms) {
                editor.putBoolean(PrefConst.KEY_MARK_AS_READ, false);
                editor.putBoolean(PrefConst.KEY_DELETE_SMS, false);
            }
            editor.apply();
            return count;
        } catch (Throwable t) {
            XLog.e("Import settings failed", t);
            return -1;
        }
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

    private static boolean readValue(JsonReader reader, String key, SharedPreferences.Editor editor, Map<String, Boolean> importedBooleans)
            throws Exception {
        android.os.Bundle defaults = com.linflame.xposedsmscode.common.utils.PrefDefaults.newBundle();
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
            boolean booleanValue = reader.nextBoolean();
            importedBooleans.put(key, booleanValue);
            editor.putBoolean(key, booleanValue);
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

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
    }
}
