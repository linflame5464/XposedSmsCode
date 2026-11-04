SKIPMOUNT=false
PROPFILE=false
POSTFSDATA=false
LATESTARTSERVICE=true

print_modname() {
  ui_print "*******************************"
  ui_print " XposedSmsCode System"
  ui_print " by linflame"
  ui_print "*******************************"
}

REPLACE=""

on_install() {
  ui_print "- Installing XposedSmsCode system app baseline"
}

set_permissions() {
  set_perm_recursive "$MODPATH" 0 0 0755 0644
  set_perm "$MODPATH/service.sh" 0 0 0755
  set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
}

