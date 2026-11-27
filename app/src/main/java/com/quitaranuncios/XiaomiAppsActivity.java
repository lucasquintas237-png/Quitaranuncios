package com.quitaranuncios;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Lista las apps de Xiaomi que muestran anuncios o envían datos publicitarios.
 * Android no deja que una app normal desactive otras apps: aquí se puede abrir la
 * ficha de cada una (para «Desactivar», «Forzar detención», quitar permisos…) y copiar
 * los comandos ADB que las eliminan por completo.
 */
public class XiaomiAppsActivity extends Activity {

    /** {paquete, nombre, descripción, "1" si se recomienda quitar} */
    static final String[][] APPS = {
            {"com.miui.msa.global", "MSA (MIUI System Ads)", "Servicio principal de anuncios de MIUI/HyperOS global. Es el que inyecta anuncios en las apps del sistema.", "1"},
            {"com.miui.systemAdSolution", "MSA (versión China)", "Servicio de anuncios de las ROM chinas.", "1"},
            {"com.miui.analytics", "Xiaomi Analytics", "Telemetría y estadísticas usadas para segmentar anuncios.", "1"},
            {"com.miui.daemon", "MIUI Daemon", "Recoge datos de uso del teléfono y los envía a Xiaomi.", "1"},
            {"com.facebook.services", "Facebook Services", "Servicio preinstalado de Facebook (rastreo).", "1"},
            {"com.facebook.system", "Facebook App Installer", "Instalador preinstalado de Facebook.", "1"},
            {"com.facebook.appmanager", "Facebook App Manager", "Gestor preinstalado de Facebook.", "1"},
            {"com.miui.android.fashiongallery", "Carrusel de fondos", "Fondos de pantalla de bloqueo con contenido promocionado.", "1"},
            {"com.miui.hybrid", "Servicios rápidos (Quick Apps)", "Muestra mini-apps y promociones.", "1"},
            {"com.miui.hybrid.accessory", "Quick Apps accesorio", "Complemento de Servicios rápidos.", "1"},
            {"com.xiaomi.mipicks", "GetApps", "Tienda de Xiaomi: notificaciones promocionales y apps sugeridas.", "0"},
            {"com.mi.android.globalminusscreen", "App Vault", "Pantalla a la izquierda del escritorio con noticias y anuncios.", "0"},
            {"com.mi.globalbrowser", "Mi Browser", "Navegador con noticias y anuncios.", "0"},
            {"com.miui.videoplayer", "Mi Video", "Reproductor con contenido promocionado.", "0"},
            {"com.miui.player", "Mi Music", "Reproductor de música con anuncios.", "0"},
            {"com.xiaomi.glgm", "Juegos", "Centro de juegos con apps promocionadas.", "0"},
            {"com.miui.yellowpage", "Páginas amarillas", "Identificador de llamadas/empresas de Xiaomi.", "0"},
            {"com.miui.miservice", "Servicios y comentarios", "Soporte de Xiaomi.", "0"},
            {"com.miui.bugreport", "Informe de errores", "Envío de informes a Xiaomi.", "0"},
            {"com.miui.cleaner", "Limpiador", "Limpiador con anuncios. Quitarlo puede afectar a «Almacenamiento» en Ajustes.", "0"},
    };

    @Override
    protected void onResume() {
        super.onResume();
        construir();
    }

    private void construir() {
        PackageManager pm = getPackageManager();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        TextView intro = new TextView(this);
        intro.setText("Android no permite que una app desactive a otra sin root. Tienes dos opciones:\n\n"
                + "• Toca «Abrir» en cada app → pulsa «Desactivar» (si está disponible), «Forzar detención» y quita sus permisos y notificaciones.\n\n"
                + "• Eliminarlas del todo con ADB desde un PC (es reversible): copia los comandos o usa los scripts de la carpeta «scripts» del repositorio.\n\n"
                + "El bloqueador de la pantalla principal ya impide que estas apps descarguen anuncios aunque sigan instaladas.");
        intro.setTextSize(14);
        root.addView(intro);

        Button copiar = new Button(this);
        copiar.setText("Copiar comandos ADB (recomendadas)");
        copiar.setOnClickListener(v -> copiarComandos(pm, true));
        root.addView(copiar);

        Button copiarTodo = new Button(this);
        copiarTodo.setText("Copiar comandos ADB (todas)");
        copiarTodo.setOnClickListener(v -> copiarComandos(pm, false));
        root.addView(copiarTodo);

        for (String[] app : APPS) {
            String estado = estado(pm, app[0]);
            if (estado == null) continue; // no instalada en este teléfono
            root.addView(fila(app, estado));
        }

        TextView pie = new TextView(this);
        pie.setPadding(0, dp(16), 0, 0);
        pie.setTextSize(12);
        pie.setText("Solo se muestran las apps instaladas en tu teléfono. Para restaurar una app eliminada con ADB:\n"
                + "adb shell cmd package install-existing NOMBRE.DEL.PAQUETE");
        root.addView(pie);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private View fila(String[] app, String estado) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(14), 0, dp(6));

        TextView t = new TextView(this);
        t.setText(app[1] + ("1".equals(app[3]) ? "  ·  recomendada" : "  ·  opcional"));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(16);
        row.addView(t);

        TextView d = new TextView(this);
        d.setText(app[2] + "\n" + app[0] + " — " + estado);
        d.setTextSize(13);
        d.setTextColor("Desactivada".equals(estado) ? Color.rgb(46, 125, 50) : Color.DKGRAY);
        row.addView(d);

        Button abrir = new Button(this);
        abrir.setText("Abrir");
        abrir.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + app[0])));
            } catch (Exception e) {
                Toast.makeText(this, "No se pudo abrir", Toast.LENGTH_SHORT).show();
            }
        });
        row.addView(abrir);
        return row;
    }

    /** "Activa", "Desactivada" o null si no está instalada. */
    private static String estado(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            return ai.enabled ? "Activa" : "Desactivada";
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private void copiarComandos(PackageManager pm, boolean soloRecomendadas) {
        StringBuilder sb = new StringBuilder();
        for (String[] app : APPS) {
            if (soloRecomendadas && !"1".equals(app[3])) continue;
            if (estado(pm, app[0]) == null) continue;
            sb.append("adb shell pm uninstall -k --user 0 ").append(app[0]).append('\n');
        }
        if (sb.length() == 0) {
            Toast.makeText(this, "No hay apps que quitar", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("comandos", sb.toString()));
        Toast.makeText(this, "Comandos copiados", Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
