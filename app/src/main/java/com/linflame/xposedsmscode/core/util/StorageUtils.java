package com.linflame.xposedsmscode.core.util;

import android.os.Environment;

import java.io.File;

import com.linflame.xposedsmscode.BuildConfig;

/**
 * Utils for storage.
 */
public class StorageUtils {

    private StorageUtils() {

    }

    public static boolean isSDCardMounted() {
        String state = Environment.getExternalStorageState();
        return Environment.MEDIA_MOUNTED.equals(state);
    }

    /**
     * Get internal data dir. /data/data/<package_name>/
     */
    public static File getInternalDataDir() {
        return new File(Environment.getDataDirectory(),
                "data/" + BuildConfig.APPLICATION_ID);
    }

    /**
     * Get internal files dir. /data/data/<package_name>/files/
     */
    public static File getInternalFilesDir() {
        return new File(getInternalDataDir(), "files");
    }

    /**
     * Get external files dir. /sdcard/Android/data/<package_name>/files/
     */
    public static File getExternalFilesDir() {
        return new File(Environment.getExternalStorageDirectory(),
                "Android/data/" + BuildConfig.APPLICATION_ID + "/files/");
    }

    /**
     * Get files dir
     * @see StorageUtils#getExternalFilesDir()
     * @see StorageUtils#getInternalFilesDir()
     */
    public static File getFilesDir() {
        if (isSDCardMounted()) {
            File externalFilesDir = getExternalFilesDir();
            if (!externalFilesDir.exists()) {
                externalFilesDir.mkdirs();
            }
            return externalFilesDir;
        } else {
            return getInternalFilesDir();
        }
    }

}
