#!/usr/bin/env bash
# Vuelve a instalar las apps quitadas por quitar_anuncios_xiaomi.sh
APPS=(
  com.miui.msa.global
  com.miui.systemAdSolution
  com.miui.analytics
  com.miui.daemon
  com.facebook.services
  com.facebook.system
  com.facebook.appmanager
  com.miui.android.fashiongallery
  com.miui.hybrid
  com.miui.hybrid.accessory
)
adb wait-for-device
for app in "${APPS[@]}"; do
  adb shell cmd package install-existing "$app"
done
