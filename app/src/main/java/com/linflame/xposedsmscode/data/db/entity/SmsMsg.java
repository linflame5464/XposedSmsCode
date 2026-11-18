package com.linflame.xposedsmscode.data.db.entity;

import android.content.Context;
import android.content.Intent;
import android.os.Parcel;
import android.os.Parcelable;
import android.telephony.SmsMessage;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;
import com.linflame.xposedsmscode.common.utils.SmsMessageUtils;
import com.linflame.xposedsmscode.common.utils.SmsRoutingUtils;

import org.greenrobot.greendao.annotation.Entity;
import org.greenrobot.greendao.annotation.Generated;
import org.greenrobot.greendao.annotation.Id;

import java.text.Normalizer;
import java.util.Objects;

@Entity
public class SmsMsg implements Parcelable {

    @Id(autoincrement = true)
    @SerializedName("id")
    private Long id;

    // Sender
    @Expose
    @SerializedName("sender")
    private String sender;

    // Message content
    @Expose
    @SerializedName("body")
    private String body;

    // Receive date
    @Expose
    @SerializedName("date")
    private long date;

    // Company
    @Expose
    @SerializedName("company")
    private String company;

    // SMS Code
    @Expose
    @SerializedName("code")
    private String smsCode;

    // Receiving SIM slot (0-based); null for records created before schema 10.
    @Expose
    @SerializedName("sim_slot")
    private Integer simSlot;

    // Subscription id of the receiving SIM; null when unavailable.
    @Expose
    @SerializedName("sub_id")
    private Integer subId;

    // Full phone number (prefix + number) of the receiving SIM; null when unknown.
    @Expose
    @SerializedName("sim_number")
    private String simNumber;

    // Important receipts are excluded from cleanup and bulk deletion.
    @Expose
    @SerializedName("favorite")
    private boolean favorite;

    // Optional package override for the displayed app icon.
    @Expose
    @SerializedName("icon_package")
    private String iconPackage;

    public static SmsMsg fromIntent(Intent intent) {
        return fromIntent(intent, null);
    }

    public static SmsMsg fromIntent(Intent intent, Context context) {
        SmsMessage[] smsMessageParts = SmsMessageUtils.fromIntent(intent);
        String sender = smsMessageParts[0].getDisplayOriginatingAddress();
        String body = SmsMessageUtils.getMessageBody(smsMessageParts);

        sender = Normalizer.normalize(sender, Normalizer.Form.NFC);
        body = Normalizer.normalize(body, Normalizer.Form.NFC);

        int subId = SmsRoutingUtils.readSubId(intent);
        int slot = SmsRoutingUtils.resolveSlot(context, subId, intent);

        SmsMsg message = new SmsMsg();
        message.setSender(sender).setBody(body);
        message.setSubId(subId >= 0 ? subId : null);
        message.setSimSlot(slot >= 0 ? slot : null);
        return message;
    }

    /**
     * 用短信字段直接构造。
     *
     * <p>有些投递通道没有 SMS_DELIVER Intent（例如部分厂商把副卡短信走云推送，
     * 由短信 App 直接写 TelephonyProvider），拿不到 PDU，只能用号码 + 正文构造。</p>
     */
    public static SmsMsg fromParts(String sender, String body, Integer subId, Integer simSlot) {
        String safeSender = sender == null ? "" : Normalizer.normalize(sender, Normalizer.Form.NFC);
        String safeBody = body == null ? "" : Normalizer.normalize(body, Normalizer.Form.NFC);

        SmsMsg message = new SmsMsg();
        message.setSender(safeSender).setBody(safeBody);
        message.setSubId(subId);
        message.setSimSlot(simSlot);
        return message;
    }

    public String getSender() {
        return sender;
    }

    public SmsMsg setSender(String sender) {
        this.sender = sender;
        return this;
    }

    public String getBody() {
        return body;
    }

    public SmsMsg setBody(String body) {
        this.body = body;
        return this;
    }

    public long getDate() {
        return date;
    }

    public void setDate(long date) {
        this.date = date;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getSmsCode() {
        return smsCode;
    }

    public void setSmsCode(String smsCode) {
        this.smsCode = smsCode;
    }

    public Integer getSimSlot() {
        return simSlot;
    }

    public void setSimSlot(Integer simSlot) {
        this.simSlot = simSlot;
    }

    public Integer getSubId() {
        return subId;
    }

    public void setSubId(Integer subId) {
        this.subId = subId;
    }

    public String getSimNumber() {
        return simNumber;
    }

    public void setSimNumber(String simNumber) {
        this.simNumber = simNumber;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public String getIconPackage() {
        return iconPackage;
    }

    public void setIconPackage(String iconPackage) {
        this.iconPackage = iconPackage;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    private SmsMsg(Parcel source) {
        if (source.readByte() == 0) {
            id = null;
        } else {
            id = source.readLong();
        }
        sender = source.readString();
        body = source.readString();
        date = source.readLong();
        company = source.readString();
        smsCode = source.readString();
        if (source.readByte() == 0) simSlot = null; else simSlot = source.readInt();
        if (source.readByte() == 0) subId = null; else subId = source.readInt();
        simNumber = source.readString();
        favorite = source.readByte() != 0;
        iconPackage = source.readString();
    }

    public SmsMsg() {
    }

    @Generated(hash = 1902664370)
    public SmsMsg(Long id, String sender, String body, long date, String company, String smsCode,
            Integer simSlot, Integer subId, String simNumber, boolean favorite,
            String iconPackage) {
        this.id = id;
        this.sender = sender;
        this.body = body;
        this.date = date;
        this.company = company;
        this.smsCode = smsCode;
        this.simSlot = simSlot;
        this.subId = subId;
        this.simNumber = simNumber;
        this.favorite = favorite;
        this.iconPackage = iconPackage;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        if (id == null) {
            dest.writeByte((byte) 0);
        } else {
            dest.writeByte((byte) 1);
            dest.writeLong(id);
        }
        dest.writeString(sender);
        dest.writeString(body);
        dest.writeLong(date);
        dest.writeString(company);
        dest.writeString(smsCode);
        if (simSlot == null) dest.writeByte((byte) 0); else { dest.writeByte((byte) 1); dest.writeInt(simSlot); }
        if (subId == null) dest.writeByte((byte) 0); else { dest.writeByte((byte) 1); dest.writeInt(subId); }
        dest.writeString(simNumber);
        dest.writeByte((byte) (favorite ? 1 : 0));
        dest.writeString(iconPackage);
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public static final Parcelable.Creator<SmsMsg> CREATOR = new Parcelable.Creator<SmsMsg>() {

        @Override
        public SmsMsg createFromParcel(Parcel source) {
            return new SmsMsg(source);
        }

        @Override
        public SmsMsg[] newArray(int size) {
            return new SmsMsg[size];
        }
    };

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (!(o instanceof SmsMsg))
            return false;
        SmsMsg smsMsg = (SmsMsg) o;
        return id.equals(smsMsg.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, sender, body, date, company, smsCode, simSlot, subId, simNumber, favorite, iconPackage);
    }

    @Override
    public String toString() {
        return "SmsMsg{" +
                "id=" + id +
                ", sender='" + sender + '\'' +
                ", body='" + body + '\'' +
                ", date=" + date +
                ", company='" + company + '\'' +
                ", smsCode='" + smsCode + '\'' +
                ", simSlot=" + simSlot +
                ", subId=" + subId +
                ", simNumber='" + simNumber + '\'' +
                ", favorite=" + favorite +
                ", iconPackage='" + iconPackage + '\'' +
                '}';
    }
}
