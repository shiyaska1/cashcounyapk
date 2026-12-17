package com.shiyas.cashcounter;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Build;
import android.view.TextureView;
import android.widget.HorizontalScrollView;
import android.widget.SeekBar;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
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
        Button cam = btn("Camera", Color.parseColor("#7c3aed"), 16);
        for (Button b : new Button[]{cam, save, hist, reset}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(52), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar.addView(b, lp);
        }
        LinearLayout bar2 = new LinearLayout(this);
        bar2.setPadding(dp(8), 0, dp(8), dp(8));
        bar2.setBackgroundColor(Color.WHITE);
        Button closeDay = btn("Close Day", Color.parseColor("#b45309"), 16);
        Button days = btn("Closed Days", Color.parseColor("#0f766e"), 16);
        for (Button b : new Button[]{closeDay, days}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar2.addView(b, lp);
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        root.addView(bar2, new LinearLayout.LayoutParams(-1, -2));
        closeDay.setOnClickListener(v -> closeDayDialog());
        days.setOnClickListener(v -> showDays());
        cam.setOnClickListener(v -> openCamera());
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
        d.setOnLongClickListener(v -> { addQty(i); return true; });

        Button minus = btn("-", Color.parseColor("#64748b"), 22);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(44), dp(44));
        mp.setMargins(dp(8), 0, 0, 0);
        r.addView(minus, mp);
        minus.setOnClickListener(v -> { if (counts[i] > 0) { counts[i]--; refresh(); beep(false); } });

        TextView c = new TextView(this);
        c.setGravity(Gravity.CENTER); c.setTextSize(22); c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setTextColor(Color.parseColor("#0f172a"));
        r.addView(c, new LinearLayout.LayoutParams(dp(52), -2));
        countViews[i] = c;
        c.setOnClickListener(v -> typeCount(i));

        Button plus = btn("+", Color.parseColor("#64748b"), 22);
        r.addView(plus, new LinearLayout.LayoutParams(dp(44), dp(44)));
        plus.setOnClickListener(v -> { counts[i]++; refresh(); beep(true); });

        TextView sub = new TextView(this);
        sub.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); sub.setTextSize(16);
        sub.setTextColor(Color.parseColor("#334155"));
        LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        sp2.setMargins(dp(6), 0, dp(4), 0);
        r.addView(sub, sp2);
        subViews[i] = sub;
        return r;
    }

    ToneGenerator tone;
    void beep(boolean up) {
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 90);
            tone.startTone(up ? ToneGenerator.TONE_PROP_BEEP : ToneGenerator.TONE_PROP_NACK, up ? 90 : 150);
        } catch (Exception ignored) { }
    }

    @Override protected void onDestroy() {
        if (tone != null) { tone.release(); tone = null; }
        super.onDestroy();
    }

    void buzz() {
        beep(true);
        try { Vibrator vb = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (vb != null) vb.vibrate(15); } catch (Exception ignored) { }
    }

    // Long-press a note: add many at once without counting (e.g. someone hands over 10 x 500). Negative = take out.
    void addQty(final int i) {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setHint("e.g. 10   (use -5 to remove 5)");
        new AlertDialog.Builder(this).setTitle("Add quantity of " + DENOMS[i])
                .setMessage("Now " + counts[i] + " x " + DENOMS[i])
                .setView(e)
                .setPositiveButton("Add", (d, w) -> {
                    try {
                        int q = Integer.parseInt(e.getText().toString().trim());
                        counts[i] = Math.max(0, counts[i] + q);
                        refresh(); beep(q >= 0);
                    } catch (Exception ex) { /* empty or invalid: ignore */ }
                }).setNegativeButton("Cancel", null).show();
        e.requestFocus();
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
        piecesView.setText(pieces() + " notes / coins   |   long-press a note to add a quantity");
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

    // ---------- Camera counting: every time darkness comes in front of the camera, count 1 ----------
    Camera camera; Dialog camDlg; TextView camInfo; int camSel = 4;
    boolean camDark = false; float camBase = -1, camSens = 0.55f; int camFrames = 0;
    Button[] camBtns; boolean torch = true; Button torchBtn;

    void openCamera() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 7); return;
        }
        showCamera();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 7 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) showCamera();
        else if (c == 7) Toast.makeText(this, "Camera permission is needed", Toast.LENGTH_LONG).show();
    }

    void updateCamInfo() {
        if (camInfo == null) return;
        camInfo.setText("Counting " + DENOMS[camSel] + "   x " + counts[camSel] + "\nTotal " + money.format(total())
                + (camDark ? "\n\u25CF DARK" : "\n\u25CB light"));
        if (camBtns != null) for (int i = 0; i < camBtns.length; i++)
            camBtns[i].setBackground(bg(Color.parseColor(i == camSel ? "#16a34a" : "#475569"), 10));
    }

    void showCamera() {
        camDark = false; camBase = -1; camFrames = 0;
        camDlg = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);

        TextureView tv = new TextureView(this);
        box.addView(tv, new LinearLayout.LayoutParams(-1, 0, 1f));

        camInfo = new TextView(this);
        camInfo.setTextColor(Color.WHITE); camInfo.setTextSize(20); camInfo.setGravity(Gravity.CENTER);
        camInfo.setPadding(dp(8), dp(8), dp(8), dp(4));
        box.addView(camInfo, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = new TextView(this);
        hint.setText("Pick the note value, hold the phone so the notes pass in front of the camera. Each dark pass = 1.");
        hint.setTextColor(Color.parseColor("#cbd5e1")); hint.setTextSize(12); hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(12), 0, dp(12), dp(6));
        box.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout dr = new LinearLayout(this);
        dr.setPadding(dp(6), 0, dp(6), 0);
        hs.addView(dr);
        camBtns = new Button[DENOMS.length];
        for (int i = 0; i < DENOMS.length; i++) {
            final int k = i;
            Button b = btn(String.valueOf(DENOMS[i]), Color.parseColor("#475569"), 18);
            camBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(78), dp(48));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dr.addView(b, lp);
            b.setOnClickListener(v -> { camSel = k; updateCamInfo(); });
        }
        box.addView(hs, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL); sr.setPadding(dp(12), dp(6), dp(12), dp(2));
        TextView sl = new TextView(this); sl.setText("Sensitivity"); sl.setTextColor(Color.WHITE);
        sr.addView(sl);
        SeekBar sb = new SeekBar(this); sb.setMax(100); sb.setProgress(50);
        sr.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(sr, new LinearLayout.LayoutParams(-1, -2));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean u) { camSens = 0.75f - v * 0.005f; } // right = more sensitive
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });

        LinearLayout ar = new LinearLayout(this);
        ar.setPadding(dp(8), dp(4), dp(8), dp(10));
        Button minus = btn("-1", Color.parseColor("#64748b"), 18);
        Button done = btn("Done", Color.parseColor("#dc2626"), 18);
        torchBtn = btn("Flash ON", Color.parseColor("#f59e0b"), 16);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(52), 1f); l1.setMargins(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(52), 2f); l2.setMargins(dp(4), 0, dp(4), 0);
        ar.addView(torchBtn, l1); ar.addView(minus, l1); ar.addView(done, l2);
        box.addView(ar, new LinearLayout.LayoutParams(-1, -2));
        minus.setOnClickListener(v -> { if (counts[camSel] > 0) { counts[camSel]--; refresh(); updateCamInfo(); beep(false); } });
        done.setOnClickListener(v -> camDlg.dismiss());
        torchBtn.setOnClickListener(v -> { torch = !torch; applyTorch(); });

        camDlg.setContentView(box);
        camDlg.setOnDismissListener(d -> stopCamera());
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { startCamera(st); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { stopCamera(); return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        camDlg.show();
        updateCamInfo();
    }

    void startCamera(SurfaceTexture st) {
        try {
            camera = Camera.open();
            Camera.Parameters pr = camera.getParameters();
            Camera.Size best = null;
            for (Camera.Size z : pr.getSupportedPreviewSizes())
                if (best == null || Math.abs(z.width * z.height - 640 * 480) < Math.abs(best.width * best.height - 640 * 480)) best = z;
            if (best != null) pr.setPreviewSize(best.width, best.height);
            try { pr.setPreviewFpsRange(30000, 30000); } catch (Exception ignored) { }
            camera.setParameters(pr);
            applyTorch();
            camera.setDisplayOrientation(90);
            final int w = pr.getPreviewSize().width, h = pr.getPreviewSize().height;
            camera.setPreviewTexture(st);
            camera.setPreviewCallback((data, c) -> onFrame(data, w * h));
            camera.startPreview();
        } catch (Exception e) {
            Toast.makeText(this, "Camera could not start: " + e.getMessage(), Toast.LENGTH_LONG).show();
            stopCamera();
        }
    }

    void applyTorch() {
        if (torchBtn != null) {
            torchBtn.setText(torch ? "Flash ON" : "Flash OFF");
            torchBtn.setBackground(bg(Color.parseColor(torch ? "#f59e0b" : "#64748b"), 10));
        }
        if (camera == null) return;
        try {
            Camera.Parameters pr = camera.getParameters();
            if (pr.getSupportedFlashModes() == null) { Toast.makeText(this, "No flash on this camera", Toast.LENGTH_SHORT).show(); return; }
            pr.setFlashMode(torch ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(pr);
            camBase = -1; camFrames = 0;   // light level changed: measure the baseline again
        } catch (Exception ignored) { }
    }

    void stopCamera() {
        try { if (camera != null) { camera.setPreviewCallback(null); camera.stopPreview(); camera.release(); } } catch (Exception ignored) { }
        camera = null;
    }

    // Brightness of the frame; light -> dark = one note passed
    void onFrame(byte[] y, int n) {
        if (y == null || y.length < n) return;
        long sum = 0; int c = 0;
        for (int i = 0; i < n; i += 11) { sum += (y[i] & 0xff); c++; }
        float luma = sum / (float) Math.max(1, c);
        camFrames++;
        if (camBase < 0) camBase = luma;
        if (!camDark) {
            if (camFrames > 12 && luma < camBase * camSens) {
                camDark = true; counts[camSel]++; refresh(); buzz(); updateCamInfo();
            } else if (luma > camBase * 0.8f) {
                camBase = camBase * 0.95f + luma * 0.05f;   // follow slow lighting changes
            }
        } else if (luma > camBase * Math.min(0.95f, camSens + 0.2f)) {
            camDark = false; updateCamInfo();
        }
    }

    // ---------- Day closing: store the day in memory, then start a fresh section ----------
    void closeDayDialog() {
        final EditText e = new EditText(this);
        e.setHint("Note (optional)");
        new AlertDialog.Builder(this).setTitle("Close day  -  total " + money.format(total()))
                .setMessage("The day is saved in the phone memory and the counter is reset for the next section.")
                .setView(e)
                .setPositiveButton("Close day", (d, w) -> {
                    try {
                        JSONArray arr = new JSONArray(sp.getString("days", "[]"));
                        JSONObject o = new JSONObject();
                        o.put("date", new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date()));
                        o.put("closedAt", new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
                        o.put("note", e.getText().toString().trim());
                        o.put("total", total());
                        StringBuilder bd = new StringBuilder();
                        for (int i = 0; i < DENOMS.length; i++) if (counts[i] > 0) bd.append(DENOMS[i]).append(" x ").append(counts[i]).append("\n");
                        o.put("detail", bd.toString().trim());
                        // the counts saved during this section move into the closed day
                        JSONArray hist = new JSONArray(sp.getString("history", "[]"));
                        long saved = 0;
                        for (int i = 0; i < hist.length(); i++) saved += hist.getJSONObject(i).optLong("total");
                        o.put("savedEntries", hist.length());
                        o.put("savedTotal", saved);
                        o.put("history", hist);
                        JSONArray n = new JSONArray(); n.put(o);
                        for (int i = 0; i < arr.length(); i++) n.put(arr.get(i));
                        sp.edit().putString("days", n.toString()).putString("history", "[]").apply();
                        for (int i = 0; i < counts.length; i++) counts[i] = 0;
                        refresh();
                        Toast.makeText(this, "Day closed and saved. New section started.", Toast.LENGTH_LONG).show();
                    } catch (Exception ex) { Toast.makeText(this, "Could not close the day", Toast.LENGTH_SHORT).show(); }
                }).setNegativeButton("Cancel", null).show();
    }

    void showDays() {
        try {
            final JSONArray arr = new JSONArray(sp.getString("days", "[]"));
            if (arr.length() == 0) { Toast.makeText(this, "No closed days yet", Toast.LENGTH_SHORT).show(); return; }
            ScrollView sv = new ScrollView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(14), dp(8), dp(14), dp(8));
            sv.addView(box);
            final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Closed days").setView(sv)
                    .setPositiveButton("Close", null).create();
            for (int i = 0; i < arr.length(); i++) {
                final int idx = i;
                final JSONObject o = arr.getJSONObject(i);
                TextView t = new TextView(this);
                String note = o.optString("note");
                t.setText(o.optString("date") + "  (closed " + o.optString("closedAt") + ")" + (note.isEmpty() ? "" : "  -  " + note)
                        + "\nOn screen: " + money.format(o.optLong("total"))
                        + "\nSaved entries: " + o.optInt("savedEntries") + "  =  " + money.format(o.optLong("savedTotal"))
                        + "\n(tap for details, long-press to delete)");
                t.setTextSize(14); t.setPadding(dp(10), dp(10), dp(10), dp(10));
                t.setBackground(bg(Color.parseColor("#ecfeff"), 10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(4), 0, dp(4));
                box.addView(t, lp);
                t.setOnClickListener(v -> {
                    StringBuilder sb = new StringBuilder(o.optString("detail"));
                    JSONArray h = o.optJSONArray("history");
                    if (h != null && h.length() > 0) {
                        sb.append("\n\nSaved entries:");
                        for (int k = h.length() - 1; k >= 0; k--) {
                            JSONObject q = h.optJSONObject(k);
                            if (q != null) sb.append("\n").append(q.optString("time")).append("  ").append(money.format(q.optLong("total")))
                                    .append(q.optString("note").isEmpty() ? "" : "  " + q.optString("note"));
                        }
                    }
                    new AlertDialog.Builder(this).setTitle(o.optString("date")).setMessage(sb.toString())
                            .setPositiveButton("OK", null).show();
                });
                t.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this).setMessage("Delete this closed day?")
                            .setPositiveButton("Delete", (d2, w2) -> {
                                try {
                                    JSONArray n = new JSONArray();
                                    for (int k = 0; k < arr.length(); k++) if (k != idx) n.put(arr.get(k));
                                    sp.edit().putString("days", n.toString()).apply();
                                } catch (Exception ignored) { }
                                dlg.dismiss(); showDays();
                            }).setNegativeButton("Cancel", null).show();
                    return true;
                });
            }
            dlg.show();
        } catch (Exception ex) { Toast.makeText(this, "Days error", Toast.LENGTH_SHORT).show(); }
    }
}
