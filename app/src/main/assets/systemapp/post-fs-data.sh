#!/system/bin/sh
# 优先交给 KernelSU 元模块 / Magisk 挂载；两者都不存在时才尝试自带 bind mount。
MODDIR=${0%/*}
APK="$MODDIR/system/app/XposedSmsCode/XposedSmsCode.apk"
TARGET="/system/app/XposedSmsCode"
LOG="$MODDIR/self_mount.log"

log() { echo "$(date '+%F %T') $*" >>"$LOG" 2>/dev/null; }

if [ -e /data/adb/metamodule ] && [ ! -e /data/adb/metamodule/disable ]; then
  log "metamodule present, skip self mount"
  exit 0
fi

for prop in /data/adb/modules/*/module.prop; do
  [ -f "$prop" ] || continue
  dir=${prop%/module.prop}
  [ -e "$dir/disable" ] && continue
  if grep -qE '^metamodule=(1|true)$' "$prop"; then
    log "metamodule found: $dir, skip self mount"
    exit 0
  fi
done

if [ -d /data/adb/magisk ]; then
  log "magisk mount present, skip self mount"
  exit 0
fi

[ -f "$APK" ] || { log "apk missing: $APK"; exit 0; }

if ! mount -o rw,remount /system 2>/dev/null && ! mount -o rw,remount / 2>/dev/null; then
  log "remount failed, cannot self mount"
  exit 0
fi

if ! mkdir -p "$TARGET"; then
  log "mkdir failed: $TARGET"
  mount -o ro,remount /system 2>/dev/null || mount -o ro,remount / 2>/dev/null
  exit 0
fi

if mount --bind "$MODDIR/system/app/XposedSmsCode" "$TARGET"; then
  chmod 0755 "$TARGET" 2>/dev/null
  chmod 0644 "$APK" 2>/dev/null
  chcon -R u:object_r:system_file:s0 "$TARGET" 2>/dev/null
  log "self mounted via bind mount"
else
  log "bind mount failed"
  rmdir "$TARGET" 2>/dev/null
fi

mount -o ro,remount /system 2>/dev/null || mount -o ro,remount / 2>/dev/null
exit 0

