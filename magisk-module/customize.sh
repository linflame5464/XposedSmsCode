SKIPMOUNT=false
PROPFILE=false
POSTFSDATA=false
LATESTARTSERVICE=true

# 安装完成后请求元模块（NoMount）热安装：模块目录直接生效，不用等重启。
# 没有元模块时这两个变量被忽略，模块照常在下一次开机生效。
MODULE_HOT_INSTALL_REQUEST=true
MODULE_HOT_RUN_SCRIPT=service.sh

MOD_ID=xposedsmscode_system
APP_PKG=com.linflame.xposedsmscode
APK_REL=system/app/XposedSmsCode/XposedSmsCode.apk
MODULE_ROOT=/data/adb/modules

# 安装脚本的 PATH 由管理器决定，这里给出绝对路径兜底
PM_BIN=$(command -v pm 2>/dev/null)
[ -n "$PM_BIN" ] || PM_BIN=/system/bin/pm
DUMP_BIN=$(command -v dumpsys 2>/dev/null)
[ -n "$DUMP_BIN" ] || DUMP_BIN=/system/bin/dumpsys

prop_get() {
  # prop_get <file> <key>
  [ -f "$1" ] || return 1
  sed -n "s/^$2=//p" "$1" | head -n 1
}

app_field() {
  # app_field <field>：从 dumpsys 取已安装应用的字段（versionCode / versionName）
  "$DUMP_BIN" package "$APP_PKG" 2>/dev/null \
    | sed -n "s/.*$1=\([^ ]*\).*/\1/p" | head -n 1
}

app_apk_path() {
  "$PM_BIN" path "$APP_PKG" 2>/dev/null | sed -n 's/^package://p' | head -n 1
}

print_modname() {
  ui_print "*******************************"
  ui_print " XposedSmsCode System"
  ui_print " by linflame"
  VER=$(prop_get "$MODPATH/module.prop" version)
  CODE=$(prop_get "$MODPATH/module.prop" versionCode)
  [ -n "$VER" ] && ui_print " version ${VER} (${CODE})"
  ui_print "*******************************"
}

REPLACE=""

on_install() {
  ui_print "- XposedSmsCode system app"
}

set_permissions() {
  set_perm_recursive "$MODPATH" 0 0 0755 0644
  set_perm "$MODPATH/service.sh" 0 0 0755
}

# 刷入即完成版本判定：不降级、缺什么补什么，并把应用立即装好。
# 判定顺序：zip 版本 < 已装模块版本 < 已装应用版本，取最高者作为目标版本。
install_or_update() {
  [ -n "$MODPATH" ] || return 0
  [ -f "$MODPATH/module.prop" ] || return 0

  ZIP_CODE=$(prop_get "$MODPATH/module.prop" versionCode)
  ZIP_VER=$(prop_get "$MODPATH/module.prop" version)
  [ -n "$ZIP_CODE" ] || ZIP_CODE=0

  INSTALLED_PROP="$MODULE_ROOT/$MOD_ID/module.prop"
  INSTALLED_APK="$MODULE_ROOT/$MOD_ID/$APK_REL"

  MOD_CODE=$(prop_get "$INSTALLED_PROP" versionCode)
  MOD_VER=$(prop_get "$INSTALLED_PROP" version)
  [ -n "$MOD_CODE" ] || MOD_CODE=0

  APP_CODE=$(app_field versionCode)
  APP_VER=$(app_field versionName)
  APP_APK=$(app_apk_path)
  [ -n "$APP_CODE" ] || APP_CODE=0

  TARGET_CODE=$ZIP_CODE
  TARGET_VER=$ZIP_VER
  TARGET_SRC="$MODPATH/$APK_REL"
  TARGET_FROM="zip"

  # 已装模块版本更高（刷的是旧包）：不降级，取出模块里已有的 APK 继续用
  if [ "$MOD_CODE" -gt "$TARGET_CODE" ] && [ -f "$INSTALLED_APK" ]; then
    TARGET_CODE=$MOD_CODE
    TARGET_VER=$MOD_VER
    TARGET_SRC=$INSTALLED_APK
    TARGET_FROM="module"
  fi

  # 已装应用版本更高：直接提取应用 APK 刷新模块资源
  if [ -n "$APP_APK" ] && [ -f "$APP_APK" ] && [ "$APP_CODE" -ge "$TARGET_CODE" ]; then
    TARGET_CODE=$APP_CODE
    TARGET_VER=$APP_VER
    TARGET_SRC=$APP_APK
    TARGET_FROM="app"
  fi

  ui_print "- zip:    ${ZIP_VER:-?} (${ZIP_CODE})"
  ui_print "- module: ${MOD_VER:-none} (${MOD_CODE})"
  ui_print "- app:    ${APP_VER:-none} (${APP_CODE})"
  ui_print "- target: ${TARGET_VER:-?} (${TARGET_CODE}) from ${TARGET_FROM}"

  if [ "$TARGET_SRC" != "$MODPATH/$APK_REL" ]; then
    mkdir -p "$MODPATH/system/app/XposedSmsCode" 2>/dev/null
    cp -f "$TARGET_SRC" "$MODPATH/$APK_REL" 2>/dev/null || ui_print "! failed to copy APK"
  fi
  chmod 0644 "$MODPATH/$APK_REL" 2>/dev/null
  chown 0:0 "$MODPATH/$APK_REL" 2>/dev/null
  [ -n "$TARGET_VER" ] && sed -i "s/^version=.*/version=$TARGET_VER/" "$MODPATH/module.prop" 2>/dev/null
  sed -i "s/^versionCode=.*/versionCode=$TARGET_CODE/" "$MODPATH/module.prop" 2>/dev/null

  # 应用没装或版本更低：立刻安装/更新（pm 装完即可用，不需要重启）
  if [ "$APP_CODE" -lt "$TARGET_CODE" ] && [ -x "$PM_BIN" ]; then
    TMP_APK=/data/local/tmp/xposedsmscode-module.apk
    if cp -f "$MODPATH/$APK_REL" "$TMP_APK" 2>/dev/null; then
      chmod 0644 "$TMP_APK" 2>/dev/null
      if "$PM_BIN" install -r "$TMP_APK" >/dev/null 2>&1; then
        ui_print "- app installed/updated to ${TARGET_CODE}"
      else
        ui_print "! pm install failed, app keeps its current version"
      fi
      rm -f "$TMP_APK"
    fi
  fi

  if [ -e /data/adb/metamodule ]; then
    ui_print "- metamodule found: requesting hot install (no reboot)"
  else
    ui_print "- no metamodule: module takes effect after reboot"
  fi
}

install_or_update
