package com.linflame.xposedsmscode.data.repository;

import com.linflame.xposedsmscode.data.db.entity.ApkVersion;
import com.linflame.xposedsmscode.data.http.ApiConst;
import com.linflame.xposedsmscode.data.http.service.GitlabService;
import com.linflame.xposedsmscode.data.http.service.ServiceGenerator;

import io.reactivex.Observable;

/**
 * 检查更新只读取本项目 GitLab 仓库的 latest release。
 */
public class DataRepository {

    private DataRepository() {
    }

    public static Observable<ApkVersion> getLatestVersion() {
        GitlabService gitlabService = ServiceGenerator.getInstance()
                .createService(ApiConst.GITLAB_BASE_URL, GitlabService.class);
        return gitlabService.getLatestRelease(ApiConst.GITLAB_PROJECT_ID)
                .map(release -> new ApkVersion(release.getVersionName(),
                        release.getDescription() == null ? "" : release.getDescription().trim(),
                        release.getApkDownloadUrl()));
    }

}
