package com.shiyas.cashcounter;

import android.Manifest;
import android.os.Handler;
import android.widget.ProgressBar;
import android.view.WindowManager;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.Spinner;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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
import android.os.SystemClock;
import android.os.Vibrator;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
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
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);   // keep the screen on while counting; it locked mid-count otherwise
        sp = getSharedPreferences("cash", MODE_PRIVATE);
        loadCurrent();
        camSwapLR = sp.getBoolean("camSwapLR", false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#f2f4f7"));

        // ---- Total header ----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER);
        head.setBackgroundColor(Color.parseColor("#14532d"));
        head.setPadding(dp(12), dp(14), dp(12), dp(8));
        TextView lbl = new TextView(this);
        lbl.setText("TOTAL"); lbl.setTextColor(Color.parseColor("#bbf7d0")); lbl.setTextSize(13);
        totalView = new TextView(this);
        totalView.setTextColor(Color.WHITE); totalView.setTextSize(34); totalView.setTypeface(Typeface.DEFAULT_BOLD);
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
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar.addView(b, lp);
        }
        LinearLayout bar2 = new LinearLayout(this);
        bar2.setPadding(dp(8), 0, dp(8), dp(8));
        bar2.setBackgroundColor(Color.WHITE);
        Button closeDay = btn("Close Day", Color.parseColor("#b45309"), 14);
        Button days = btn("Closed Days", Color.parseColor("#0f766e"), 14);
        Button manual = btn("Manual Count", Color.parseColor("#4338ca"), 14);
        for (Button b : new Button[]{manual, closeDay, days}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar2.addView(b, lp);
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout bar3 = new LinearLayout(this);
        bar3.setPadding(dp(8), 0, dp(8), dp(8));
        bar3.setBackgroundColor(Color.WHITE);
        Button aiPhoto = btn("AI Photo", Color.parseColor("#be185d"), 13);
        Button aiGal = btn("AI Gallery", Color.parseColor("#9d174d"), 13);
        Button aiSet = btn("AI Settings", Color.parseColor("#475569"), 13);
        for (Button b : new Button[]{aiPhoto, aiGal, aiSet}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            bar3.addView(b, lp);
        }
        root.addView(bar2, new LinearLayout.LayoutParams(-1, -2));
        root.addView(bar3, new LinearLayout.LayoutParams(-1, -2));
        aiPhoto.setOnClickListener(v -> aiStart(0));
        aiGal.setOnClickListener(v -> aiStart(1));
        aiSet.setOnClickListener(v -> aiSettings());
        closeDay.setOnClickListener(v -> closeDayDialog());
        days.setOnClickListener(v -> showDays());
        cam.setOnClickListener(v -> openCamera());
        manual.setOnClickListener(v -> showCounter(true));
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
            tone.stopTone();      // cancel any tone still sounding, so two quick beeps never overlap into a "double beep"
            tone.startTone(up ? ToneGenerator.TONE_PROP_BEEP : ToneGenerator.TONE_PROP_NACK, up ? 90 : 150);
        } catch (Exception ignored) { }
    }

    /** One long, clearly-single beep for a camera-counted note (the short beep() tone was easy to mistake for two). */
    void beepLong() {
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 95);
            tone.stopTone();
            tone.startTone(ToneGenerator.TONE_PROP_PROMPT, 180);   // one solid beep (TONE_PROP_BEEP2 is by definition a double beep)
        } catch (Exception ignored) { }
    }

    ToneGenerator toneSoft;
    /** Quiet, high double beep: "that touch was NOT counted" (too soon after the last one, or a second finger). */
    void beepIgnored() {
        try {
            if (toneSoft == null) toneSoft = new ToneGenerator(AudioManager.STREAM_MUSIC, 55);
            if (tone != null) tone.stopTone();
            toneSoft.stopTone();
            toneSoft.startTone(ToneGenerator.TONE_PROP_ACK, 300);
        } catch (Exception ignored) { }
    }

    @Override protected void onDestroy() {
        if (toneSoft != null) { toneSoft.release(); toneSoft = null; }
        if (tone != null) { tone.release(); tone = null; }
        super.onDestroy();
    }

    void buzz() {
        beepLong();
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
        piecesView.setText(pieces() + " notes   |   long-press a note = add quantity");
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
    SurfaceTexture camHeldSurface;                 // kept so the preview can restart after a pause without losing the dialog
    boolean camWasRunningBeforePause;
    static final int CIRCLE_DP = 110;   // on-screen diameter of the visible circle (and the masked hole)
    boolean camDark = false; float camSens = 0.55f; int camFrames = 0;
    boolean camRowSample = true;   // true = left/right on screen is the buffer's row direction, false = its column direction (depends on rotation; see startCamera)
    boolean camSwapLR;              // user-correctable, in case the rotation guess above has left/right backwards on this phone
    boolean leftArmed, rightArmed; long leftArmedAt, rightArmedAt;   // which half of the circle has seen motion, and when - decides the direction
    long camLastCountAt = 0;
    static final long CAM_COOLDOWN_MS = 90;   // minimum gap between two counts - short enough for a fast hand-to-hand riffle, still long enough that one note is not counted twice
    Button[] camBtns; boolean torch = true, camFront = false; Button torchBtn;

    boolean camManual = false;                     // true = Manual Count screen (big tap area, no camera)

    void openCamera() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 7); return;
        }
        showCamera();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 7 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) { if (pendingAi) { pendingAi = false; takeAiPhoto(); } else showCamera(); }
        else if (c == 7) Toast.makeText(this, "Camera permission is needed", Toast.LENGTH_LONG).show();
    }

    void updateCamInfo() {
        if (camInfo == null) return;
        if (camManual) updateTapTop();
        camInfo.setText("Counting " + DENOMS[camSel] + "   x " + counts[camSel] + "\nTotal " + money.format(total())
                + (camManual ? "" : camDark ? "\n\u25CF counted" : "\n\u25CB ready"));
        if (camBtns != null) for (int i = 0; i < camBtns.length; i++)
            camBtns[i].setBackground(bg(Color.parseColor(i == camSel ? "#16a34a" : "#475569"), 10));
    }

    void showCamera() { showCounter(false); }

    /** Counting screen. manual = same screen, but one big tap button fills the camera area and every touch counts 1. */
    void showCounter(final boolean manual) {
        camManual = manual;
        resetMotionState();
        camDlg = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);

        final TextureView tv = manual ? null : new TextureView(this);
        View camArea;
        if (manual) {
            camArea = tapArea();
        } else {
            FrameLayout fl = new FrameLayout(this);
            fl.addView(tv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            // Dark everywhere except a circular hole in the middle, so only the circle area shows the
            // camera - notes are moved through that visible hole; the rest of the shot is just masked off.
            MaskView mask = new MaskView(this, dp(CIRCLE_DP / 2));
            fl.addView(mask, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            camArea = fl;
        }
        box.addView(camArea, new LinearLayout.LayoutParams(-1, 0, 1f));

        camInfo = new TextView(this);
        camInfo.setTextColor(Color.WHITE); camInfo.setTextSize(20); camInfo.setGravity(Gravity.CENTER);
        camInfo.setPadding(dp(8), dp(8), dp(8), dp(4));
        box.addView(camInfo, new LinearLayout.LayoutParams(-1, -2));

        TextView hint = new TextView(this);
        hint.setText(manual ? "Pick the note value, then touch anywhere on the big button. Each touch = 1. Double beep + red = not counted."
                : "Pick the note value. Everything outside the yellow circle is masked dark - only the circle shows the camera. Hold the phone so that circle sits over the gap between your two hands, and flick each note left to right through it. Only a left-to-right pass counts - right-to-left or anything else does not. Tap Reset if something is left sitting in the circle; tap Flip L/R if it counts the wrong direction.");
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
        SeekBar sb = new SeekBar(this); sb.setMax(100); sb.setProgress(65);
        sr.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(manual ? delayRow() : sr, new LinearLayout.LayoutParams(-1, -2));
        // 0..1 motion-sensitivity fraction - right = more sensitive, catches a briefer/lighter pass
        // through the circle (used as a diff threshold in onFrame, not a brightness ratio anymore).
        if (!manual) camSens = 65 / 100f;
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean u) { camSens = v / 100f; }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });

        LinearLayout ar = new LinearLayout(this);
        ar.setPadding(dp(8), dp(4), dp(8), dp(10));
        Button minus = btn("-1", Color.parseColor("#64748b"), 18);
        Button done = btn("Done", Color.parseColor("#dc2626"), 18);
        torchBtn = manual ? null : btn("Flash ON", Color.parseColor("#f59e0b"), 16);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(52), 1f); l1.setMargins(dp(4), 0, dp(4), 0);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(52), 2f); l2.setMargins(dp(4), 0, dp(4), 0);
        if (!manual) ar.addView(torchBtn, l1);
        ar.addView(minus, l1); ar.addView(done, l2);
        box.addView(ar, new LinearLayout.LayoutParams(-1, -2));
        minus.setOnClickListener(v -> { if (counts[camSel] > 0) { counts[camSel]--; if (manual && taps[camSel] > 0) taps[camSel]--; refresh(); updateCamInfo(); beep(false); } });
        done.setOnClickListener(v -> camDlg.dismiss());
        if (!manual) torchBtn.setOnClickListener(v -> { torch = !torch; applyTorch(); });

        if (!manual) {
            LinearLayout rr = new LinearLayout(this);
            rr.setPadding(dp(8), 0, dp(8), dp(6));
            Button resetBtn = btn("Reset", Color.parseColor("#0ea5e9"), 15);
            Button flipBtn = btn("Flip L/R", Color.parseColor("#64748b"), 15);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(0, dp(44), 1f);
            rl.setMargins(dp(4), 0, dp(4), 0);
            rr.addView(resetBtn, rl); rr.addView(flipBtn, rl);
            box.addView(rr, new LinearLayout.LayoutParams(-1, -2));
            // Clears any stuck left/right half-crossing and the motion baseline - tap this if the
            // circle has had something sitting in it, or right after the camera opens.
            resetBtn.setOnClickListener(v -> { resetMotionState(); Toast.makeText(this, "Reset", Toast.LENGTH_SHORT).show(); });
            // The left/right guess is based on the camera's rotation and may come out backwards on
            // some phones - this flips it without needing a new app build.
            flipBtn.setOnClickListener(v -> {
                camSwapLR = !camSwapLR;
                sp.edit().putBoolean("camSwapLR", camSwapLR).apply();
                resetMotionState();
                Toast.makeText(this, camSwapLR ? "Direction flipped" : "Direction normal", Toast.LENGTH_SHORT).show();
            });
        }

        camDlg.setContentView(box);
        camDlg.setOnDismissListener(d -> stopCamera());
        if (!manual) tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { camHeldSurface = st; startCamera(st); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { camHeldSurface = null; stopCamera(); return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        camDlg.show();
        if (camDlg.getWindow() != null) camDlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        updateCamInfo();
    }

    // ---------- Manual Count tap area ----------
    static final int TAP_MIN_MS = 100, TAP_MAX_MS = 1500, TAP_STEP_MS = 50;
    static final int TAP_LIFT_MS = 50;            // a touch this soon after lifting is the same finger flickering
    int tapDelay = 300;                           // minimum time between two counts, set with the Delay slider
    long tapLastCount, tapLastUp;
    final int[] taps = new int[DENOMS.length];    // taps per note value since this screen was opened
    int tapsIgnored;
    TextView tapTop, tapIgnoredView; FrameLayout tapBox;

    TextView tapLabel(String t, int size, int gravity) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(size); v.setTextColor(Color.WHITE);
        v.setTypeface(Typeface.DEFAULT_BOLD); v.setGravity(Gravity.CENTER);
        tapBox.addView(v, new FrameLayout.LayoutParams(-1, -2, gravity));
        return v;
    }

    /** Big button for Manual Count: one finger touch = 1; touches inside the delay, or by a second finger, are refused. */
    View tapArea() {
        tapDelay = sp.getInt("tapDelay", 300);
        tapLastCount = 0; tapLastUp = 0; tapsIgnored = 0;
        java.util.Arrays.fill(taps, 0);
        tapBox = new FrameLayout(this);
        final FrameLayout f = tapBox;
        f.setBackground(bg(Color.parseColor("#16a34a"), 10));
        f.setContentDescription("Tap to count one");
        f.setSoundEffectsEnabled(false);           // only our own beeps, not the system click as well
        tapTop = tapLabel("", 44, Gravity.TOP);
        tapTop.setPadding(0, dp(10), 0, 0);
        tapLabel("TAP  +1", 30, Gravity.CENTER).setTextColor(Color.parseColor("#bbf7d0"));
        tapIgnoredView = tapLabel("", 15, Gravity.BOTTOM);
        tapIgnoredView.setPadding(0, 0, 0, dp(8));
        updateTapTop();
        f.setOnClickListener(v -> countTap(SystemClock.uptimeMillis()));   // accessibility / keyboard; touches are handled below
        f.setOnTouchListener((v, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                countTap(ev.getEventTime());
            } else if (a == MotionEvent.ACTION_POINTER_DOWN) {
                ignoreTap();
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                tapLastUp = ev.getEventTime();
                f.setBackground(bg(Color.parseColor("#16a34a"), 10));
            }
            return true;
        });
        return f;
    }

    void updateTapTop() {
        if (tapTop == null) return;
        tapTop.setText("Taps: " + taps[camSel]);
        tapIgnoredView.setText(tapsIgnored == 0 ? "" : "Double touches not counted: " + tapsIgnored);
    }

    void countTap(long now) {
        if (now - tapLastCount < tapDelay || now - tapLastUp < TAP_LIFT_MS) { ignoreTap(); return; }
        tapLastCount = now;
        tapBox.setBackground(bg(Color.parseColor("#15803d"), 10));
        counts[camSel]++; taps[camSel]++;
        refresh(); updateCamInfo(); buzz();
        floatNumber(String.valueOf(taps[camSel]));
    }

    void ignoreTap() {
        tapsIgnored++;
        tapBox.setBackground(bg(Color.parseColor("#b91c1c"), 10));   // red until the finger is lifted
        updateTapTop(); beepIgnored();
    }

    /** The tap number rises from the middle of the button and fades out. */
    void floatNumber(String t) {
        final FrameLayout f = tapBox;
        final TextView n = tapLabel(t, 90, Gravity.CENTER);
        n.animate().translationY(-f.getHeight() * 0.35f).alpha(0f).setDuration(900)
                .withEndAction(() -> f.removeView(n)).start();
    }

    void setTapDelayLabel(TextView l) { l.setText(String.format(Locale.US, "Delay %.2f s", tapDelay / 1000f)); }

    /** Delay slider: left = short (fast counting), right = long (safer against double counts). Remembered. */
    View delayRow() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(dp(12), dp(6), dp(12), dp(2));
        final TextView l = new TextView(this);
        l.setTextColor(Color.WHITE); setTapDelayLabel(l);
        r.addView(l, new LinearLayout.LayoutParams(dp(90), -2));
        SeekBar b = new SeekBar(this);
        b.setMax((TAP_MAX_MS - TAP_MIN_MS) / TAP_STEP_MS);
        b.setProgress((tapDelay - TAP_MIN_MS) / TAP_STEP_MS);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) { tapDelay = TAP_MIN_MS + v * TAP_STEP_MS; setTapDelayLabel(l); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { sp.edit().putInt("tapDelay", tapDelay).apply(); }
        });
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }

    void startCamera(SurfaceTexture st) {
        try {
            camFront = false;
            int use = -1;
            Camera.CameraInfo ci = new Camera.CameraInfo();
            for (int k = 0; k < Camera.getNumberOfCameras(); k++) {
                Camera.getCameraInfo(k, ci);
                if (ci.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) { use = k; break; }
            }
            if (use >= 0) { camera = Camera.open(use); camFront = true; } else camera = Camera.open();
            Camera.Parameters pr = camera.getParameters();
            Camera.Size best = null;
            for (Camera.Size z : pr.getSupportedPreviewSizes())
                if (best == null || Math.abs(z.width * z.height - 640 * 480) < Math.abs(best.width * best.height - 640 * 480)) best = z;
            if (best != null) pr.setPreviewSize(best.width, best.height);
            // the fastest fps range this camera supports, so a very brief note-block is not missed
            // between samples - a hand-to-hand riffle can pass faster than one frame at 30fps.
            try {
                int[] fastest = null;
                for (int[] r : pr.getSupportedPreviewFpsRange())
                    if (fastest == null || r[1] > fastest[1]) fastest = r;
                if (fastest != null) pr.setPreviewFpsRange(fastest[0], fastest[1]);
                else pr.setPreviewFpsRange(30000, 30000);
            } catch (Exception ignored) { }
            camera.setParameters(pr);
            applyTorch();
            int rot = camFront ? (360 - ci.orientation) % 360 : 90;
            camera.setDisplayOrientation(rot);
            // A 90/270 rotation swaps axes, so screen left-right becomes the buffer's row direction;
            // a 0/180 rotation keeps them aligned, so it stays the buffer's column direction. The
            // Flip L/R button corrects the sign if this guess runs backwards on a given phone/camera.
            camRowSample = (rot == 90 || rot == 270);
            final int w = pr.getPreviewSize().width, h = pr.getPreviewSize().height;
            camera.setPreviewTexture(st);
            camera.setPreviewCallback((data, c) -> onFrame(data, w, h));
            camera.startPreview();
        } catch (Exception e) {
            Toast.makeText(this, "Camera could not start: " + e.getMessage(), Toast.LENGTH_LONG).show();
            stopCamera();
        }
    }

    void applyTorch() {
        if (camFront) {   // the front camera has no flash: use full screen brightness as the light
            if (torchBtn != null) {
                torchBtn.setText(torch ? "Screen light ON" : "Screen light OFF");
                torchBtn.setBackground(bg(Color.parseColor(torch ? "#f59e0b" : "#64748b"), 10));
            }
            if (camDlg != null && camDlg.getWindow() != null) {
                WindowManager.LayoutParams lp = camDlg.getWindow().getAttributes();
                lp.screenBrightness = torch ? 1f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                camDlg.getWindow().setAttributes(lp);
            }
            resetMotionState();
            return;
        }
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
            resetMotionState();   // light level changed: restart the frame-diff baseline
        } catch (Exception ignored) { }
    }

    void stopCamera() {
        try { if (camera != null) { camera.setPreviewCallback(null); camera.stopPreview(); camera.release(); } } catch (Exception ignored) { }
        camera = null;
    }

    // Android stops delivering preview frames (and some phones revoke the camera outright) once the
    // app goes to the background - a notification shade pull or switching app included - so release the
    // camera here and reopen it on return, instead of leaving a frozen/black preview the user cannot count from.
    @Override protected void onPause() {
        super.onPause();
        camWasRunningBeforePause = camera != null;
        stopCamera();
    }

    @Override protected void onResume() {
        super.onResume();
        if (camWasRunningBeforePause && camDlg != null && camDlg.isShowing() && camHeldSurface != null) {
            resetMotionState();
            startCamera(camHeldSurface);
        }
        camWasRunningBeforePause = false;
    }

    static final int PATCH_HALF = 36;   // buffer-pixel half-size of the square sampled at the circle's center
    byte[] camPrevPatch;                // previous frame's patch, for a frame-to-frame motion difference

    /** Clears the motion baseline and any in-progress left/right pairing - used on open/resume/torch
     *  change (so a lighting jump or a fresh start is never mistaken for a count) and by the Reset button. */
    void resetMotionState() {
        camPrevPatch = null; camFrames = 0; camDark = false;
        leftArmed = false; rightArmed = false;
        updateCamInfo();
    }

    // Motion only, inside the small square at the buffer's center (which the screen's circular hole
    // sits over, regardless of camera rotation - the center stays the center under any rotation), split
    // into a screen-left half and a screen-right half. Overall light/dark is irrelevant: a note moving
    // through shows up as a spike in how much THIS frame's half differs from the LAST frame's same half.
    // Only a LEFT spike followed by a RIGHT spike counts - right-to-left, or any other motion, does not.
    void onFrame(byte[] y, int w, int h) {
        int n = w * h;
        if (y == null || y.length < n) return;
        int cx = w / 2, cy = h / 2;
        int half = Math.min(PATCH_HALF, Math.min(cx, cy) - 1);
        if (half < 4) return;
        int side = half * 2;
        boolean fresh = (camPrevPatch == null || camPrevPatch.length != side * side);
        if (fresh) camPrevPatch = new byte[side * side];
        long diffSumA = 0, diffSumB = 0; int countA = 0, countB = 0;
        int idx = 0;
        for (int ry = cy - half; ry < cy + half; ry++) {
            int base = ry * w + (cx - half);
            boolean rowIsA = ry < cy;
            for (int rx = 0; rx < side; rx++) {
                boolean isA = camRowSample ? rowIsA : (rx < half);
                int cur = y[base + rx] & 0xff;
                int d = Math.abs(cur - (camPrevPatch[idx] & 0xff));
                if (isA) { diffSumA += d; countA++; } else { diffSumB += d; countB++; }
                camPrevPatch[idx] = (byte) cur;
                idx++;
            }
        }
        camFrames++;
        if (fresh) return;   // nothing to diff against on the very first sampled frame
        float diffA = diffSumA / (float) Math.max(1, countA);
        float diffB = diffSumB / (float) Math.max(1, countB);
        float diffLeft = camSwapLR ? diffB : diffA, diffRight = camSwapLR ? diffA : diffB;
        // camSens is a 0..1 sensitivity fraction (right on the slider = higher = more sensitive);
        // map it to a per-pixel diff threshold - low enough to catch a fast, brief pass, high enough
        // that ordinary sensor noise (steady scene, nothing moving) never crosses it.
        float onThresh = 22f - camSens * 18f;
        long now = System.currentTimeMillis();

        if (camFrames > 15) {   // settle in first - so just opening the camera never counts by itself
            if (diffLeft > onThresh) { if (!leftArmed) { leftArmed = true; leftArmedAt = now; } }
            else if (diffLeft < onThresh * 0.5f) leftArmed = false;
            if (diffRight > onThresh) { if (!rightArmed) { rightArmed = true; rightArmedAt = now; } }
            else if (diffRight < onThresh * 0.5f) rightArmed = false;
            if (leftArmed && now - leftArmedAt > 500) leftArmed = false;     // one side alone, too long - not a full crossing
            if (rightArmed && now - rightArmedAt > 500) rightArmed = false;

            if (leftArmed && rightArmed) {
                if (leftArmedAt <= rightArmedAt && now - camLastCountAt > CAM_COOLDOWN_MS) {
                    camLastCountAt = now; counts[camSel]++; refresh(); camDark = true; buzz(); updateCamInfo();
                }   // right armed before left = right-to-left pass - seen, but deliberately not counted
                leftArmed = false; rightArmed = false;
            }
        }
        if (camDark && diffLeft < onThresh * 0.3f && diffRight < onThresh * 0.3f) { camDark = false; updateCamInfo(); }
    }

    /** Darkens the whole camera preview except a circular hole in the middle, so only that circle
     *  shows the live feed - notes are moved through the hole, the rest of the shot is just masked off. */
    static class MaskView extends View {
        private final Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radius;
        MaskView(android.content.Context c, float radiusPx) {
            super(c);
            radius = radiusPx;
            setLayerType(LAYER_TYPE_SOFTWARE, null);   // PorterDuff.CLEAR needs a software layer to punch a real hole
            clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(radiusPx * 0.05f);
            ring.setColor(Color.parseColor("#FFEB3B"));
        }
        @Override protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xDD000000);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            canvas.drawCircle(cx, cy, radius, clear);
            canvas.drawCircle(cx, cy, radius, ring);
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

    // ---------- AI photo counting (Gemini or Claude) ----------
    boolean pendingAi = false;
    AlertDialog busy;
    String aiRemark = "";
    int aiDenom = 0, aiLastSrc = 0;
    String aiPrompt() {
        int hint = sp.getInt("ai_bundle", 0);
        return "The photos show ONE pile of banknotes, all of the same denomination " + DENOMS[aiDenom] + ". "
            + "The denomination is already known - do NOT identify it. Your ONLY job is to count how many individual notes are in the pile. "
            + "Several photos = different sides/angles of the SAME pile: count the pile ONCE, never add the photos together. "
            + "The notes may be loose, in stacks, or in bundles; the number of notes in a bundle is NOT fixed, so never assume a standard size. "
            + "Method: on the side view of a stack, detect the thin sharp edge lines (each line is one note) and COUNT them carefully, in groups of ten, then count again to confirm; "
            + "where single lines cannot be separated, estimate from the stack thickness (one note is about 0.1 mm) or by comparing with a part you could count; "
            + "use all photos to cross-check, then add loose notes. "
            + (hint > 0 ? "A banded bank bundle often holds about " + hint + " notes, but verify by counting the edges. " : "")
            + "BE HONEST ABOUT DOUBT: if the photo is blurry, dark, cut off, the edges cannot be told apart, notes are hidden, or your two counts disagree, set \"doubt\" to true "
            + "and explain in \"reason\" what is wrong and what photo would help (for example: closer photo of the side edge, better light). "
            + "Reply with ONLY a JSON object: {\"count\": <integer>, \"confidence\": \"high\"|\"medium\"|\"low\", \"doubt\": <true|false>, \"reason\": \"<one or two short sentences>\"}. "
            + "Example: {\"count\":137,\"confidence\":\"high\",\"doubt\":false,\"reason\":\"counted 137 edge lines twice\"}.";
    }

    void aiSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(4));
        final CheckBox on = new CheckBox(this);
        on.setText("AI counting enabled (off = manual only)");
        on.setChecked(sp.getBoolean("ai_on", true));
        box.addView(on);
        final CheckBox bw = new CheckBox(this);
        bw.setText("Black & white + sharpen (faster, less detail - leave OFF for best accuracy)");
        bw.setChecked(sp.getBoolean("ai_bw2", false));
        box.addView(bw);
        final Spinner prov = new Spinner(this);
        prov.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Google Gemini", "Anthropic Claude"}));
        prov.setSelection("claude".equals(sp.getString("ai_provider", "gemini")) ? 1 : 0);
        box.addView(prov);
        final EditText key = new EditText(this);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint(sp.getString("ai_key", "").isEmpty() ? "Paste API key" : "Key saved (hidden) - leave empty to keep it");
        box.addView(key);
        final EditText bundle = new EditText(this);
        bundle.setInputType(InputType.TYPE_CLASS_NUMBER);
        bundle.setHint("Optional hint: usual notes per bundle (0 = AI counts by itself)");
        bundle.setText(String.valueOf(sp.getInt("ai_bundle", 0)));
        box.addView(bundle);
        final EditText model = new EditText(this);
        model.setHint("Model (empty = default)");
        model.setText(sp.getString("ai_model", ""));
        box.addView(model);
        TextView note = new TextView(this);
        note.setText("The key is stored only on this phone. Photos are sent to the chosen AI service. Always check the detected counts before adding.");
        note.setTextSize(12);
        box.addView(note);
        ScrollView ssv = new ScrollView(this);
        ssv.addView(box);
        new AlertDialog.Builder(this).setTitle("AI settings").setView(ssv)
                .setPositiveButton("Save", (d, w) -> {
                    SharedPreferences.Editor ed = sp.edit();
                    ed.putBoolean("ai_on", on.isChecked());
                    ed.putBoolean("ai_bw2", bw.isChecked());
                    try { ed.putInt("ai_bundle", Math.max(0, Integer.parseInt(bundle.getText().toString().trim()))); } catch (Exception ignored) { }
                    ed.putString("ai_provider", prov.getSelectedItemPosition() == 1 ? "claude" : "gemini");
                    String k = key.getText().toString().trim();
                    if (!k.isEmpty()) ed.putString("ai_key", k);
                    ed.putString("ai_model", model.getText().toString().trim());
                    ed.apply();
                    Toast.makeText(this, on.isChecked() ? "AI counting ON" : "AI counting OFF (manual)", Toast.LENGTH_SHORT).show();
                }).setNegativeButton("Cancel", null).show();
    }

    final java.util.ArrayList<String> aiShots = new java.util.ArrayList<>();

    void aiStart(int src) {
        if (!sp.getBoolean("ai_on", true) || sp.getString("ai_key", "").isEmpty()) {
            Toast.makeText(this, "First enable AI and paste your API key here, press Save, then tap AI Photo Count again", Toast.LENGTH_LONG).show();
            aiSettings(); return;
        }
        final int fsrc = src;
        String[] names = new String[DENOMS.length];
        for (int i = 0; i < DENOMS.length; i++) names[i] = String.valueOf(DENOMS[i]);
        new AlertDialog.Builder(this).setTitle("Which note are you counting?")
                .setItems(names, (d, which) -> { aiDenom = which; aiShots.clear(); aiLastSrc = fsrc; aiSource(fsrc); })
                .setNegativeButton("Cancel", null).show();
    }

    void aiSource(int which) {
        if (which == 0) {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                pendingAi = true; requestPermissions(new String[]{Manifest.permission.CAMERA}, 7);
            } else takeAiPhoto();
        } else {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(Intent.createChooser(i, "Choose photos"), 22);
        }
    }

    void aiPickSource() {
        new AlertDialog.Builder(this).setTitle(DENOMS[aiDenom] + " notes - photo " + (aiShots.size() + 1))
                .setItems(new String[]{"Take a photo", "Choose from gallery (can pick several)"}, (d, which) -> aiSource(which))
                .setNegativeButton("Cancel", null).show();
    }

    void takeAiPhoto() {
        try {
            File f = new File(getCacheDir(), "photo.jpg");
            if (f.exists()) f.delete();
            Uri u = Uri.parse("content://com.shiyas.cashcounter.photos/photo.jpg");
            Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, u);
            i.setClipData(ClipData.newRawUri("", u));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, 21);
        } catch (Exception e) { Toast.makeText(this, "No camera app: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) { if (!aiShots.isEmpty()) aiShotsDialog(); return; }
        final java.util.ArrayList<Uri> uris = new java.util.ArrayList<>();
        if (req == 21) uris.add(Uri.parse("content://com.shiyas.cashcounter.photos/photo.jpg"));
        else if (data != null) {
            if (data.getClipData() != null) for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
            else if (data.getData() != null) uris.add(data.getData());
        }
        if (uris.isEmpty()) return;
        busy = new AlertDialog.Builder(this).setMessage("Preparing photo...").setCancelable(false).show();
        final boolean bw = sp.getBoolean("ai_bw2", false);
        new Thread(() -> {
            String err = null;
            for (Uri u : uris) {
                try {
                    Bitmap b = prep(loadPhoto(u), bw);
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    b.compress(Bitmap.CompressFormat.JPEG, bw ? 85 : 88, bo);
                    aiShots.add(Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP));
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
            }
            final String fe = err;
            runOnUiThread(() -> {
                if (busy != null) busy.dismiss();
                if (fe != null) Toast.makeText(this, "Photo problem: " + fe, Toast.LENGTH_LONG).show();
                if (!aiShots.isEmpty()) aiShotsDialog();
            });
        }).start();
    }

    void aiShotsDialog() {
        new AlertDialog.Builder(this).setTitle(aiShots.size() + " photo(s) ready")
                .setMessage("Tip for bundles: take one photo from the top and one of the SIDE EDGE of the stack (edge lines show how many notes). The AI confirms the count from all views.")
                .setPositiveButton("Count now", (d, w) -> aiAnalyze())
                .setNeutralButton("Add another side", (d, w) -> aiPickSource())
                .setNegativeButton("Clear", (d, w) -> aiShots.clear()).show();
    }

    // small, grey, sharpened picture = quicker upload and answer
    Bitmap prep(Bitmap b, boolean gray) {
        float sc = 2400f / Math.max(b.getWidth(), b.getHeight());
        if (sc < 1f) b = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * sc), Math.round(b.getHeight() * sc), true);
        if (!gray) return b;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h], g = new int[w * h], o = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) { int c = px[i]; g[i] = (int) (0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255)); }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x, v = g[i];
            if (x > 0 && y > 0 && x < w - 1 && y < h - 1) {
                v = 5 * g[i] - g[i - 1] - g[i + 1] - g[i - w] - g[i + w];
                v = v < 0 ? 0 : v > 255 ? 255 : v;
            }
            o[i] = 0xff000000 | (v << 16) | (v << 8) | v;
        }
        return Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888);
    }

    Bitmap loadPhoto(Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / sample > 2400) sample *= 2;
        o = new BitmapFactory.Options(); o.inSampleSize = sample;
        Bitmap b;
        try (InputStream in = getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o); }
        if (b == null) throw new Exception("Could not read the photo");
        int deg = 0;
        try (InputStream in = getContentResolver().openInputStream(u)) {
            int ori = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            deg = ori == 6 ? 90 : ori == 3 ? 180 : ori == 8 ? 270 : 0;
        } catch (Exception ignored) { }
        if (deg != 0) { Matrix m = new Matrix(); m.postRotate(deg); b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); }
        return b;
    }

    void aiAnalyze() {
        LinearLayout pb = new LinearLayout(this);
        pb.setOrientation(LinearLayout.VERTICAL);
        pb.setPadding(dp(22), dp(18), dp(22), dp(10));
        TextView pm = new TextView(this);
        pm.setText("AI is counting the " + DENOMS[aiDenom] + " notes (" + aiShots.size() + " photo(s))..."); pm.setTextSize(16);
        pb.addView(pm);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(24)); bl.setMargins(0, dp(14), 0, dp(6));
        pb.addView(bar, bl);
        final TextView pt = new TextView(this);
        pt.setText("Waiting 0 s"); pt.setTextSize(13);
        pb.addView(pt);
        busy = new AlertDialog.Builder(this).setView(pb).setCancelable(false).show();
        final long t0 = System.currentTimeMillis();
        final Handler hd = new Handler(getMainLooper());
        final AlertDialog bd = busy;
        hd.post(new Runnable() { public void run() {
            if (!bd.isShowing()) return;
            pt.setText("Waiting " + (System.currentTimeMillis() - t0) / 1000 + " s");
            hd.postDelayed(this, 500);
        }});
        final String prov = sp.getString("ai_provider", "gemini"), key = sp.getString("ai_key", ""), mdl = sp.getString("ai_model", "");
        final java.util.ArrayList<String> shots = new java.util.ArrayList<>(aiShots);
        new Thread(() -> {
            try {
                // three independent counts in parallel; the median is used and a big spread = doubt
                final int N = 3;
                final int[] counts3 = new int[N]; final boolean[] ok = new boolean[N]; final String[] reasons = new String[N];
                final boolean[] dbt = new boolean[N]; final Exception[] errs = new Exception[N];
                Thread[] ts = new Thread[N];
                for (int r = 0; r < N; r++) {
                    final int id = r;
                    ts[r] = new Thread(() -> {
                        try {
                            JSONObject j = aiOnce(prov, key, mdl, shots);
                            counts3[id] = Math.max(0, j.optInt("count", 0));
                            String cf = j.optString("confidence", "low").toLowerCase(Locale.ROOT);
                            dbt[id] = j.optBoolean("doubt", false) || "low".equals(cf);
                            reasons[id] = j.optString("reason", "");
                            ok[id] = true;
                        } catch (Exception e) { errs[id] = e; }
                    });
                    ts[r].start();
                }
                for (Thread t : ts) t.join();
                java.util.ArrayList<Integer> vals = new java.util.ArrayList<>();
                int doubts = 0; String why = "", firstReason = ""; Exception anyErr = null;
                for (int r = 0; r < N; r++) {
                    if (ok[r]) { vals.add(counts3[r]); if (dbt[r]) { doubts++; if (why.isEmpty()) why = reasons[r]; } if (firstReason.isEmpty()) firstReason = reasons[r]; }
                    else if (anyErr == null) anyErr = errs[r];
                }
                if (vals.isEmpty()) throw anyErr != null ? anyErr : new Exception("No answer from the AI");
                java.util.Collections.sort(vals);
                final int count = vals.get(vals.size() / 2);
                int lo = vals.get(0), hi = vals.get(vals.size() - 1);
                boolean spread = vals.size() < 2 || (hi - lo) > Math.max(1, Math.round(0.06f * Math.max(1, count)));
                final boolean doubt = count == 0 || spread || doubts * 2 > vals.size();
                final String runs = "runs: " + vals.toString();
                final String reason = (spread ? "The " + vals.size() + " counts disagree (" + runs + "). " : "") + (doubt && !why.isEmpty() ? why : firstReason);
                final String conf = doubt ? "low" : (hi == lo ? "high" : "medium");
                final String fr = runs + "\n" + reason;
                runOnUiThread(() -> { if (busy != null) busy.dismiss(); aiResult(count, conf, doubt, fr); });
            } catch (final Exception e) {
                runOnUiThread(() -> { if (busy != null) busy.dismiss();
                    new AlertDialog.Builder(this).setTitle("AI count failed").setMessage(String.valueOf(e.getMessage()))
                            .setPositiveButton("OK", null).setNeutralButton("Retry", (d, w) -> aiAnalyze()).show(); });
            }
        }).start();
    }

    double aiTemp = 0.4;

    JSONObject aiOnce(String prov, String key, String mdl, java.util.List<String> shots) throws Exception {
        String text;
        if ("claude".equals(prov)) text = callClaude(key, mdl.isEmpty() ? "claude-sonnet-5-5" : mdl, shots);
        else {
            // strongest first; an old/unavailable model name returns 404, so fall through to the next one
            String[] tryList = mdl.isEmpty() ? new String[]{"gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-flash-latest", "gemini-flash-lite-latest"} : new String[]{mdl};
            text = null; Exception last = null;
            for (String m : tryList) {
                try { text = callGemini(key, m, shots); break; }
                catch (Exception ex) { last = ex; if (ex.getMessage() == null || !ex.getMessage().startsWith("HTTP 404")) throw ex; }
            }
            if (text == null) throw last;
        }
        int a = text.indexOf('{'), z = text.lastIndexOf('}');
        if (a < 0 || z < a) throw new Exception("AI did not return counts: " + text);
        return new JSONObject(text.substring(a, z + 1));
    }

    String post(String url, String[][] headers, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(90000);
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        for (String[] h : headers) c.setRequestProperty(h[0], h[1]);
        try (OutputStream os = c.getOutputStream()) { os.write(body.getBytes("UTF-8")); }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while (in != null && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
        String r = bo.toString("UTF-8");
        if (code >= 400) throw new Exception("HTTP " + code + ": " + (r.length() > 300 ? r.substring(0, 300) : r));
        return r;
    }

    String callGemini(String key, String model, java.util.List<String> shots) throws Exception {
        JSONArray parts = new JSONArray().put(new JSONObject().put("text", aiPrompt()));
        for (String b64 : shots) parts.put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", "image/jpeg").put("data", b64)));
        JSONObject body = new JSONObject()
                .put("contents", new JSONArray().put(new JSONObject().put("parts", parts)))
                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json").put("temperature", aiTemp));
        String r = post("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent",
                new String[][]{{"x-goog-api-key", key}}, body.toString());
        return new JSONObject(r).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
    }

    String callClaude(String key, String model, java.util.List<String> shots) throws Exception {
        JSONArray content = new JSONArray();
        for (String b64 : shots) content.put(new JSONObject().put("type", "image").put("source",
                new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", b64)));
        content.put(new JSONObject().put("type", "text").put("text", aiPrompt()));
        JSONObject body = new JSONObject().put("model", model).put("max_tokens", 400).put("temperature", aiTemp)
                .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", content)));
        String r = post("https://api.anthropic.com/v1/messages",
                new String[][]{{"x-api-key", key}, {"anthropic-version", "2023-06-01"}}, body.toString());
        return new JSONObject(r).getJSONArray("content").getJSONObject(0).getString("text");
    }

    void aiResult(final int count, String conf, boolean doubt, String reason) {
        final int dn = aiDenom;
        if (doubt) {
            new AlertDialog.Builder(this).setTitle("AI is not sure")
                    .setMessage("AI count: " + count + " x " + DENOMS[dn] + "  (confidence: " + conf + ")\n\n" + reason
                            + "\n\nThis result is not reliable. Discard it and take another photo?")
                    .setCancelable(false)
                    .setPositiveButton("Retake photo", (d, w) -> { aiShots.clear(); aiSource(aiLastSrc); })
                    .setNeutralButton("Add another side", (d, w) -> aiPickSource())
                    .setNegativeButton("Discard", (d, w) -> aiShots.clear()).show();
            return;
        }
        beep(true);
        new AlertDialog.Builder(this).setTitle("AI counted " + count + " x " + DENOMS[dn] + " = " + money.format((long) count * DENOMS[dn]))
                .setMessage("Confidence: " + conf + (reason.isEmpty() ? "" : "\n" + reason) + "\n\nOK adds " + count + " to the " + DENOMS[dn] + " count on the home page.")
                .setCancelable(false)
                .setPositiveButton("OK (add " + count + ")", (d, w) -> { counts[dn] += count; aiShots.clear(); refresh(); })
                .setNeutralButton("Set count = " + count, (d, w) -> { counts[dn] = count; aiShots.clear(); refresh(); })
                .setNegativeButton("Discard", (d, w) -> aiShots.clear()).show();
    }
}
