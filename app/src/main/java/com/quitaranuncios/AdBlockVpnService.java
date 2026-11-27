package com.quitaranuncios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * VPN local que solo intercepta DNS. Las consultas a dominios de anuncios reciben
 * 0.0.0.0; el resto se reenvía a un DNS público. El resto del tráfico no pasa por la VPN.
 */
public class AdBlockVpnService extends VpnService implements Runnable {

    public static final String ACTION_START = "com.quitaranuncios.START";
    public static final String ACTION_STOP = "com.quitaranuncios.STOP";
    static final String PREFS = "ajustes";
    static final String PREF_ENABLED = "activado";

    private static final String VPN_ADDRESS = "10.111.222.2";
    private static final String DNS_ADDRESS = "10.111.222.1";
    private static final String[] UPSTREAM = {"1.1.1.1", "8.8.8.8", "9.9.9.9", "2606:4700:4700::1111"};
    private static final String CHANNEL = "vpn";
    private static final int NOTIF_ID = 1;

    public static volatile boolean running;
    public static final AtomicLong blockedCount = new AtomicLong();
    public static final AtomicLong totalCount = new AtomicLong();

    private ParcelFileDescriptor tun;
    private FileOutputStream tunOut;
    private Thread thread;
    private ExecutorService pool;

    public static void start(Context ctx) {
        Intent i = new Intent(ctx, AdBlockVpnService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void stop(Context ctx) {
        ctx.startService(new Intent(ctx, AdBlockVpnService.class).setAction(ACTION_STOP));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        showNotification();
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            setEnabled(false);
            shutdown();
            stopSelf();
            return START_NOT_STICKY;
        }
        setEnabled(true);
        startVpn();
        return START_STICKY;
    }

    private void setEnabled(boolean on) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, on).apply();
    }

    private void showNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Bloqueador activo",
                    NotificationManager.IMPORTANCE_LOW));
        }
        int piFlags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), piFlags);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification n = b.setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("Quitar Anuncios activo")
                .setContentText("Bloqueando anuncios y rastreadores")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private synchronized void startVpn() {
        if (thread != null) return;
        Blocklist.load(this);
        try {
            int piFlags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
            Builder b = new Builder()
                    .setSession("Quitar Anuncios")
                    .addAddress(VPN_ADDRESS, 32)
                    .addDnsServer(DNS_ADDRESS)
                    .addRoute(DNS_ADDRESS, 32)
                    .setMtu(1500)
                    .setConfigureIntent(PendingIntent.getActivity(this, 0,
                            new Intent(this, MainActivity.class), piFlags));
            tun = b.establish();
        } catch (Exception e) {
            tun = null;
        }
        if (tun == null) {
            // Sin permiso de VPN (o revocado): hay que abrir la app para concederlo.
            setEnabled(false);
            shutdown();
            stopSelf();
            return;
        }
        tunOut = new FileOutputStream(tun.getFileDescriptor());
        pool = Executors.newFixedThreadPool(8);
        running = true;
        thread = new Thread(this, "dns-vpn");
        thread.start();
    }

    private synchronized void shutdown() {
        running = false;
        if (thread != null) thread.interrupt();
        thread = null;
        if (pool != null) pool.shutdownNow();
        pool = null;
        try {
            if (tun != null) tun.close();
        } catch (IOException ignored) {
        }
        tun = null;
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
    }

    @Override
    public void onRevoke() {
        // Otra VPN tomó el control o el usuario la desactivó desde ajustes.
        setEnabled(false);
        shutdown();
        stopSelf();
    }

    @Override
    public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    @Override
    public void run() {
        ParcelFileDescriptor fd = tun;
        if (fd == null) return;
        FileInputStream in = new FileInputStream(fd.getFileDescriptor());
        byte[] buf = new byte[32767];
        StructPollfd pfd = new StructPollfd();
        pfd.fd = fd.getFileDescriptor();
        pfd.events = (short) OsConstants.POLLIN;
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                pfd.revents = 0;
                int ready = Os.poll(new StructPollfd[]{pfd}, 1000);
                if (ready <= 0 || (pfd.revents & OsConstants.POLLIN) == 0) continue;
                int len = in.read(buf);
                if (len > 0) handlePacket(Arrays.copyOf(buf, len));
            } catch (Exception e) {
                if (!running) break;
                try {
                    Thread.sleep(50);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
    }

    private void handlePacket(byte[] p) {
        if (p.length < 28 || ((p[0] >> 4) & 0xF) != 4) return; // solo IPv4
        int ihl = (p[0] & 0xF) * 4;
        if ((p[9] & 0xFF) != 17 || p.length < ihl + 8) return; // solo UDP
        int dstPort = u16(p, ihl + 2);
        if (dstPort != 53) return;
        int udpLen = u16(p, ihl + 4);
        int dnsOff = ihl + 8;
        int dnsLen = Math.min(udpLen - 8, p.length - dnsOff);
        if (dnsLen < 12) return;
        final byte[] query = Arrays.copyOfRange(p, dnsOff, dnsOff + dnsLen);
        final byte[] orig = p;

        totalCount.incrementAndGet();
        String name = Dns.queryName(query);
        if (name != null && Blocklist.isBlocked(name)) {
            blockedCount.incrementAndGet();
            writeReply(orig, ihl, Dns.blockedResponse(query));
            return;
        }
        ExecutorService ex = pool;
        if (ex == null) return;
        try {
            ex.execute(() -> forward(orig, ihl, query));
        } catch (Exception ignored) {
        }
    }

    private void forward(byte[] orig, int ihl, byte[] query) {
        for (String server : UPSTREAM) {
            try (DatagramSocket s = new DatagramSocket()) {
                protect(s);
                s.setSoTimeout(3000);
                InetAddress addr = InetAddress.getByName(server);
                s.send(new DatagramPacket(query, query.length, addr, 53));
                byte[] rb = new byte[4096];
                DatagramPacket resp = new DatagramPacket(rb, rb.length);
                s.receive(resp);
                writeReply(orig, ihl, Arrays.copyOf(rb, resp.getLength()));
                return;
            } catch (Exception ignored) {
                // probar con el siguiente servidor
            }
        }
    }

    /** Construye un paquete IPv4/UDP de respuesta intercambiando origen y destino. */
    private void writeReply(byte[] orig, int ihl, byte[] payload) {
        int total = 20 + 8 + payload.length;
        byte[] r = new byte[total];
        r[0] = 0x45;
        r[2] = (byte) (total >> 8);
        r[3] = (byte) total;
        r[6] = 0x40; // no fragmentar
        r[8] = 64;   // TTL
        r[9] = 17;   // UDP
        System.arraycopy(orig, 16, r, 12, 4); // origen = destino original
        System.arraycopy(orig, 12, r, 16, 4); // destino = origen original
        int sum = checksum(r, 0, 20);
        r[10] = (byte) (sum >> 8);
        r[11] = (byte) sum;
        // UDP
        r[20] = orig[ihl + 2];
        r[21] = orig[ihl + 3];
        r[22] = orig[ihl];
        r[23] = orig[ihl + 1];
        int udpLen = 8 + payload.length;
        r[24] = (byte) (udpLen >> 8);
        r[25] = (byte) udpLen;
        // checksum UDP 0 = sin checksum (permitido en IPv4)
        System.arraycopy(payload, 0, r, 28, payload.length);
        FileOutputStream out = tunOut;
        if (out == null) return;
        synchronized (this) {
            try {
                out.write(r);
            } catch (IOException ignored) {
            }
        }
    }

    private static int u16(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static int checksum(byte[] b, int off, int len) {
        long sum = 0;
        for (int i = off; i < off + len; i += 2) {
            sum += ((b[i] & 0xFF) << 8) | (i + 1 < off + len ? (b[i + 1] & 0xFF) : 0);
        }
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        return (int) (~sum & 0xFFFF);
    }
}
