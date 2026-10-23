package com.linflame.xposedsmscode.data.http.service;

import com.linflame.xposedsmscode.data.http.entity.GitlabRelease;

import io.reactivex.Observable;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * Retrofit service for GitLab releases.
 */
public interface GitlabService {

    @GET("api/v4/projects/{projectId}/releases/permalink/latest")
    Observable<GitlabRelease> getLatestRelease(@Path(value = "projectId", encoded = true) String projectId);

}
