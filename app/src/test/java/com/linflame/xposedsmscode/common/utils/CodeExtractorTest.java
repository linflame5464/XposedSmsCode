package com.linflame.xposedsmscode.common.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CodeExtractorTest {

    @Test
    public void fallbackExtractsSixDigitCodeFromChineseVerification() {
        String body = "【小红书】您的验证码是: 145675，用于手机号登录，5分钟内有效。";
        assertEquals("145675", CodeExtractor.fallback(body));
    }

    @Test
    public void fallbackExtractsEnglishVerification() {
        assertEquals("1234", CodeExtractor.fallback("Your verification code: 1234"));
    }

    @Test
    public void fallbackIgnoresNonVerificationText() {
        assertEquals("", CodeExtractor.fallback("今天天气不错，123456 是无关数字"));
    }

    @Test
    public void fallbackPrefersSixDigitCandidate() {
        String body = "验证码 1234 或 654321，请使用后者";
        assertEquals("654321", CodeExtractor.fallback(body));
    }

    @Test
    public void fallbackReturnsFirstWhenNoSixDigit() {
        assertEquals("12345678", CodeExtractor.fallback("校验码：12345678"));
    }

    @Test
    public void keywordReturnsFirstMatch() {
        assertEquals("验证码", CodeExtractor.parseKeyword("验证码|校验码", "您的验证码是 123456"));
    }

    @Test
    public void keywordReturnsEmptyWhenNoMatch() {
        assertEquals("", CodeExtractor.parseKeyword("验证码", "今天天气不错"));
    }

    @Test
    public void fallbackHandlesNull() {
        assertEquals("", CodeExtractor.fallback(null));
    }
}
