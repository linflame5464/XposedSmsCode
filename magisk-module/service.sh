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
