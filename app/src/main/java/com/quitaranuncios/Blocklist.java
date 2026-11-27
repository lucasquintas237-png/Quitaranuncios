package com.quitaranuncios;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Lista de dominios bloqueados (incluida en la app + lista descargada opcional). */
public final class Blocklist {

    public static final String DOWNLOADED_FILE = "lista_descargada.txt";

    /** Dominios que nunca se bloquean aunque aparezcan en una lista descargada. */
    private static final String[] ALLOW = {
            "localhost", "xiaomi.com", "mi.com", "miui.com", "account.xiaomi.com",
            "update.miui.com", "api.account.xiaomi.com", "google.com", "googleapis.com",
            "gstatic.com", "connectivitycheck.gstatic.com", "play.googleapis.com",
            "android.clients.google.com", "whatsapp.net", "whatsapp.com"
    };

    private static volatile Set<String> blocked = Collections.emptySet();
    private static final Set<String> allow = new HashSet<>();

    static {
        Collections.addAll(allow, ALLOW);
    }

    private Blocklist() {}

    public static synchronized int load(Context ctx) {
        Set<String> set = new HashSet<>(4096);
        try (InputStream in = ctx.getAssets().open("lista_base.txt")) {
            read(in, set);
        } catch (IOException ignored) {
        }
        File f = new File(ctx.getFilesDir(), DOWNLOADED_FILE);
        if (f.exists()) {
            try (InputStream in = new FileInputStream(f)) {
                read(in, set);
            } catch (IOException ignored) {
            }
        }
        set.removeAll(allow);
        blocked = set;
        return set.size();
    }

    public static int size() {
        return blocked.size();
    }

    /** Lee formato hosts ("0.0.0.0 dominio") o un dominio por línea. */
    static void read(InputStream in, Set<String> out) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = r.readLine()) != null) {
            int hash = line.indexOf('#');
            if (hash >= 0) line = line.substring(0, hash);
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\s+");
            String d;
            if (parts.length >= 2 && (parts[0].equals("0.0.0.0") || parts[0].equals("127.0.0.1")
                    || parts[0].equals("::") || parts[0].equals("::1"))) {
                d = parts[1];
            } else if (parts.length == 1) {
                d = parts[0];
            } else {
                continue;
            }
            d = d.toLowerCase(Locale.ROOT);
            if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
            if (d.indexOf('.') < 0 || d.equals("0.0.0.0")) continue;
            out.add(d);
        }
    }

    /** true si el dominio o alguno de sus dominios padre está bloqueado. */
    public static boolean isBlocked(String domain) {
        if (domain == null || domain.isEmpty()) return false;
        Set<String> set = blocked;
        String d = domain;
        while (true) {
            if (allow.contains(d) && d.equals(domain)) return false;
            if (set.contains(d)) return true;
            int dot = d.indexOf('.');
            if (dot < 0 || dot == d.length() - 1) return false;
            d = d.substring(dot + 1);
        }
    }
}
