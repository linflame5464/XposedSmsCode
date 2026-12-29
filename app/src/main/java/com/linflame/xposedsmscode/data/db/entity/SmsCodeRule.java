package com.linflame.xposedsmscode.data.db.entity;

import android.os.Parcel;
import android.os.Parcelable;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;
import com.linflame.xposedsmscode.core.sms.RuleDefaults;
import com.linflame.xposedsmscode.feature.backup.BackupConst;

import org.greenrobot.greendao.annotation.Entity;
import org.greenrobot.greendao.annotation.Generated;
import org.greenrobot.greendao.annotation.Id;
import org.greenrobot.greendao.annotation.Index;
import org.greenrobot.greendao.annotation.NotNull;

import java.util.Objects;

@Entity(
        indexes = {
            @Index(value = "kind, company, codeKeyword, codeRegex", unique = true)
        }
)
public class SmsCodeRule implements Parcelable {

    /**
     * id
     */
    @Id(autoincrement = true)
    private Long id;

    /**
     * company or company or organization name
     */
    @SerializedName(BackupConst.KEY_COMPANY)
    @Expose
    private String company;

    /**
     * verification code keyword
     */
    @SerializedName(BackupConst.KEY_CODE_KEYWORD)
    @Expose
    @NotNull
    private String codeKeyword;

    /**
     * verification code regex
     */
    @SerializedName(BackupConst.KEY_CODE_REGEX)
    @Expose
    @NotNull
    private String codeRegex;

    @SerializedName("name")
    @Expose
    @NotNull
    private String name = "";

    @SerializedName("description")
    @Expose
    @NotNull
    private String description = "";

    @SerializedName("kind")
    @Expose
    @NotNull
    private String kind = RuleDefaults.CUSTOM;

    @SerializedName("enabled")
    @Expose
    private boolean enabled = true;

    @SerializedName(BackupConst.KEY_PRIORITY)
    @Expose
    private int priority = RuleDefaults.CUSTOM_PRIORITY;

    // The backup reader calls setters only for fields present in the JSON. An explicit
    // empty string or true is different from an absent field in a legacy backup.
    private transient boolean hasName, hasDescription, hasEnabled, hasPriority;

    public SmsCodeRule(String company, @NotNull String codeKeyword,
                       @NotNull String codeRegex) {
        this.company = company;
        this.codeKeyword = codeKeyword;
        this.codeRegex = codeRegex;
    }

    private SmsCodeRule(Parcel in) {
        if (in.readByte() == 0) {
            id = null;
        } else {
            id = in.readLong();
        }
        company = in.readString();
        codeKeyword = in.readString();
        codeRegex = in.readString();
        setName(in.readString());
        setDescription(in.readString());
        setKind(in.readString());
        setEnabled(in.readByte() != 0);
        setPriority(in.readInt());
    }

    @Generated(hash = 1853112924)
    public SmsCodeRule(Long id, String company, @NotNull String codeKeyword,
            @NotNull String codeRegex) {
        this.id = id;
        this.company = company;
        this.codeKeyword = codeKeyword;
        this.codeRegex = codeRegex;
    }

    @Generated(hash = 1135501737)
    public SmsCodeRule() {
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getCodeKeyword() {
        return codeKeyword;
    }

    public void setCodeKeyword(String codeKeyword) {
        this.codeKeyword = codeKeyword;
    }

    public String getCodeRegex() {
        return codeRegex;
    }

    public void setCodeRegex(String codeRegex) {
        this.codeRegex = codeRegex;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        hasName = true;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        hasDescription = true;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
        if (!hasPriority) priority = RuleDefaults.defaultPriority(kind);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        hasEnabled = true;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
        hasPriority = true;
    }

    public void fillMissingMetadataFrom(SmsCodeRule existing) {
        if (!hasName) setName(existing.name);
        if (!hasDescription) setDescription(existing.description);
        if (!hasEnabled) setEnabled(existing.enabled);
        if (!hasPriority) setPriority(existing.priority);
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SmsCodeRule)) return false;
        SmsCodeRule that = (SmsCodeRule) o;
        return Objects.equals(kind, that.kind) &&
                Objects.equals(company, that.company) &&
                Objects.equals(codeKeyword, that.codeKeyword) &&
                Objects.equals(codeRegex, that.codeRegex);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, company, codeKeyword, codeRegex);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        if (id == null) {
            dest.writeByte((byte) 0);
        } else {
            dest.writeByte((byte) 1);
            dest.writeLong(id);
        }
        dest.writeString(company);
        dest.writeString(codeKeyword);
        dest.writeString(codeRegex);
        dest.writeString(name);
        dest.writeString(description);
        dest.writeString(kind);
        dest.writeByte((byte) (enabled ? 1 : 0));
        dest.writeInt(priority);
    }

    public static final Creator<SmsCodeRule> CREATOR = new Creator<SmsCodeRule>() {
        @Override
        public SmsCodeRule createFromParcel(Parcel in) {
            return new SmsCodeRule(in);
        }

        @Override
        public SmsCodeRule[] newArray(int size) {
            return new SmsCodeRule[size];
        }
    };

    public void copyFrom(SmsCodeRule newRule) {
        this.id = newRule.id;
        this.company = newRule.company;
        this.codeKeyword = newRule.codeKeyword;
        this.codeRegex = newRule.codeRegex;
        this.name = newRule.name;
        this.description = newRule.description;
        this.kind = newRule.kind;
        this.enabled = newRule.enabled;
        this.priority = newRule.priority;
        this.hasName = newRule.hasName;
        this.hasDescription = newRule.hasDescription;
        this.hasEnabled = newRule.hasEnabled;
        this.hasPriority = newRule.hasPriority;
    }

    @Override
    public String toString() {
        return "SmsCodeRule{" +
                "company='" + company + '\'' +
                ", codeKeyword='" + codeKeyword + '\'' +
                ", codeRegex='" + codeRegex + '\'' +
                '}';
    }
}
