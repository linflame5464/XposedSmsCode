package com.linflame.xposedsmscode.feature.backup

/**
 * 备份/恢复范围。本地备份和 WebDAV 云端备份共用。
 *
 * 云端始终只保留一个 JSON 文件，里面同时包含设置、记录、规则；
 * 按范围操作时只替换（上传）或读取（恢复）对应的部分，其余保持云端原样。
 */
enum class BackupScope(val value: String) {
    SETTINGS("settings"),
    RECORDS("records"),
    ALL("all");

    /** 是否包含应用设置（规则随设置一起走）。 */
    val includesSettings: Boolean
        get() = this != RECORDS

    /** 是否包含验证码记录。 */
    val includesRecords: Boolean
        get() = this != SETTINGS

    companion object {
        val DEFAULT_VALUE = ALL.value

        fun fromValue(value: String?): BackupScope =
            entries.firstOrNull { it.value == value } ?: ALL
    }
}
