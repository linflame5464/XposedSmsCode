#!/system/bin/sh
MODDIR=${0%/*}
PKG=com.linflame.xposedsmscode
APK="$MODDIR/system/app/XposedSmsCode/XposedSmsCode.apk"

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
