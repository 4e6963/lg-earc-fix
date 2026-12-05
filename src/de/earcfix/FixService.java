package de.earcfix;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedList;
import java.util.Locale;

/**
 * Foreground service: whenever the TV wakes up (or boots), it watches the soundbar
 * for a while and switches it back to the target input if it ends up elsewhere.
 */
public class FixService extends Service {
    public static final String ACTION_CHECK = "de.earcfix.CHECK";
    public static final String PREFS = "earcfix";
    private static final String CHANNEL = "earcfix";
    private static final String TAG = "eARCFix";

    /** Inputs that count as "wrong": HDMI, HDMI2, HDMI3. */
    public static final String DEFAULT_BAD = "6,10,11";
    private static final int MAX_SWITCHES = 3;

    private static final LinkedList<String> LOG = new LinkedList<>();

    static java.util.Set<Integer> parseSet(String s) {
        java.util.Set<Integer> r = new java.util.HashSet<>();
        for (String part : s.split("[,; ]+")) {
            try { r.add(Integer.parseInt(part.trim())); } catch (Exception ignored) { }
        }
        return r;
    }

    private BroadcastReceiver screenReceiver;
    private Thread worker;

    public static synchronized void log(String s) {
        Log.i(TAG, s);
        String t = new SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(new Date());
        LOG.addFirst(t + "  " + s);
        while (LOG.size() > 40) LOG.removeLast();
    }

    public static synchronized String logText() {
        StringBuilder b = new StringBuilder();
        for (String s : LOG) b.append(s).append('\n');
        return b.length() == 0 ? "(noch keine Einträge)" : b.toString();
    }

    /** Starts the service (as a foreground service on Android 8+). */
    public static void start(Context ctx, boolean checkNow) {
        Intent i = new Intent(ctx, FixService.class);
        if (checkNow) i.setAction(ACTION_CHECK);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                Context.class.getMethod("startForegroundService", Intent.class).invoke(ctx, i);
            } else {
                ctx.startService(i);
            }
        } catch (Exception e) {
            log("Dienst konnte nicht starten: " + e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForeground(1, buildNotification());
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                log("TV eingeschaltet");
                runFix();
            }
        };
        registerReceiver(screenReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
        log("Dienst läuft");
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        Notification.Builder b = new Notification.Builder(this)
                .setContentTitle("eARC Fix aktiv")
                .setContentText("Hält die Soundbar auf eARC")
                .setSmallIcon(R.drawable.icon)
                .setOngoing(true);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> chCls = Class.forName("android.app.NotificationChannel");
                Object ch = chCls.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance(CHANNEL, "eARC Fix", 1 /* IMPORTANCE_MIN */);
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                NotificationManager.class.getMethod("createNotificationChannel", chCls).invoke(nm, ch);
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CHANNEL);
            } catch (Exception e) {
                log("Benachrichtigungskanal: " + e);
            }
        }
        return b.build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CHECK.equals(intent.getAction())) runFix();
        return START_STICKY;
    }

    private synchronized void runFix() {
        if (worker != null && worker.isAlive()) worker.interrupt();
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                enforce();
            }
        }, "earcfix-worker");
        worker.start();
    }

    private void enforce() {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String ip = p.getString("ip", "").trim();
        int target = p.getInt("func", 15);
        int windowSec = p.getInt("window", 45);
        java.util.Set<Integer> bad = parseSet(p.getString("bad", DEFAULT_BAD));
        if (ip.isEmpty()) {
            log("Keine IP eingestellt");
            return;
        }
        long end = System.currentTimeMillis() + windowSec * 1000L;
        Soundbar sb = null;
        int lastSeen = -2;
        int switches = 0;
        try {
            Thread.sleep(2000);
            while (System.currentTimeMillis() < end) {
                try {
                    if (sb == null) sb = new Soundbar(ip);
                    int cur = sb.getFunc();
                    if (cur != lastSeen) {
                        log("Soundbar-Eingang: " + (cur < 0 ? "keine Antwort" : String.valueOf(cur)));
                        lastSeen = cur;
                    }
                    if (cur >= 0 && bad.contains(cur)) {
                        if (switches >= MAX_SWITCHES) {
                            log("Max. " + MAX_SWITCHES + " Versuche erreicht, gebe auf");
                            break;
                        }
                        sb.setFunc(target);
                        switches++;
                        log("Eingang " + cur + " -> umgeschaltet auf " + target);
                        lastSeen = -2;
                        Thread.sleep(8000); // give the soundbar time to switch
                        continue;
                    }
                } catch (InterruptedException e) {
                    throw e;
                } catch (Exception e) {
                    String msg = "Nicht erreichbar: " + e.getClass().getSimpleName();
                    if (lastSeen != -3) log(msg);
                    lastSeen = -3;
                    if (sb != null) sb.close();
                    sb = null;
                }
                Thread.sleep(3000);
            }
            log("Überwachung beendet");
        } catch (InterruptedException e) {
            // a newer check took over
        } finally {
            if (sb != null) sb.close();
        }
    }

    @Override
    public void onDestroy() {
        if (screenReceiver != null) unregisterReceiver(screenReceiver);
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
