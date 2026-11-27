@echo off
REM Restaura las apps quitadas por quitar_anuncios_xiaomi.bat
adb wait-for-device
adb shell cmd package install-existing com.miui.msa.global
adb shell cmd package install-existing com.miui.systemAdSolution
adb shell cmd package install-existing com.miui.analytics
adb shell cmd package install-existing com.miui.daemon
adb shell cmd package install-existing com.facebook.services
adb shell cmd package install-existing com.facebook.system
adb shell cmd package install-existing com.facebook.appmanager
adb shell cmd package install-existing com.miui.android.fashiongallery
adb shell cmd package install-existing com.miui.hybrid
adb shell cmd package install-existing com.miui.hybrid.accessory
pause
