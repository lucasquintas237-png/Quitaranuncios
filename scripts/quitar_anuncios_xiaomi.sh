#!/usr/bin/env bash
# Elimina (para el usuario actual) las apps de anuncios y telemetría de Xiaomi.
# Requisitos: ADB instalado y "Depuración USB" activada en el teléfono.
# Es reversible: ejecuta restaurar_apps_xiaomi.sh para volver a instalarlas.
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
  echo "Quitando $app"
  adb shell pm uninstall -k --user 0 "$app"
done
echo "Listo. Reinicia el teléfono."
