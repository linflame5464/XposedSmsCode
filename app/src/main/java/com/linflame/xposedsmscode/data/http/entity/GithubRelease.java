package com.linflame.xposedsmscode.data.http.entity;

import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Locale;

/**
 * GitHub release（/repos/:owner/:repo/releases/latest）的简化模型。
 */
public class GithubRelease {

    @SerializedName("tag_name")
    private String tagName;
    @SerializedName("name")
    private String name;
    @SerializedName("body")
    private String body;
    @SerializedName("assets")
    private List<Asset> assets;

    public String getDescription() {
        return body;
    }

    /** 取 release assets 中第一个 APK 的下载地址。 */
    public String getApkDownloadUrl() {
        if (assets == null) return "";
        for (Asset asset : assets) {
            if (asset == null || asset.name == null) continue;
            if (!asset.name.toLowerCase(Locale.ROOT).endsWith(".apk")) continue;
            if (asset.browserDownloadUrl != null && !asset.browserDownloadUrl.trim().isEmpty()) {
                return asset.browserDownloadUrl.trim();
            }
        }
        return "";
    }

    /** 版本号优先取 tag（去掉可选的 v 前缀），取不到时回退到 release 名称。 */
    public String getVersionName() {
        String version = tagName == null ? "" : tagName.trim();
        if (version.startsWith("v") || version.startsWith("V")) {
            version = version.substring(1).trim();
        }
        if (version.isEmpty() && name != null) {
            version = name.trim();
        }
        return version;
    }

    private static class Asset {
        @SerializedName("name")
        private String name;
        @SerializedName("browser_download_url")
        private String browserDownloadUrl;
    }
}
