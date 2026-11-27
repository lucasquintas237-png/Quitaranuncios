package com.quitaranuncios;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_VPN = 1;
    /** Listas públicas de dominios de anuncios y rastreo (formato hosts). */
    private static final String[] LISTAS = {
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
    };

    private TextView estado, estadisticas;
    private Button botonActivar;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresco = new Runnable() {
        @Override
        public void run() {
            actualizarUi();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        estado = findViewById(R.id.estado);
        estadisticas = findViewById(R.id.estadisticas);
        botonActivar = findViewById(R.id.boton_activar);

        if (Blocklist.size() == 0) Blocklist.load(this);

        botonActivar.setOnClickListener(v -> {
            if (AdBlockVpnService.running) {
                AdBlockVpnService.stop(this);
            } else {
                pedirPermisoYActivar();
            }
            handler.postDelayed(this::actualizarUi, 400);
        });
        findViewById(R.id.boton_actualizar).setOnClickListener(v -> descargarListas());
        findViewById(R.id.boton_apps).setOnClickListener(v ->
                startActivity(new Intent(this, XiaomiAppsActivity.class)));
        findViewById(R.id.boton_consejos).setOnClickListener(v -> mostrarConsejos());

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refresco);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresco);
    }

    private void pedirPermisoYActivar() {
        Intent i = VpnService.prepare(this);
        if (i != null) {
            try {
                startActivityForResult(i, REQ_VPN);
            } catch (Exception e) {
                Toast.makeText(this, "Otra VPN está bloqueando el permiso", Toast.LENGTH_LONG).show();
            }
        } else {
            onActivityResult(REQ_VPN, RESULT_OK, null);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN && resultCode == RESULT_OK) {
            AdBlockVpnService.start(this);
            handler.postDelayed(this::actualizarUi, 500);
        } else if (requestCode == REQ_VPN) {
            Toast.makeText(this, "Sin el permiso de VPN no se pueden bloquear los anuncios",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void actualizarUi() {
        boolean on = AdBlockVpnService.running;
        estado.setText(on ? "✅ Anuncios bloqueados" : "⛔ Bloqueador desactivado");
        estado.setTextColor(on ? Color.rgb(46, 125, 50) : Color.rgb(198, 40, 40));
        botonActivar.setText(on ? "DESACTIVAR" : "ACTIVAR BLOQUEO");
        long total = AdBlockVpnService.totalCount.get();
        long bloq = AdBlockVpnService.blockedCount.get();
        estadisticas.setText("Dominios en la lista: " + Blocklist.size()
                + "\nConsultas: " + total + "   ·   Bloqueadas: " + bloq);
    }

    private void descargarListas() {
        Toast.makeText(this, "Descargando listas…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Set<String> set = new HashSet<>();
            int ok = 0;
            for (String url : LISTAS) {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    try (InputStream in = c.getInputStream()) {
                        Blocklist.read(in, set);
                        ok++;
                    } finally {
                        c.disconnect();
                    }
                } catch (Exception ignored) {
                }
            }
            final int descargadas = ok;
            if (ok > 0) {
                File tmp = new File(getFilesDir(), Blocklist.DOWNLOADED_FILE + ".tmp");
                try (OutputStream out = new FileOutputStream(tmp)) {
                    StringBuilder sb = new StringBuilder();
                    for (String d : set) sb.append(d).append('\n');
                    out.write(sb.toString().getBytes("UTF-8"));
                } catch (Exception e) {
                    ok = 0;
                }
                if (ok > 0) tmp.renameTo(new File(getFilesDir(), Blocklist.DOWNLOADED_FILE));
            }
            final int total = Blocklist.load(this);
            runOnUiThread(() -> {
                Toast.makeText(this, descargadas > 0
                        ? "Lista actualizada: " + total + " dominios bloqueados"
                        : "No se pudo descargar. Revisa tu conexión.", Toast.LENGTH_LONG).show();
                actualizarUi();
            });
        }).start();
    }

    private void mostrarConsejos() {
        String texto = "Xiaomi muestra anuncios desde varias apps del sistema. Además de activar el bloqueo, desactívalos aquí:\n\n"
                + "1. Ajustes → Contraseñas y seguridad → Autorización y revocación → desactiva «msa».\n\n"
                + "2. Ajustes → Contraseñas y seguridad → Privacidad → Servicios de anuncios → desactiva «Recomendaciones personalizadas».\n\n"
                + "3. Ajustes → Contraseñas y seguridad → Privacidad → desactiva «Enviar datos de uso» / «Programa de experiencia de usuario».\n\n"
                + "4. Seguridad → ⚙ → desactiva «Recibir recomendaciones». Haz lo mismo en Limpiador, Administrador de archivos, Descargas, Música, Vídeo, Temas y Navegador (ajustes de cada app → «Recomendaciones» desactivado).\n\n"
                + "5. Instalador de apps → ⚙ → desactiva «Recomendaciones» y «Análisis de seguridad».\n\n"
                + "6. Carpetas del escritorio: mantén pulsado el nombre de la carpeta → desactiva «Apps promocionadas».\n\n"
                + "7. Pantalla de bloqueo: desactiva «Carrusel de fondos» / «Glance».\n\n"
                + "8. Ajustes → Conexión y compartir → DNS privado → «Desactivado» (si no, el bloqueo puede no funcionar).\n\n"
                + "9. Para que MIUI no cierre el bloqueador: Ajustes → Apps → Quitar Anuncios → Ahorro de batería → «Sin restricciones», y activa «Inicio automático».";
        new AlertDialog.Builder(this)
                .setTitle("Quitar anuncios de MIUI / HyperOS")
                .setMessage(texto)
                .setPositiveButton("Abrir ajustes", (d, w) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_SETTINGS));
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }
}
