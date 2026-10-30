package com.linflame.xposedsmscode.data.http.entity;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * GitLab release（/projects/:id/releases/permalink/latest）的简化模型。
 */
public class GitlabRelease {

    @SerializedName("tag_name")
    private String tagName;
    @SerializedName("name")
    private String name;
    @SerializedName("description")
    private String description;
    @SerializedName("assets")
    private Assets assets;

    public GitlabRelease() {
    }

    public String getTagName() {
        return tagName;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    /** 优先取 release assets 中第一个 APK 链接。 */
    public String getApkDownloadUrl() {
        if (assets == null || assets.links == null) return "";
        for (Link link : assets.links) {
            if (link == null || link.name == null) continue;
            if (!link.name.toLowerCase().endsWith(".apk")) continue;
            if (link.directAssetUrl != null && !link.directAssetUrl.trim().isEmpty()) {
                return link.directAssetUrl.trim();
            }
            if (link.url != null && !link.url.trim().isEmpty()) {
                return link.url.trim();
            }
        }
        return "";
    }

    private static class Assets {
        @SerializedName("links")
        private List<Link> links;
    }

    private static class Link {
        @SerializedName("name")
        private String name;
        @SerializedName("url")
        private String url;
        @SerializedName("direct_asset_url")
        private String directAssetUrl;
    }

    /**
     * 版本号优先取 tag（去掉可选的 v 前缀），取不到时回退到 release 名称。
     */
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

    @Override
    public String toString() {
        return "GitlabRelease{" +
                "tagName='" + tagName + '\'' +
                ", name='" + name + '\'' +
                ", description='" + description + '\'' +
                '}';
    }
}
