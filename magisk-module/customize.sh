SKIPMOUNT=false
PROPFILE=false
POSTFSDATA=false
LATESTARTSERVICE=true

print_modname() {
  ui_print "*******************************"
  ui_print " XposedSmsCode System"
  ui_print " by linflame"
  MOD_VER=$(grep -m1 '^version=' "$MODPATH/module.prop" 2>/dev/null | cut -d= -f2)
  MOD_CODE=$(grep -m1 '^versionCode=' "$MODPATH/module.prop" 2>/dev/null | cut -d= -f2)
  [ -n "$MOD_VER" ] && ui_print " version ${MOD_VER} (${MOD_CODE})"
  ui_print "*******************************"
}

REPLACE=""

on_install() {
  ui_print "- Installing XposedSmsCode system app baseline"
}

set_permissions() {
  set_perm_recursive "$MODPATH" 0 0 0755 0644
  set_perm "$MODPATH/service.sh" 0 0 0755
}

