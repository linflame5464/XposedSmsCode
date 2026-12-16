package com.linflame.xposedsmscode.data.http.service;

import io.reactivex.Observable;
import okhttp3.ResponseBody;
import retrofit2.http.GET;
import retrofit2.http.Url;

/**
 * 读取仓库根目录的更新说明文件（原始文本）。
 */
public interface NotesService {

    @GET
    Observable<ResponseBody> get(@Url String url);

}
