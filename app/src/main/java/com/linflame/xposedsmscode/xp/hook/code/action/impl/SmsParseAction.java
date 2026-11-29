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

import java.io.File;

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

        // 从"短信自带时间"到"我们拿到它"的间隔：能区分是上游投递慢还是模块处理慢。
        // 注意运营商给的时间可能有偏差，几百毫秒内属正常。
        XLog.i("SMS lag: %d ms (from %s, timestamp=%d)",
                System.currentTimeMillis() - smsTimestamp,
                mFromParts ? "cloud/provider" : "pdus", smsTimestamp);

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
        // SIM 号码：以「卡」（ICCID）为身份，而不是卡槽。
        // 换槽/换卡后号码跟着卡走，历史记录也不会被重新归类。
        Integer simSlot = mSmsMsg.getSimSlot();
        int subIdForSim = mSmsMsg.getSubId() != null ? mSmsMsg.getSubId() : -1;
        String iccId = com.linflame.xposedsmscode.common.utils.SimCardConfigStore
                .iccIdForSubId(mPhoneContext, subIdForSim);
        if (TextUtils.isEmpty(iccId) && simSlot != null && simSlot >= 0) {
            iccId = com.linflame.xposedsmscode.common.utils.SimCardConfigStore
                    .iccIdForSlot(mPhoneContext, simSlot);
        }
        com.linflame.xposedsmscode.common.utils.SimCardConfigStore.Config simConfig =
                com.linflame.xposedsmscode.common.utils.SimCardConfigStore
                        .configForIccId(xsp, iccId);
        if (simConfig != null && simConfig.hasNumber()) {
            mSmsMsg.setSimNumber(simConfig.fullNumber());
        } else if (simSlot != null && simSlot >= 0) {
            // 旧行为兜底：没有按卡配置时按卡槽读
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
        } else {
            SmsMsg prevSmsMsg = EntityStoreManager.loadEntityFromFile(
                    phoneStoreDir(mPhoneContext), EntityType.PREV_SMS_MSG, SmsMsg.class);
            boolean prefDedup = XSPUtils.deduplicateSms(xsp);
            if (prevSmsMsg != null) {
                long delta = Math.abs(timestamp - prevSmsMsg.getDate());
                boolean sameBody = msgBody.equals(prevSmsMsg.getBody());
                boolean sameSender = sender.equals(prevSmsMsg.getSender());

                if (prefDedup && delta <= 15000
                        && ((sameSender && smsCode.equals(prevSmsMsg.getSmsCode())) || sameBody)) {
                    duplicated = true;
                    XLog.i("Duplicated message, ignore");
                } else if (delta <= 10000 && sameBody && !sameSender) {
                    // 同一条短信被厂商云通道与电话通道各投递一次时，两边给的号码可能不同，
                    // 持久化指纹（含 sender）对不上，这里按正文相同判重，避免记录/通知两次。
                    duplicated = true;
                    XLog.i("Duplicated across channels (same body, different sender), ignore");
                } else if (delta <= 15000 && !TextUtils.isEmpty(smsCode)
                        && smsCode.equals(prevSmsMsg.getSmsCode())) {
                    // 同一个验证码同时走了短信通道和 OPPO 服务号通道：服务号那边是系统提取后的
                    // 文本（"验证码：3089，请勿泄露，点击查看详情…"），正文对不上，只能按
                    // 验证码 + 时间窗判重，避免记录/自动输入两次。
                    duplicated = true;
                    XLog.i("Duplicated across channels (same code), ignore");
                }
            }
            // 无论是否开启过滤重复，都要记住上一条，跨通道判重才有依据
            EntityStoreManager.storeEntityToFile(phoneStoreDir(mPhoneContext), EntityType.PREV_SMS_MSG, mSmsMsg);
        }

        bundle.putBoolean(SMS_DUPLICATED, duplicated);
        return bundle;
    }

    /**
     * 电话进程自己可写的目录。模块 App 的外部目录（/sdcard/Android/data/...）
     * 对 uid 1001 不可写，旧实现每次都会抛 ENOENT，导致"上一条短信"记不下来、
     * 跨通道判重失效。
     */
    private static File phoneStoreDir(Context phoneContext) {
        File dir = new File(phoneContext.getFilesDir(), "xsmscode");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }


}
