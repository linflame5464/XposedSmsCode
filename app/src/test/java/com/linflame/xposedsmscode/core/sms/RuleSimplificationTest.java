package com.linflame.xposedsmscode.core.sms;

import com.linflame.xposedsmscode.core.constant.SmsCodeConst;
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule;

import org.junit.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RuleSimplificationTest {
    private static SmsCodeRule rule(List<SmsCodeRule> rules, String kind) {
        for (SmsCodeRule rule : rules) if (kind.equals(rule.getKind())) return rule;
        return null;
    }

    private static CodeExtractor.Match match(String body) {
        return CodeExtractor.find(RuleDefaults.create(), body, SmsCodeConst.VERIFICATION_KEYWORDS_REGEX);
    }

    @Test public void whatsAppRuleRemovedAndCodigoFoldedIntoMultilingual() {
        List<SmsCodeRule> rules = RuleDefaults.create();
        assertEquals(8, rules.size());
        assertFalse(RuleDefaults.isBuiltIn("whatsapp"));
        assertTrue(rule(rules, "whatsapp") == null);
        SmsCodeRule multilingual = rule(rules, RuleDefaults.MULTILINGUAL);
        assertNotNull(multilingual);
        assertTrue(Pattern.compile(multilingual.getCodeKeyword()).matcher("tu código es").find());
        assertFalse(RuleDefaults.LEGACY_MULTILINGUAL_KEYWORD.equals(multilingual.getCodeKeyword()));
    }

    @Test public void existingWhatsAppMessagesStillResolveAfterRemoval() {
        CodeExtractor.Match chinese = match(
                "<#> 您的 WhatsApp 验证码: 499-201\n请不要与其他人共享这个密码\n4sgLq1p5sV6");
        assertNotNull(chinese);
        assertEquals(RuleDefaults.CHINESE, chinese.rule().getKind());
        assertEquals("499201", chinese.code());

        CodeExtractor.Match spanish = match("WhatsApp: tu código es 123-456");
        assertNotNull(spanish);
        assertEquals(RuleDefaults.MULTILINGUAL, spanish.rule().getKind());
        assertEquals("123456", spanish.code());

        CodeExtractor.Match english = match("Your WhatsApp verification code is 123-456");
        assertNotNull(english);
        assertEquals(RuleDefaults.INTERNATIONAL, english.rule().getKind());
        assertEquals("123456", english.code());
    }
}
