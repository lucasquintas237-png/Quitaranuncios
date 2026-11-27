package com.quitaranuncios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;

/** Vuelve a activar el bloqueador al reiniciar el teléfono si estaba activado. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        boolean enabled = ctx.getSharedPreferences(AdBlockVpnService.PREFS, Context.MODE_PRIVATE)
                .getBoolean(AdBlockVpnService.PREF_ENABLED, false);
        if (enabled && VpnService.prepare(ctx) == null) {
            try {
                AdBlockVpnService.start(ctx);
            } catch (Exception ignored) {
            }
        }
    }
}
