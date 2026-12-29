package com.linflame.xposedsmscode.feature.backup;

import com.google.gson.stream.JsonWriter;
import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import java.io.Closeable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * SmsCode rules exporter
 */
public class RuleExporter implements Closeable {

    private final JsonWriter mJsonWriter;

    public RuleExporter(OutputStream out) {
        mJsonWriter = new JsonWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        mJsonWriter.setIndent("\t"); // pretty print
    }

    public RuleExporter(File file) throws FileNotFoundException {
        this(new FileOutputStream(file));
    }

    public void doExport(List<SmsCodeRule> ruleList) throws IOException {
        mJsonWriter.beginObject();
        mJsonWriter.name(BackupConst.KEY_VERSION).value(BackupConst.BACKUP_VERSION);
        // Keep built-ins, disabled rules and malformed historical rows away from old clients.
        List<SmsCodeRule> extraRules = new ArrayList<>();
        mJsonWriter.name(BackupConst.KEY_RULES).beginArray();
        for (SmsCodeRule rule : ruleList) {
            if (RuleDefaults.CUSTOM.equals(rule.getKind()) && rule.isEnabled() && RuleDefaults.isValid(rule)) {
                exportRule(rule, true);
            } else {
                extraRules.add(rule);
            }
        }
        mJsonWriter.endArray();
        mJsonWriter.name(BackupConst.KEY_EXTRA_RULES).beginArray();
        for (SmsCodeRule rule : extraRules) {
            // Even if migrated as enabled, an invalid custom rule can only be restored disabled.
            exportRule(rule, RuleDefaults.isBuiltIn(rule.getKind()) && rule.isEnabled());
        }
        mJsonWriter.endArray();
        mJsonWriter.endObject();
    }

    private void exportRule(SmsCodeRule rule, boolean enabled) throws IOException {
        mJsonWriter.beginObject();
        mJsonWriter.name(BackupConst.KEY_KIND).value(rule.getKind());
        mJsonWriter.name(BackupConst.KEY_NAME).value(rule.getName() == null ? "" : rule.getName());
        mJsonWriter.name(BackupConst.KEY_DESCRIPTION).value(rule.getDescription() == null ? "" : rule.getDescription());
        mJsonWriter.name(BackupConst.KEY_ENABLED).value(enabled);
        mJsonWriter.name(BackupConst.KEY_PRIORITY).value(rule.getPriority());
        mJsonWriter.name(BackupConst.KEY_COMPANY).value(rule.getCompany() == null ? "" : rule.getCompany());
        mJsonWriter.name(BackupConst.KEY_CODE_KEYWORD).value(rule.getCodeKeyword());
        mJsonWriter.name(BackupConst.KEY_CODE_REGEX).value(rule.getCodeRegex());
        mJsonWriter.endObject();
    }

    @Override
    public void close() throws IOException {
        mJsonWriter.close();
    }
}
