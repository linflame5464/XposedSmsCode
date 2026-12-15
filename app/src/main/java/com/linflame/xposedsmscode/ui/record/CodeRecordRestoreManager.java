package com.linflame.xposedsmscode.ui.record;

import android.annotation.SuppressLint;
import android.content.Context;

import com.linflame.xposedsmscode.core.util.JsonUtils;
import com.linflame.xposedsmscode.core.util.StorageUtils;
import com.linflame.xposedsmscode.core.log.XLog;
import com.linflame.xposedsmscode.data.db.DBManager;
import com.linflame.xposedsmscode.data.db.entity.SmsMsg;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class CodeRecordRestoreManager {

    private static final String RECORD_FILE_PREFIX = "CodeRecord_";

    /**
     * Export code record to file
     */
    @SuppressLint({"SetWorldWritable", "SetWorldReadable"})
    public static boolean exportToFile(SmsMsg smsMsg) {
        OutputStreamWriter osw = null;
        try {
            String filename = RECORD_FILE_PREFIX + smsMsg.getDate();
            File recordFile = new File(StorageUtils.getFilesDir(), filename);
            osw = new OutputStreamWriter(
                    new FileOutputStream(recordFile), StandardCharsets.UTF_8);

            JsonUtils.toJson(smsMsg, osw, true);

            // set file world writable
            StorageUtils.setFileWorldWritable(recordFile, 0);
            return true;
        } catch (Exception e) {
            XLog.e("Export code record to file failed", e);
            return false;
        } finally {
            if (osw != null) {
                try {
                    osw.close();
                } catch (IOException ioException) {
                    // ignore
                }
            }
        }
    }

    /**
     * Import code records to database
     */
    public static synchronized boolean importToDatabase(Context context) {
        try {
            File[] recordFiles = getRecordFiles();

            List<SmsMsg> smsMsgList = new ArrayList<>();
            List<File> importedFiles = new ArrayList<>();
            for (File recordFile : recordFiles) {
                SmsMsg smsMsg = loadFromFile(recordFile);
                if (smsMsg != null) {
                    smsMsgList.add(smsMsg);
                    importedFiles.add(recordFile);
                }
            }

            if (!smsMsgList.isEmpty()) {
                DBManager dbManager = DBManager.get(context);
                dbManager.addSmsMsgList(smsMsgList);
                // The file is the only copy until the database transaction commits.
                for (File file : importedFiles) {
                    if (!file.delete()) XLog.w("Could not remove imported record file");
                }
                XLog.d("Import code records to database succeed");
            }
            return true;
        } catch (Throwable t) {
            XLog.e("Import code records to database failed.", t);
        }
        return false;
    }

    /**
     * Get code record files
     */
    public static File[] getRecordFiles() {
        File filesDir = StorageUtils.getFilesDir();
        if (filesDir == null) {
            return new File[0];
        }
        File[] files = filesDir.listFiles((dir, name) -> name.startsWith(RECORD_FILE_PREFIX));
        return files != null ? files : new File[0];
    }

    private static SmsMsg loadFromFile(File recordFile) {
        InputStreamReader isr = null;
        try {
            isr = new InputStreamReader(
                    new FileInputStream(recordFile), StandardCharsets.UTF_8);

            return JsonUtils.entityFromJson(isr, SmsMsg.class, true);
        } catch (FileNotFoundException e) {
            XLog.e("", e);
        } finally {
            if (isr != null) {
                try {
                    isr.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        return null;
    }

}
