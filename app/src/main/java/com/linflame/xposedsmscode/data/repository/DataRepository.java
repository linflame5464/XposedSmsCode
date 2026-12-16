package com.linflame.xposedsmscode.data.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.linflame.xposedsmscode.core.constant.PrefConst;
import com.linflame.xposedsmscode.data.db.entity.ApkVersion;
import com.linflame.xposedsmscode.data.http.ApiConst;
import com.linflame.xposedsmscode.data.http.service.GithubService;
import com.linflame.xposedsmscode.data.http.service.GitlabService;
import com.linflame.xposedsmscode.data.http.service.NotesService;
import com.linflame.xposedsmscode.data.http.service.ServiceGenerator;

import io.reactivex.Observable;

/**
 * 检查更新：按用户选择的更新通道（默认 GitLab）读取对应仓库的 latest release 获取版本号，
 * 更新说明则从仓库根目录固定的 RELEASE_NOTES.md 读取；读取失败时回退到 Release 说明。
 */
public class DataRepository {

    private DataRepository() {
    }

    public static String getUpdateChannel(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE);
        String channel = prefs.getString(PrefConst.KEY_UPDATE_CHANNEL, PrefConst.UPDATE_CHANNEL_DEFAULT);
        if (channel == null || channel.trim().isEmpty()) {
            return PrefConst.UPDATE_CHANNEL_DEFAULT;
        }
        return channel.trim();
    }

    /** 当前通道对应的 Release 网页地址（用于「前往下载」/「浏览器打开」）。 */
    public static String getLatestReleasePageUrl(Context context) {
        return ApiConst.latestReleasePageUrl(getUpdateChannel(context));
    }

    public static Observable<ApkVersion> getLatestVersion(Context context) {
        String channel = getUpdateChannel(context);
        if (PrefConst.UPDATE_CHANNEL_GITHUB.equalsIgnoreCase(channel)) {
            GithubService githubService = ServiceGenerator.getInstance()
                    .createService(ApiConst.GITHUB_API_BASE_URL, GithubService.class);
            return githubService.getLatestRelease()
                    .map(release -> new ApkVersion(release.getVersionName(),
                            release.getDescription() == null ? "" : release.getDescription().trim(),
                            release.getApkDownloadUrl()))
                    .flatMap(version -> withNotes(version, ApiConst.latestReleaseNotesUrl(channel)));
        }
        GitlabService gitlabService = ServiceGenerator.getInstance()
                .createService(ApiConst.GITLAB_BASE_URL, GitlabService.class);
        return gitlabService.getLatestRelease(ApiConst.GITLAB_PROJECT_ID)
                .map(release -> new ApkVersion(release.getVersionName(),
                        release.getDescription() == null ? "" : release.getDescription().trim(),
                        release.getApkDownloadUrl()))
                .flatMap(version -> withNotes(version, ApiConst.latestReleaseNotesUrl(channel)));
    }

    private static Observable<ApkVersion> withNotes(ApkVersion base, String notesUrl) {
        NotesService notesService = ServiceGenerator.getInstance()
                .createService(ApiConst.GITLAB_BASE_URL, NotesService.class);
        return notesService.get(notesUrl)
                .map(body -> {
                    String text = body.string();
                    body.close();
                    return text == null ? "" : text.trim();
                })
                .map(text -> new ApkVersion(base.getVersionName(), text, base.getDownloadUrl()))
                .onErrorReturnItem(base);
    }

}
