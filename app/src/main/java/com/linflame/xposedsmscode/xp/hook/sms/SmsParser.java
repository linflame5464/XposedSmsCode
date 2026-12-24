package com.linflame.xposedsmscode.xp.hook.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.core.prefs.XSPUtils;
import com.linflame.xposedsmscode.core.sim.SimCardConfigStore;
import com.linflame.xposedsmscode.core.sms.SmsCodeUtils;
import com.linflame.xposedsmscode.core.sms.SmsMessageUtils;
import com.linflame.xposedsmscode.core.util.AppIconRuleStore;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

/** Read-only parsing. A timed-out task can never publish a receipt, record or notification. */
final class SmsParser {
    private SmsParser() {}

    record Parsed(SmsMsg message, long originalTime) {}

    static Parsed parse(Context phone, SmsEnvelope input, SharedPreferences prefs) {
        boolean fromIntent = input.getSource() == SmsEnvelope.Source.INTENT;
        SmsMsg message = fromIntent
                ? SmsMessageUtils.decode(phone, input.getIntent())
                : SmsMsg.fromParts(input.getSender(), input.getBody(), input.getSubId(), input.getSimSlot());
        if (message == null || TextUtils.isEmpty(message.getSender()) || TextUtils.isEmpty(message.getBody())) return null;

        long originalTime = fromIntent ? message.getDate() : input.getTimestamp();
        String code = SmsCodeUtils.parseSmsCodeIfExists(phone, message.getBody(), prefs);
        if (TextUtils.isEmpty(code)) return null;
        message.setSmsCode(code);
        String company = SmsCodeUtils.parseCompany(message.getBody());
        message.setCompany(company);
        AppIconRuleStore.Rule rule = AppIconRuleStore.find(prefs, company);
        if (rule != null) {
            if (!TextUtils.isEmpty(rule.label)) message.setCompany(rule.label);
            message.setIconPackage(rule.packageName);
        }
        long received = System.currentTimeMillis();
        message.setDate(received);
        if (XSPUtils.recordSmsCodeEnabled(prefs)) attachCardSnapshot(phone, message, prefs);
        return new Parsed(message, originalTime > 0 ? originalTime : received);
    }

    private static void attachCardSnapshot(Context phone, SmsMsg message, SharedPreferences prefs) {
        Integer slot = message.getSimSlot();
        Integer sub = message.getSubId();
        String iccId = SimCardConfigStore.iccIdForSubId(phone, sub == null ? -1 : sub);
        if (TextUtils.isEmpty(iccId) && slot != null && slot >= 0) {
            iccId = SimCardConfigStore.iccIdForSlot(phone, slot);
        }
        SimCardConfigStore.Config config = SimCardConfigStore.configForIccId(prefs, iccId);
        if (config != null) {
            if (config.hasNumber()) message.setSimNumber(config.fullNumber());
        } else if (slot != null && (slot == 0 || slot == 1)) {
            // Compatibility for pre-ICCID settings. Never map an unknown slot to SIM 2.
            String prefixKey = slot == 0 ? PrefConst.KEY_SIM_SLOT1_PREFIX : PrefConst.KEY_SIM_SLOT2_PREFIX;
            String numberKey = slot == 0 ? PrefConst.KEY_SIM_SLOT1_NUMBER : PrefConst.KEY_SIM_SLOT2_NUMBER;
            String number = prefs.getString(numberKey, "");
            if (!TextUtils.isEmpty(number)) message.setSimNumber(prefs.getString(prefixKey, "") + number);
        }
    }
}
