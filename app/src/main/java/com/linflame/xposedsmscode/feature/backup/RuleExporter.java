package com.linflame.xposedsmscode.feature.backup;

import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.google.gson.stream.JsonWriter;

import java.io.Closeable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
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
        mJsonWriter.name(BackupConst.KEY_RULES).beginArray();
        for (SmsCodeRule rule : ruleList) {
            exportRule(rule);
        }
        mJsonWriter.endArray();
        mJsonWriter.endObject();
    }

    private void exportRule(SmsCodeRule rule) throws IOException {
        mJsonWriter.beginObject();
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
