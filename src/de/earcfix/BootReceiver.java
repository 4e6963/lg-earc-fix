package de.earcfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String ip = ctx.getSharedPreferences(FixService.PREFS, Context.MODE_PRIVATE).getString("ip", "");
        if (ip.trim().isEmpty()) return;
        FixService.log("Started after " + intent.getAction());
        FixService.start(ctx, Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()));
    }
}
