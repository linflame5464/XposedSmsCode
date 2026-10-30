package com.linflame.xposedsmscode.data.db.entity;

/**
 * Apk version info
 */
public class ApkVersion implements Comparable<ApkVersion> {

    private final String mVersionName;
    private final String mVersionInfo;
    private final String mDownloadUrl;

    public ApkVersion(String versionName, String versionInfo) {
        this(versionName, versionInfo, "");
    }

    public ApkVersion(String versionName, String versionInfo, String downloadUrl) {
        mVersionName = versionName;
        mVersionInfo = versionInfo;
        mDownloadUrl = downloadUrl == null ? "" : downloadUrl;
    }

    public String getVersionInfo() {
        return mVersionInfo;
    }

    public String getDownloadUrl() {
        return mDownloadUrl;
    }

    public String getVersionName() {
        return mVersionName;
    }

    @Override
    public String toString() {
        return "ApkVersion{" +
                "mVersionName='" + mVersionName + '\'' +
                ", mVersionInfo='" + mVersionInfo + '\'' +
                '}';
    }

    @Override
    public int compareTo(ApkVersion that) {
        if (that == null) {
            return 1;
        }

        String[] thisParts = this.getVersionName().split("\\.");
        String[] thatParts = that.getVersionName().split("\\.");

        int maxLength = Math.max(thisParts.length, thatParts.length);
        for (int i = 0; i < maxLength; i++) {
            int thisPart = numberAt(thisParts, i);
            int thatPart = numberAt(thatParts, i);
            if (thisPart < thatPart) {
                return -1;
            } else if (thisPart > thatPart) {
                return 1;
            }
        }
        return 0;
    }

    /** 取分段中的前导数字，兼容 1.0-beta 之类的后缀。 */
    private static int numberAt(String[] parts, int index) {
        if (index >= parts.length) {
            return 0;
        }
        String digits = parts[index].replaceAll("[^0-9].*$", "");
        if (digits.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
