package com.linflame.xposedsmscode.feature.backup;

import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class RuleImporterLegacyTest {
    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Test public void oldBackupSkipsRemovedRuleAndMigratesMultilingualKeyword() throws Exception {
        String oldKeyword = json(RuleDefaults.LEGACY_MULTILINGUAL_KEYWORD);
        String backup = "{\"version\":1,\"rules\":["
                + "{\"kind\":\"whatsapp\",\"company\":\"(?i)WhatsApp\","
                + "\"code_keyword\":\"验证码\",\"code_regex\":\"[0-9]{6}\","
                + "\"enabled\":true,\"priority\":180},"
                + "{\"kind\":\"multilingual\",\"company\":\"\","
                + "\"code_keyword\":\"" + oldKeyword + "\",\"code_regex\":\"[0-9]{4,8}\","
                + "\"enabled\":true,\"priority\":80}],\"extra_rules\":[]}";
        List<SmsCodeRule> restored;
        try (RuleImporter importer = new RuleImporter(new ByteArrayInputStream(backup.getBytes(StandardCharsets.UTF_8)))) {
            restored = importer.readRules();
        }
        assertEquals(1, restored.size());
        SmsCodeRule rule = restored.get(0);
        assertNotNull(rule);
        assertEquals(RuleDefaults.MULTILINGUAL, rule.getKind());
        assertEquals(RuleDefaults.MULTILINGUAL_KEYWORD, rule.getCodeKeyword());
    }
}
