#!/system/bin/sh
MODDIR=${0%/*}
PKG=com.linflame.xposedsmscode
APK="$MODDIR/system/app/XposedSmsCode/XposedSmsCode.apk"

# 模块日志写在 /data/misc/radio/xsmscode/（电话进程自己的数据目录，
# SELinux 与权限都合适），由电话进程在首次写日志时自行创建，这里不用管。
# 早期版本试过 /data/local，但 radio 域写不了 system_data_file，已弃用。
rm -rf /data/local/xsmscode 2>/dev/null

SRC=$(pm path "$PKG" 2>/dev/null | sed -n 's/^package://p' | grep '^/data/app/' | head -n 1)
[ -n "$SRC" ] || SRC=$(pm path "$PKG" 2>/dev/null | sed -n 's/^package://p' | head -n 1)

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
