# Quitar Anuncios (Xiaomi / MIUI / HyperOS)

App Android que **bloquea los anuncios de todo el teléfono**, sobre todo los de las apps del sistema de Xiaomi (MSA, Analytics, Seguridad, Limpiador, Temas, GetApps, Mi Video, Mi Browser…). **No hace falta root.**

## Descargar el APK

1. Ve a la pestaña **Releases** del repositorio (o a **Actions → Compilar APK → artefacto**).
2. Descarga `QuitarAnuncios.apk` en el teléfono y ábrelo. Permite «Instalar apps desconocidas» cuando lo pida.

Cada `push` al repositorio compila el APK automáticamente con GitHub Actions.

## Cómo funciona

- **Bloqueador DNS con VPN local**: la app crea una VPN que solo pasa por el propio teléfono y atiende **únicamente las consultas DNS**. Si una app (del sistema o no) pide un dominio de anuncios o de rastreo, recibe `0.0.0.0` y no puede descargar el anuncio. El resto del tráfico no pasa por la VPN, así que la velocidad y la batería no se ven afectadas.
  - Incluye una lista con los servidores de anuncios de Xiaomi (`api.ad.xiaomi.com`, `globalapi.ad.xiaomi.com`, `tracking.intl.miui.com`, `data.mistat.*`, …) y de las redes de anuncios más usadas (AdMob, Facebook Audience Network, AppLovin, Unity Ads, IronSource, Mintegral, Pangle…).
  - El botón **«Descargar lista ampliada»** añade más de 100.000 dominios (StevenBlack hosts + Peter Lowe).
  - Se vuelve a activar solo al reiniciar el teléfono.
- **Apps de anuncios de Xiaomi**: muestra cuáles de estas apps tienes instaladas, abre su ficha para desactivarlas / quitarles permisos y copia los comandos ADB para eliminarlas.
- **Guía de ajustes**: los interruptores de MIUI/HyperOS que hay que apagar (msa, recomendaciones personalizadas, carpetas con apps promocionadas, etc.).

## Ajustes importantes en el teléfono

- **Ajustes → Conexión y compartir → DNS privado → Desactivado.** Si no, Android puede saltarse el bloqueo.
- **Ajustes → Apps → Quitar Anuncios → Ahorro de batería → Sin restricciones** y activa **Inicio automático**, para que MIUI no cierre el bloqueador.
- Opcional: **Ajustes → Conexión y compartir → VPN → Quitar Anuncios → VPN siempre activa.**

## Eliminar las apps de anuncios con ADB (opcional)

Android no deja que una app normal desinstale o desactive las apps del sistema. Si quieres eliminarlas del todo:

1. Activa **Opciones de desarrollador** (toca 7 veces «Versión de MIUI») y luego **Depuración USB**.
2. Instala las [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) en tu PC y conecta el teléfono.
3. Ejecuta `scripts/quitar_anuncios_xiaomi.bat` (Windows) o `scripts/quitar_anuncios_xiaomi.sh` (Linux/Mac).

Es reversible: `scripts/restaurar_apps_xiaomi.*` las vuelve a instalar. Solo se quitan las apps de anuncios y telemetría, no las necesarias para el sistema.

## Limitaciones

- Los anuncios que vienen del mismo servidor que el contenido (p. ej. YouTube) no se pueden bloquear por DNS.
- Solo puede haber una VPN activa a la vez: si usas otra VPN, el bloqueador se desactiva.

## Compilar en local

Necesitas JDK 17 y el Android SDK:

```bash
./gradlew assembleRelease
# APK en app/build/outputs/apk/release/app-release.apk
```

El APK se firma con `app/quitaranuncios.keystore` (clave de uso personal incluida en el repo para que cada versión se pueda instalar encima de la anterior).
