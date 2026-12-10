package com.linflame.xposedsmscode.xp.hook.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SmsEnvelopeTest {

    @Test
    public void fromPartsKeepsSenderBodyAndRouting() {
        SmsEnvelope envelope = SmsEnvelope.fromParts(
                "106940611388530",
                "【小红书】您的验证码是: 109729",
                1796930627846L,
                1,
                0
        );

        assertEquals(SmsEnvelope.Source.PARTS, envelope.getSource());
        assertEquals("106940611388530", envelope.getSender());
        assertEquals("【小红书】您的验证码是: 109729", envelope.getBody());
        assertEquals(1796930627846L, envelope.getTimestamp());
        assertEquals(Integer.valueOf(1), envelope.getSubId());
        assertEquals(Integer.valueOf(0), envelope.getSimSlot());
        assertFalse(envelope.isDeliverAction());
    }
}
