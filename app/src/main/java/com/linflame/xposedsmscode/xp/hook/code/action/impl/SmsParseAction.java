package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;

import com.linflame.xposedsmscode.BuildConfig;
import com.linflame.xposedsmscode.common.constant.PrefConst;
import com.linflame.xposedsmscode.common.utils.AppIconRuleStore;
import com.linflame.xposedsmscode.common.utils.SmsCodeUtils;
import com.linflame.xposedsmscode.common.utils.SmsMessageUtils;
import com.linflame.xposedsmscode.common.utils.StringUtils;
import com.linflame.xposedsmscode.common.utils.XLog;
import com.linflame.xposedsmscode.common.utils.XSPUtils;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;
import com.linflame.xposedsmscode.feature.store.EntityStoreManager;
import com.linflame.xposedsmscode.feature.store.EntityType;
import com.linflame.xposedsmscode.xp.hook.code.ProcessedSmsStore;
import com.linflame.xposedsmscode.xp.hook.code.action.CallableAction;

import android.content.SharedPreferences;

/**
 * 解析短信中的验证码
 */
public class SmsParseAction extends CallableAction {

    public static final String SMS_MSG = "sms_msg";
    public static final String SMS_DUPLICATED = "sms_duplicated";

    private Intent mSmsIntent;

    // 非 Intent 通道（厂商云短信）用这些字段代替 PDU
    private boolean mFromParts;
    private String mPartsSender;
    private String mPartsBody;
    private long mPartsTimestamp;
    private Integer mPartsSubId;
    private Integer mPartsSimSlot;

    public SmsParseAction(Context pluginContext, Context phoneContext, SmsMsg smsMsg, SharedPreferences xsp) {
        super(pluginContext, phoneContext, smsMsg, xsp);
    }

    public void setSmsIntent(Intent smsIntent) {
        mSmsIntent = smsIntent;
    }

    /**
     * 走"没有 PDU"的通道：直接用号码 + 正文解析。
     */
    public void setSmsParts(String sender, String body, long timestampMillis, Integer subId, Integer simSlot) {
        mFromParts = true;
        mPartsSender = sender;
        mPartsBody = body;
        mPartsTimestamp = timestampMillis;
        mPartsSubId = subId;
        mPartsSimSlot = simSlot;
    }

    @Override
    public Bundle action() {
        return parseSmsMsg();
    }

    private Bundle parseSmsMsg() {
        final long smsTimestamp;
        if (mFromParts) {
            mSmsMsg = SmsMsg.fromParts(mPartsSender, mPartsBody, mPartsSubId, mPartsSimSlot);
            smsTimestamp = mPartsTimestamp > 0 ? mPartsTimestamp : System.currentTimeMillis();
            XLog.i("SMS from non-PDU channel: subId=%s, simSlot=%s, timestamp=%s",
                    mSmsMsg.getSubId(), mSmsMsg.getSimSlot(), smsTimestamp);
        } else {
            mSmsMsg = SmsMsg.fromIntent(mSmsIntent, mPhoneContext);
            smsTimestamp = SmsMessageUtils.getTimestampMillis(mSmsIntent);
            XLog.i("SMS routing: subId=%s, simSlot=%s, extras=%s",
                    mSmsMsg.getSubId(), mSmsMsg.getSimSlot(),
                    (mSmsIntent != null && mSmsIntent.getExtras() != null) ? mSmsIntent.getExtras().keySet() : "none");
        }

        String sender = mSmsMsg.getSender();
        String msgBody = mSmsMsg.getBody();
        if (BuildConfig.DEBUG) {
            XLog.d("Sender: %s", sender);
            XLog.d("Body: %s", msgBody);
        } else {
            XLog.d("Sender: %s", StringUtils.escape(sender));
            XLog.d("Body: %s", StringUtils.escape(msgBody));
        }

        if (TextUtils.isEmpty(sender) || TextUtils.isEmpty(msgBody)) {
            return null;
        }

        Context ctx = (mPluginContext != null) ? mPluginContext : mPhoneContext;
        String smsCode = SmsCodeUtils.parseSmsCodeIfExists(ctx, msgBody, xsp);
        if (TextUtils.isEmpty(smsCode)) { // isn't code message
            return null;
        }

        mSmsMsg.setSmsCode(smsCode);
        String parsedCompany = SmsCodeUtils.parseCompany(msgBody);
        mSmsMsg.setCompany(parsedCompany);
        AppIconRuleStore.Rule iconRule = AppIconRuleStore.find(xsp, parsedCompany);
        if (iconRule != null) {
            if (!TextUtils.isEmpty(iconRule.label)) {
                mSmsMsg.setCompany(iconRule.label);
            }
            mSmsMsg.setIconPackage(iconRule.packageName);
        }
        long timestamp = System.currentTimeMillis();
        mSmsMsg.setDate(timestamp);

        // 原始 PDU 时间在 raw 表重放时保持不变，用它与发送方、正文、验证码组成指纹。
        Integer simSlot = mSmsMsg.getSimSlot();
        if (simSlot != null && simSlot >= 0) {
            String prefixKey = simSlot == 0 ? PrefConst.KEY_SIM_SLOT1_PREFIX : PrefConst.KEY_SIM_SLOT2_PREFIX;
            String numberKey = simSlot == 0 ? PrefConst.KEY_SIM_SLOT1_NUMBER : PrefConst.KEY_SIM_SLOT2_NUMBER;
            String prefix = xsp.getString(prefixKey, "");
            String number = xsp.getString(numberKey, "");
            if (!TextUtils.isEmpty(number)) {
                mSmsMsg.setSimNumber(prefix + number);
            }
        }

        int subId = mSmsMsg.getSubId() != null ? mSmsMsg.getSubId() : -1;
        String fingerprint = ProcessedSmsStore.fingerprint(sender, smsTimestamp, msgBody, smsCode, subId);
        boolean alreadyProcessed = !ProcessedSmsStore.markIfNew(
                mPhoneContext, fingerprint, smsTimestamp);

        Bundle bundle = new Bundle();
        bundle.putParcelable(SMS_MSG, mSmsMsg);

        // 去除重复短信：持久化指纹优先，其次保留原有的 15 秒短时去重。
        boolean duplicated = alreadyProcessed;
        if (alreadyProcessed) {
            XLog.i("Duplicated message skipped by persistent fingerprint");
        } else if (XSPUtils.deduplicateSms(xsp)) {
            SmsMsg prevSmsMsg = EntityStoreManager.loadEntityFromFile(EntityType.PREV_SMS_MSG, SmsMsg.class);
            if (prevSmsMsg != null) {
                if (Math.abs(timestamp - prevSmsMsg.getDate()) <= 15000) {
                    if ((sender.equals(prevSmsMsg.getSender()) && smsCode.equals(prevSmsMsg.getSmsCode()))
                            || msgBody.equals(prevSmsMsg.getBody())) {
                        duplicated = true;
                        XLog.d("Duplicated message, ignore");
                    }
                }
            }
            // 保存当前验证码记录 Action
            EntityStoreManager.storeEntityToFile(EntityType.PREV_SMS_MSG, mSmsMsg);
        }

        bundle.putBoolean(SMS_DUPLICATED, duplicated);
        return bundle;
    }


}
