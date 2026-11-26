#!/system/bin/sh
MODDIR=${0%/*}
PKG=com.linflame.xposedsmscode
APK="$MODDIR/system/app/XposedSmsCode/XposedSmsCode.apk"

# 模块日志写在电话进程自己的数据目录
# /data/user_de/0/com.android.phone/files/xsmscode/（radio 可写、SELinux 合适），
# 由电话进程首次写日志时自行创建，这里不用管。
# 早期试过 /data/local（radio 域写不了 system_data_file）与 /data/misc/radio
# （/data/misc 对 radio 不可穿透），均已弃用，这里顺手清掉遗留目录。
rm -rf /data/local/xsmscode 2>/dev/null

SRC=$(pm path "$PKG" 2>/dev/null | sed -n 's/^package://p' | grep '^/data/app/' | head -n 1)
[ -n "$SRC" ] || SRC=$(pm path "$PKG" 2>/dev/null | sed -n 's/^package://p' | head -n 1)

# 应用版本低于模块时不覆盖模块资源：刚刷入更高版本、应用还没更新时，
# 用旧 APK 覆盖会把模块降级，等应用更新后再同步。
MOD_CODE=$(sed -n 's/^versionCode=//p' "$MODDIR/module.prop" 2>/dev/null | head -n 1)
APP_CODE=$(dumpsys package "$PKG" 2>/dev/null | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p' | head -n 1)
if [ -n "$MOD_CODE" ] && [ -n "$APP_CODE" ] && [ "$APP_CODE" -lt "$MOD_CODE" ]; then
  SRC=""
fi

if [ -n "$SRC" ] && [ -f "$SRC" ] && [ "$SRC" != "$APK" ]; then
  if [ ! -f "$APK" ] || ! cmp -s "$SRC" "$APK"; then
    TMP="$APK.new"
    if cp -f "$SRC" "$TMP"; then
      chmod 0644 "$TMP"
      chcon u:object_r:system_file:s0 "$TMP" 2>/dev/null
      mv -f "$TMP" "$APK"
    fi
  fi
fi
# 尽力解除部分后台限制；失败不影响开机与模块挂载。
cmd deviceidle whitelist +"$PKG" >/dev/null 2>&1
cmd appops set "$PKG" RUN_IN_BACKGROUND allow >/dev/null 2>&1
cmd appops set "$PKG" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
cmd appops set "$PKG" AUTO_START allow >/dev/null 2>&1
am set-standby-bucket "$PKG" active >/dev/null 2>&1
