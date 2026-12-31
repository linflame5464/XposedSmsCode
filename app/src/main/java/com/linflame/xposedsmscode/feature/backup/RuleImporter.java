package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.linflame.xposedsmscode.feature.backup.exception.BackupInvalidException;
import com.linflame.xposedsmscode.feature.backup.exception.VersionInvalidException;
import com.linflame.xposedsmscode.feature.backup.exception.VersionMissedException;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * SmsCode rule importer
 */
public class RuleImporter implements Closeable {

    private final InputStream mJsonStream;

    public RuleImporter(InputStream in) {
        mJsonStream = in;
    }

    public RuleImporter(File file) throws FileNotFoundException {
        this(new FileInputStream(file));
    }

    /** Merge the backup into the local rules without clearing existing entries. */
    public void doImport(Context context) throws BackupInvalidException {
        List<SmsCodeRule> rules = readRules();
        if (!rules.isEmpty()) DBManager.get(context).addSmsCodeRules(rules);
    }

    /** Validate both sections before any database or settings changes. */
    List<SmsCodeRule> readRules() throws BackupInvalidException {
        try {
            JsonElement root = JsonParser.parseReader(new InputStreamReader(mJsonStream, StandardCharsets.UTF_8));
            if (!root.isJsonObject()) throw new BackupInvalidException();
            JsonObject backup = root.getAsJsonObject();
            JsonElement version = backup.get(BackupConst.KEY_VERSION);
            if (version == null) {
                throw new VersionMissedException("Backup version property missed");
            }
            if (!version.isJsonPrimitive()
                    || !String.valueOf(BackupConst.BACKUP_VERSION).equals(version.getAsString())) {
                throw new VersionInvalidException("Invalid backup version");
            }
            List<SmsCodeRule> rules = new ArrayList<>();
            Set<String> builtIns = new HashSet<>();
            readSection(backup.get(BackupConst.KEY_RULES), rules, builtIns);
            if (backup.has(BackupConst.KEY_EXTRA_RULES)) {
                readSection(backup.get(BackupConst.KEY_EXTRA_RULES), rules, builtIns);
            }
            return rules;
        } catch (JsonParseException ex) {
            throw new BackupInvalidException(ex);
        }
    }

    private static void readSection(JsonElement section, List<SmsCodeRule> rules, Set<String> builtIns)
            throws BackupInvalidException {
        if (section == null || !section.isJsonArray()) throw new BackupInvalidException();
        for (JsonElement item : section.getAsJsonArray()) {
            if (!item.isJsonObject()) throw new BackupInvalidException();
            JsonObject json = item.getAsJsonObject();
            SmsCodeRule rule = readRule(json);
            if (rule == null) continue;
            if (!RuleDefaults.isValid(rule)) {
                // Legacy databases could contain broken regexes. Preserve them for repair, never matching.
                if (!RuleDefaults.CUSTOM.equals(rule.getKind())
                        || (json.has(BackupConst.KEY_ENABLED) && rule.isEnabled())) {
                    throw new BackupInvalidException("Invalid rule");
                }
                rule.setEnabled(false);
            }
            if (RuleDefaults.isBuiltIn(rule.getKind()) && !builtIns.add(rule.getKind())) {
                throw new BackupInvalidException("Duplicate built-in rule");
            }
            rules.add(rule);
        }
    }

    private static SmsCodeRule readRule(JsonObject item) throws BackupInvalidException {
        JsonElement company = item.get(BackupConst.KEY_COMPANY);
        SmsCodeRule rule = new SmsCodeRule(
                company == null || company.isJsonNull() ? "" : string(item, BackupConst.KEY_COMPANY),
                string(item, BackupConst.KEY_CODE_KEYWORD), string(item, BackupConst.KEY_CODE_REGEX));
        if (item.has(BackupConst.KEY_KIND)) {
            String kind = string(item, BackupConst.KEY_KIND);
            // Older 5.0 backups contain the removed WhatsApp-only rule; ignore it on restore.
            if (RuleDefaults.LEGACY_WHATSAPP.equals(kind)) return null;
            if (!RuleDefaults.CUSTOM.equals(kind) && !RuleDefaults.isBuiltIn(kind)) {
                throw new BackupInvalidException("Invalid rule kind");
            }
            rule.setKind(kind);
        }

        // A missing v1 field must not clear a local label or re-enable a disabled rule.
        if (item.has(BackupConst.KEY_NAME)) rule.setName(string(item, BackupConst.KEY_NAME));
        if (item.has(BackupConst.KEY_DESCRIPTION)) {
            rule.setDescription(string(item, BackupConst.KEY_DESCRIPTION));
        }
        JsonElement enabled = item.get(BackupConst.KEY_ENABLED);
        if (enabled != null) {
            if (!enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean()) {
                throw new BackupInvalidException("Invalid rule enabled flag");
            }
            rule.setEnabled(enabled.getAsBoolean());
        }
        JsonElement priority = item.get(BackupConst.KEY_PRIORITY);
        if (priority != null) {
            // Do not let the disabled legacy-regex exception accept malformed metadata.
            if (!priority.isJsonPrimitive() || !priority.getAsJsonPrimitive().isNumber()
                    || !priority.getAsString().matches("[0-9]{1,3}")) {
                throw new BackupInvalidException("Invalid rule priority");
            }
            rule.setPriority(priority.getAsInt());
        }
        if (RuleDefaults.MULTILINGUAL.equals(rule.getKind())
                && RuleDefaults.LEGACY_MULTILINGUAL_KEYWORD.equals(rule.getCodeKeyword())) {
            rule.setCodeKeyword(RuleDefaults.MULTILINGUAL_KEYWORD);
        }
        return rule;
    }

    private static String string(JsonObject item, String key) throws BackupInvalidException {
        JsonElement value = item.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new BackupInvalidException("Invalid rule field: " + key);
        }
        return value.getAsString();
    }

    @Override
    public void close() throws IOException {
        mJsonStream.close();
    }
}
