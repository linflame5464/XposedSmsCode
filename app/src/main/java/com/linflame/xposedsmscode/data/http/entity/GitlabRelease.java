package com.linflame.xposedsmscode.data.http.entity;

import com.google.gson.annotations.SerializedName;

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
