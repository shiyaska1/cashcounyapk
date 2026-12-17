package com.shiyas.cashcounter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    // Notes and coins shown on the screen (change here if you need other values)
    static final int[] DENOMS = {1000, 500, 200, 100, 50, 20, 10, 5, 1};

    final int[] counts = new int[DENOMS.length];
    final TextView[] countViews = new TextView[DENOMS.length];
    final TextView[] subViews = new TextView[DENOMS.length];
    TextView totalView, piecesView;
    SharedPreferences sp;
    final DecimalFormat money = new DecimalFormat("#,##0");

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    GradientDrawable bg(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }

    Button btn(String t, int color, int sp) {
        Button b = new Button(this);
        b.setText(t); b.setTextColor(Color.WHITE); b.setTextSize(sp);
        b.setTypeface(Typeface.DEFAULT_BOLD); b.setAllCaps(false);
        b.setBackground(bg(color, 10));
        b.setPadding(0, 0, 0, 0);
        return b;
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        sp = getSharedPreferences("cash", MODE_PRIVATE);
        loadCurrent();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#f2f4f7"));

        // ---- Total header ----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER);
        head.setBackgroundColor(Color.parseColor("#14532d"));
        head.setPadding(dp(12), dp(28), dp(12), dp(12));
        TextView lbl = new TextView(this);
        lbl.setText("TOTAL"); lbl.setTextColor(Color.parseColor("#bbf7d0")); lbl.setTextSize(13);
        totalView = new TextView(this);
        totalView.setTextColor(Color.WHITE); totalView.setTextSize(40); totalView.setTypeface(Typeface.DEFAULT_BOLD);
        piecesView = new TextView(this);
        piecesView.setTextColor(Color.parseColor("#bbf7d0")); piecesView.setTextSize(13);
        head.addView(lbl); head.addView(totalView); head.addView(piecesView);
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // ---- Denomination rows ----
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        sv.addView(list);
        for (int i = 0; i < DENOMS.length; i++) list.addView(row(i));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---- Bottom actions ----
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(dp(8), dp(6), dp(8), dp(8));
        bar.setBackgroundColor(Color.WHITE);
        Button save = btn("Save", Color.parseColor("#15803d"), 16);
        Button hist = btn("History", Color.parseColor("#2563eb"), 16);
        Button reset = btn("Reset", Color.parseColor("#dc2626"), 16);
        for (Button b : new Button[]{save, hist, reset}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar.addView(b, lp);
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        save.setOnClickListener(v -> saveDialog());
        hist.setOnClickListener(v -> showHistory());
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("Clear all counts?")
                .setPositiveButton("Clear", (d, w) -> { for (int i = 0; i < counts.length; i++) counts[i] = 0; refresh(); })
                .setNegativeButton("Cancel", null).show());

        setContentView(root);
        refresh();
    }

    View row(final int i) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(5), dp(6), dp(5));
        r.setBackground(bg(Color.WHITE, 12));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.setMargins(0, dp(4), 0, dp(4));
        r.setLayoutParams(rp);

        // Big denomination button: every tap adds one note
        Button d = btn(String.valueOf(DENOMS[i]), Color.parseColor("#16a34a"), 24);
        r.addView(d, new LinearLayout.LayoutParams(dp(104), dp(60)));
        d.setOnClickListener(v -> { counts[i]++; refresh(); buzz(); });

        Button minus = btn("-", Color.parseColor("#64748b"), 22);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(44), dp(44));
        mp.setMargins(dp(8), 0, 0, 0);
        r.addView(minus, mp);
        minus.setOnClickListener(v -> { if (counts[i] > 0) { counts[i]--; refresh(); } });

        TextView c = new TextView(this);
        c.setGravity(Gravity.CENTER); c.setTextSize(22); c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setTextColor(Color.parseColor("#0f172a"));
        r.addView(c, new LinearLayout.LayoutParams(dp(52), -2));
        countViews[i] = c;
        c.setOnClickListener(v -> typeCount(i));

        Button plus = btn("+", Color.parseColor("#64748b"), 22);
        r.addView(plus, new LinearLayout.LayoutParams(dp(44), dp(44)));
        plus.setOnClickListener(v -> { counts[i]++; refresh(); });

        TextView sub = new TextView(this);
        sub.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); sub.setTextSize(16);
        sub.setTextColor(Color.parseColor("#334155"));
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        sp2.setMargins(dp(6), 0, dp(4), 0);
        r.addView(sub, sp2);
        subViews[i] = sub;
        return r;
    }

    void buzz() {
        try { Vibrator vb = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (vb != null) vb.vibrate(15); } catch (Exception ignored) { }
    }

    void typeCount(final int i) {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(counts[i])); e.selectAll();
        new AlertDialog.Builder(this).setTitle("Count of " + DENOMS[i]).setView(e)
                .setPositiveButton("OK", (d, w) -> {
                    try { counts[i] = Math.max(0, Integer.parseInt(e.getText().toString().trim())); } catch (Exception ex) { counts[i] = 0; }
                    refresh();
                }).setNegativeButton("Cancel", null).show();
    }

    long total() { long t = 0; for (int i = 0; i < DENOMS.length; i++) t += (long) DENOMS[i] * counts[i]; return t; }
    int pieces() { int n = 0; for (int c : counts) n += c; return n; }

    void refresh() {
        for (int i = 0; i < DENOMS.length; i++) {
            countViews[i].setText(String.valueOf(counts[i]));
            subViews[i].setText(counts[i] == 0 ? "" : money.format((long) DENOMS[i] * counts[i]));
        }
        totalView.setText(money.format(total()));
        piecesView.setText(pieces() + " notes / coins");
        storeCurrent();
    }

    void storeCurrent() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < counts.length; i++) sb.append(i == 0 ? "" : ",").append(counts[i]);
        sp.edit().putString("current", sb.toString()).apply();
    }

    void loadCurrent() {
        String s = sp.getString("current", "");
        if (s.isEmpty()) return;
        String[] p = s.split(",");
        for (int i = 0; i < p.length && i < counts.length; i++) {
            try { counts[i] = Integer.parseInt(p[i]); } catch (Exception ignored) { }
        }
    }

    // ---------- Save / history ----------
    void saveDialog() {
        if (total() == 0) { Toast.makeText(this, "Nothing to save", Toast.LENGTH_SHORT).show(); return; }
        final EditText e = new EditText(this);
        e.setHint("Note (optional) - e.g. Shop, Ahmed");
        new AlertDialog.Builder(this).setTitle("Save " + money.format(total())).setView(e)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        JSONArray arr = new JSONArray(sp.getString("history", "[]"));
                        JSONObject o = new JSONObject();
                        o.put("time", new SimpleDateFormat("dd MMM yyyy  HH:mm", Locale.getDefault()).format(new Date()));
                        o.put("note", e.getText().toString().trim());
                        o.put("total", total());
                        StringBuilder bd = new StringBuilder();
                        for (int i = 0; i < DENOMS.length; i++) if (counts[i] > 0) bd.append(DENOMS[i]).append(" x ").append(counts[i]).append("   ");
                        o.put("detail", bd.toString().trim());
                        JSONArray n = new JSONArray(); n.put(o);
                        for (int i = 0; i < arr.length(); i++) n.put(arr.get(i));
                        sp.edit().putString("history", n.toString()).apply();
                        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
                    } catch (Exception ex) { Toast.makeText(this, "Could not save", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("Cancel", null).show();
    }

    void showHistory() {
        try {
            final JSONArray arr = new JSONArray(sp.getString("history", "[]"));
            if (arr.length() == 0) { Toast.makeText(this, "No saved counts yet", Toast.LENGTH_SHORT).show(); return; }
            ScrollView sv = new ScrollView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(14), dp(8), dp(14), dp(8));
            sv.addView(box);
            final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Saved counts").setView(sv)
                    .setPositiveButton("Close", null).create();
            for (int i = 0; i < arr.length(); i++) {
                final int idx = i;
                JSONObject o = arr.getJSONObject(i);
                TextView t = new TextView(this);
                String note = o.optString("note");
                t.setText(money.format(o.getLong("total")) + (note.isEmpty() ? "" : "  -  " + note)
                        + "\n" + o.optString("time") + "\n" + o.optString("detail")
                        + "\n(tap to load, long-press to delete)");
                t.setTextSize(14); t.setPadding(dp(10), dp(10), dp(10), dp(10));
                t.setBackground(bg(Color.parseColor("#f1f5f9"), 10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(4), 0, dp(4));
                box.addView(t, lp);
                t.setOnClickListener(v -> {
                    // load the saved breakdown back into the counter
                    String det = ((JSONObject) safe(arr, idx)).optString("detail");
                    for (int k = 0; k < counts.length; k++) counts[k] = 0;
                    for (String part : det.split("   ")) {
                        String[] q = part.trim().split(" x ");
                        if (q.length == 2) for (int k = 0; k < DENOMS.length; k++)
                            if (String.valueOf(DENOMS[k]).equals(q[0])) { try { counts[k] = Integer.parseInt(q[1]); } catch (Exception ignored) { } }
                    }
                    refresh(); dlg.dismiss();
                });
                t.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this).setMessage("Delete this saved count?")
                            .setPositiveButton("Delete", (d2, w2) -> {
                                try {
                                    JSONArray n = new JSONArray();
                                    for (int k = 0; k < arr.length(); k++) if (k != idx) n.put(arr.get(k));
                                    sp.edit().putString("history", n.toString()).apply();
                                } catch (Exception ignored) { }
                                dlg.dismiss(); showHistory();
                            }).setNegativeButton("Cancel", null).show();
                    return true;
                });
            }
            dlg.show();
        } catch (Exception ex) { Toast.makeText(this, "History error", Toast.LENGTH_SHORT).show(); }
    }

    Object safe(JSONArray a, int i) { try { return a.get(i); } catch (Exception e) { return new JSONObject(); } }
}
