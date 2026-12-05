package de.earcfix;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private EditText ip, func, window, bad;
    private TextView logView;
    private final Handler handler = new Handler();
    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            logView.setText(FixService.logText());
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final SharedPreferences p = getSharedPreferences(FixService.PREFS, MODE_PRIVATE);

        int pad = 32;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad * 2, pad, pad * 2, pad);

        TextView title = new TextView(this);
        title.setText("eARC Fix – LG Soundbar");
        title.setTextSize(26);
        root.addView(title);

        ip = field(root, "IP-Adresse der Soundbar", p.getString("ip", ""), InputType.TYPE_CLASS_TEXT);
        func = field(root, "Ziel-Eingang (15 = Optical/HDMI ARC)", String.valueOf(p.getInt("func", 15)),
                InputType.TYPE_CLASS_NUMBER);
        bad = field(root, "Nur umschalten, wenn Eingang = (6 = HDMI 1, 10 = HDMI 2, 11 = HDMI 3)",
                p.getString("bad", FixService.DEFAULT_BAD), InputType.TYPE_CLASS_TEXT);
        window = field(root, "Überwachen nach dem Einschalten (Sekunden)", String.valueOf(p.getInt("window", 45)),
                InputType.TYPE_CLASS_NUMBER);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button save = new Button(this);
        save.setText("Speichern & starten");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                p.edit()
                        .putString("ip", ip.getText().toString().trim())
                        .putInt("func", parse(func, 15))
                        .putInt("window", parse(window, 45))
                        .putString("bad", bad.getText().toString().trim())
                        .apply();
                FixService.log("Einstellungen gespeichert");
                FixService.start(MainActivity.this, false);
            }
        });
        Button test = new Button(this);
        test.setText("Jetzt prüfen");
        test.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FixService.log("Manuelle Prüfung");
                FixService.start(MainActivity.this, true);
            }
        });
        row.addView(save);
        row.addView(test);
        root.addView(row);

        TextView logTitle = new TextView(this);
        logTitle.setText("\nProtokoll:");
        root.addView(logTitle);
        logView = new TextView(this);
        logView.setTextSize(14);
        logView.setTypeface(android.graphics.Typeface.MONOSPACE);
        root.addView(logView);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);

        if (!p.getString("ip", "").isEmpty()) FixService.start(this, false);
        save.requestFocus();
    }

    private EditText field(LinearLayout root, String label, String value, int type) {
        TextView l = new TextView(this);
        l.setText(label);
        root.addView(l);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setText(value);
        root.addView(e);
        return e;
    }

    private static int parse(EditText e, int def) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (Exception ex) { return def; }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refresher);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresher);
        super.onPause();
    }
}
