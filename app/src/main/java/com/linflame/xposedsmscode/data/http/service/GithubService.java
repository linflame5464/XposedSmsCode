package com.linflame.xposedsmscode.data.http.service;

import com.linflame.xposedsmscode.data.http.entity.GithubRelease;

import io.reactivex.Observable;
import retrofit2.http.GET;

/**
 * Retrofit service for GitHub releases.
 */
public interface GithubService {

    @GET("repos/linflame5464/XposedSmsCode/releases/latest")
    Observable<GithubRelease> getLatestRelease();

}
