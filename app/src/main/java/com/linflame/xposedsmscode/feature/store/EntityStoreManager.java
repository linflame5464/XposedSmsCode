package com.linflame.xposedsmscode.feature.store;

import com.linflame.xposedsmscode.core.util.JsonUtils;
import com.linflame.xposedsmscode.core.util.StorageUtils;
import com.linflame.xposedsmscode.core.log.XLog;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Local rule files and narrowly scoped legacy cache cleanup.
 */
public class EntityStoreManager {

    private static final String CODE_RULE_TEMPLATE_FILE_NAME = "code_rule_template";
    private static final String PREV_CODE_RECORD = "prev_code_record";

    private EntityStoreManager() {
    }

    private static String fileNameOf(EntityType entityType) {
        switch (entityType) {
            case CODE_RULE_TEMPLATE:
                return CODE_RULE_TEMPLATE_FILE_NAME;
            case PREV_SMS_MSG:
                return PREV_CODE_RECORD;
            default:
                throw new IllegalArgumentException("Unknown EntityType:" + entityType.toString());
        }
    }

    private static File getStoreFile(File dir, EntityType entityType) {
        return new File(dir, fileNameOf(entityType));
    }

    /** 只清理指定目录中的旧明文去重缓存，不遍历目录，也不跟随链接。 */
    public static void clearLegacyPreviousMessage(File dir) {
        if (dir == null) return;
        try {
            if (!Files.isDirectory(dir.toPath(), LinkOption.NOFOLLOW_LINKS)) return;
            Path previous = getStoreFile(dir, EntityType.PREV_SMS_MSG).toPath();
            if (Files.isRegularFile(previous, LinkOption.NOFOLLOW_LINKS)) {
                Files.deleteIfExists(previous);
            }
        } catch (IOException | RuntimeException ignored) {
            // 存储尚未就绪或不可访问：下次初始化时重试，不能影响宿主。
        }
    }

    public static <T> boolean storeEntitiesToFile(EntityType entityType, List<T> entities) {
        return storeEntitiesToFile(StorageUtils.getFilesDir(), entityType, entities);
    }

    /** PREV_SMS_MSG 只保留给旧版缓存清理；其他文件沿用目录的访问限制。 */
    public static <T> boolean storeEntitiesToFile(File dir, EntityType entityType, List<T> entities) {
        if (dir == null || entityType == EntityType.PREV_SMS_MSG) return false;
        try (Writer writer = Files.newBufferedWriter(getStoreFile(dir, entityType).toPath(),
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING, LinkOption.NOFOLLOW_LINKS)) {
            JsonUtils.toJson(entities, writer, true);
            return true;
        } catch (Exception e) {
            XLog.e("Could not save entity file");
            return false;
        }
    }

    public static <T> boolean storeEntityToFile(EntityType entityType, T entity) {
        List<T> entities = new ArrayList<>();
        entities.add(entity);
        return storeEntitiesToFile(entityType, entities);
    }

    public static <T> boolean storeEntityToFile(File dir, EntityType entityType, T entity) {
        List<T> entities = new ArrayList<>();
        entities.add(entity);
        return storeEntitiesToFile(dir, entityType, entities);
    }

    public static <T> List<T> loadEntitiesFromFile(EntityType entityType, Class<T> entityClass) {
        return loadEntitiesFromFile(StorageUtils.getFilesDir(), entityType, entityClass);
    }

    public static <T> List<T> loadEntitiesFromFile(File dir, EntityType entityType, Class<T> entityClass) {
        if (dir == null || entityType == EntityType.PREV_SMS_MSG) return new ArrayList<>();
        File storeFile = getStoreFile(dir, entityType);
        if (!Files.isRegularFile(storeFile.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            return new ArrayList<>();
        }
        try (Reader reader = Files.newBufferedReader(storeFile.toPath(), StandardCharsets.UTF_8)) {
            return JsonUtils.listFromJson(reader, entityClass, true);
        } catch (Exception e) {
            XLog.e("Could not load entity file");
        }
        return new ArrayList<>();
    }

    public static <T> T loadEntityFromFile(EntityType entityType, Class<T> entityClass) {
        return loadEntityFromFile(StorageUtils.getFilesDir(), entityType, entityClass);
    }

    public static <T> T loadEntityFromFile(File dir, EntityType entityType, Class<T> entityClass) {
        List<T> entities = loadEntitiesFromFile(dir, entityType, entityClass);
        if (entities != null && !entities.isEmpty()) {
            return entities.get(0);
        }
        return null;
    }

}
