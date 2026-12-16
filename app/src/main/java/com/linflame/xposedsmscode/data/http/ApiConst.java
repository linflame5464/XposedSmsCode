package com.linflame.xposedsmscode.data.http;

import com.linflame.xposedsmscode.core.constant.PrefConst;

public class ApiConst {

    public static final String GITLAB_BASE_URL = "https://gitlab.com/";

    /** GitLab 项目路径（URL 路径为小写）。 */
    public static final String GITLAB_PROJECT_PATH = "linflame/xposedsmscode";

    /** 用于 GitLab REST API 的项目标识，斜杠需要 URL 编码。 */
    public static final String GITLAB_PROJECT_ID = "linflame%2Fxposedsmscode";

    /** 公开项目主页，也用于源码入口。 */
    public static final String GITLAB_PROJECT_URL = "https://gitlab.com/" + GITLAB_PROJECT_PATH;

    /** GitHub 镜像仓库主页，也用于源码入口。 */
    public static final String GITHUB_PROJECT_PATH = "linflame5464/XposedSmsCode";
    public static final String GITHUB_PROJECT_URL = "https://github.com/" + GITHUB_PROJECT_PATH;

    /** Release 列表页面。 */
    public static final String GITLAB_RELEASES_URL = GITLAB_PROJECT_URL + "/-/releases";

    /** 最新 Release 的网页永久链接，启动更新弹窗的“前往下载”直接打开它。 */
    public static final String GITLAB_LATEST_RELEASE_URL = GITLAB_RELEASES_URL + "/permalink/latest";

    /** GitHub 镜像仓库的 API 与 Release 页面。 */
    public static final String GITHUB_API_BASE_URL = "https://api.github.com/";
    public static final String GITHUB_RELEASES_URL = GITHUB_PROJECT_URL + "/releases";
    public static final String GITHUB_LATEST_RELEASE_URL = GITHUB_RELEASES_URL + "/latest";

    /** 最新版本的更新说明固定存放在仓库根目录的这个文件中（每次发布重写）。 */
    public static final String RELEASE_NOTES_FILE = "RELEASE_NOTES.md";
    public static final String GITLAB_RAW_RELEASE_NOTES_URL =
            GITLAB_PROJECT_URL + "/-/raw/main/" + RELEASE_NOTES_FILE;
    public static final String GITHUB_RAW_RELEASE_NOTES_URL =
            "https://raw.githubusercontent.com/" + GITHUB_PROJECT_PATH + "/main/" + RELEASE_NOTES_FILE;

    /** 按更新通道返回更新说明文件的原始地址。 */
    public static String latestReleaseNotesUrl(String channel) {
        return PrefConst.UPDATE_CHANNEL_GITHUB.equalsIgnoreCase(channel)
                ? GITHUB_RAW_RELEASE_NOTES_URL : GITLAB_RAW_RELEASE_NOTES_URL;
    }

    /** 按更新通道返回对应的 Release 页面地址。 */
    public static String latestReleasePageUrl(String channel) {
        return PrefConst.UPDATE_CHANNEL_GITHUB.equalsIgnoreCase(channel)
                ? GITHUB_LATEST_RELEASE_URL : GITLAB_LATEST_RELEASE_URL;
    }

}
