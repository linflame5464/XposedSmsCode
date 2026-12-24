package com.linflame.xposedsmscode.feature.backup;

import android.content.Context;

import com.linflame.xposedsmscode.feature.backup.exception.BackupInvalidException;
import com.linflame.xposedsmscode.feature.backup.exception.VersionInvalidException;
import com.linflame.xposedsmscode.feature.backup.exception.VersionMissedException;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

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
        JsonReader jsonReader = new JsonReader(new InputStreamReader(mJsonStream, StandardCharsets.UTF_8));

        try {
            JsonElement jsonElement = JsonParser.parseReader(jsonReader);
            if(!jsonElement.isJsonObject()) {
                throw new BackupInvalidException();
            }
            JsonObject jsonObject = jsonElement.getAsJsonObject();

            if(jsonObject.has(BackupConst.KEY_VERSION)) {
                int version = jsonObject.get(BackupConst.KEY_VERSION).getAsInt();
                if (version == 1) {
                    doImportVersion1(context, jsonObject);
                } else {
                    throw new VersionInvalidException("Invalid backup version");
                }
            } else {
                throw new VersionMissedException("Backup version property missed");
            }
        } catch (JsonParseException ex) {
            // json syntax exception or json parse exception
            throw new BackupInvalidException(ex);
        }

    }

    private void doImportVersion1(Context context, JsonObject jsonObject) throws BackupInvalidException {
        JsonElement rules = jsonObject.get(BackupConst.KEY_RULES);
        if (rules == null || !rules.isJsonArray()) throw new BackupInvalidException();
        JsonArray ruleArray = rules.getAsJsonArray();
        List<SmsCodeRule> ruleList = new ArrayList<>(ruleArray.size());
        for (JsonElement ruleJson : ruleArray) {
            if (!ruleJson.isJsonObject()) throw new BackupInvalidException();
            ruleList.add(readRule(ruleJson.getAsJsonObject()));
        }
        if (!ruleList.isEmpty()) DBManager.get(context).addSmsCodeRules(ruleList);
    }

    private SmsCodeRule readRule(JsonObject ruleObject) throws BackupInvalidException {
        try {
            JsonElement companyElement = ruleObject.get(BackupConst.KEY_COMPANY);
            String company = companyElement == null || companyElement.isJsonNull()
                    ? "" : companyElement.getAsString();
            String codeKeyword = ruleObject.get(BackupConst.KEY_CODE_KEYWORD).getAsString();
            String codeRegex = ruleObject.get(BackupConst.KEY_CODE_REGEX).getAsString();

            return new SmsCodeRule(company, codeKeyword, codeRegex);
        } catch (Exception e) {
            throw new BackupInvalidException(e);
        }
    }

    @Override
    public void close() throws IOException {
        mJsonStream.close();
    }
}
