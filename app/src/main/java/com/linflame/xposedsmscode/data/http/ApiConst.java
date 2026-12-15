package com.linflame.xposedsmscode.data.http;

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

}
