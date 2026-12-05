package com.deji.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 7;
    private static final Shell ROOT = s -> ShellExec.run("su", "-c", s);

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private ShizukuShell shizuku;
    private volatile Boolean rootOk;
    private String pkg;
    private boolean busy;

    private TextView access, note, levelText, result;
    private Button gameBtn, applyBtn, resetBtn;
    private SeekBar seek;
    private RadioButton smooth, blocky;

    private final Shizuku.OnBinderReceivedListener onBinder = this::updateAccess;
    private final Shizuku.OnBinderDeadListener onDead = this::updateAccess;
    private final Shizuku.OnRequestPermissionResultListener onPerm = (code, grant) -> updateAccess();

    // ------------------------------------------------------------------ siklus hidup

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("deji", MODE_PRIVATE);
        shizuku = new ShizukuShell(getPackageName());
        setContentView(buildUi());

        Shizuku.addBinderReceivedListenerSticky(onBinder);
        Shizuku.addBinderDeadListener(onDead);
        Shizuku.addRequestPermissionResultListener(onPerm);

        io.execute(() -> {
            boolean supported = ShellExec.run("getprop", "ro.gfx.angle.supported").startsWith("true");
            ui.post(() -> note.setVisibility(supported ? View.GONE : View.VISIBLE));
        });

        String saved = prefs.getString("pkg", null);
        if (AngleSettings.safe(saved)) select(saved, prefs.getString("label", saved), false);
        updateAccess();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateAccess();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeBinderDeadListener(onDead);
        Shizuku.removeRequestPermissionResultListener(onPerm);
        shizuku.unbind();
        io.shutdown();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ antarmuka

    private View buildUi() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(20), dp(20), dp(20));

        add(col, text("Deji", 32, true), 0);

        access = text("", 13, false);
        access.setAlpha(0.7f);
        add(col, access, 2);

        note = text("ANGLE sistem tidak terdeteksi (ro.gfx.angle.supported). Perubahan mungkin tidak berpengaruh.",
                13, false);
        note.setVisibility(View.GONE);
        add(col, note, 6);

        add(col, text("Game", 14, true), 24);
        gameBtn = new Button(this);
        gameBtn.setAllCaps(false);
        gameBtn.setText("Pilih game");
        gameBtn.setOnClickListener(v -> pickGame());
        add(col, gameBtn, 4);

        levelText = text("", 16, true);
        add(col, levelText, 24);
        seek = new SeekBar(this);
        seek.setMax(AngleSettings.MAX_LEVEL);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                levelText.setText("Detail tekstur · " + levelLabel(value));
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        levelText.setText("Detail tekstur · " + levelLabel(0));
        add(col, seek, 8);
        TextView hint = text("Makin tinggi, tekstur makin buram dan GPU makin ringan.", 13, false);
        hint.setAlpha(0.7f);
        add(col, hint, 2);

        add(col, text("Gaya", 14, true), 24);
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        smooth = new RadioButton(this);
        smooth.setText("Halus");
        smooth.setId(View.generateViewId());
        blocky = new RadioButton(this);
        blocky.setText("Blocky");
        blocky.setId(View.generateViewId());
        group.addView(smooth, new RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        group.addView(blocky, new RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        group.check(smooth.getId());
        add(col, group, 4);
        TextView hint2 = text("Halus: buram lembut. Blocky: tepi tekstur kotak-kotak.", 13, false);
        hint2.setAlpha(0.7f);
        add(col, hint2, 2);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        applyBtn = new Button(this);
        applyBtn.setText("Terapkan");
        applyBtn.setOnClickListener(v -> go(false));
        resetBtn = new Button(this);
        resetBtn.setText("Reset");
        resetBtn.setOnClickListener(v -> go(true));
        row.addView(applyBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(resetBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        add(col, row, 28);

        result = text("", 14, false);
        add(col, result, 16);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsets.CONSUMED;
        });
        return sv;
    }

    private TextView text(String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String levelLabel(int level) {
        return level == 0 ? "Asli" : "Level " + level;
    }

    private void setBusy(boolean b) {
        busy = b;
        applyBtn.setEnabled(!b);
        resetBtn.setEnabled(!b);
        gameBtn.setEnabled(!b);
    }

    // ------------------------------------------------------------------ akses (Shizuku / root)

    private boolean shizukuAlive() {
        try {
            return Shizuku.pingBinder() && !Shizuku.isPreV11();
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean shizukuGranted() {
        try {
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean isRoot() {
        return Boolean.TRUE.equals(rootOk);
    }

    private boolean ready() {
        if (shizukuAlive()) return shizukuGranted();
        return isRoot();
    }

    private void updateAccess() {
        ui.post(() -> {
            String s;
            if (shizukuAlive()) {
                if (shizukuGranted()) {
                    int uid;
                    try {
                        uid = Shizuku.getUid();
                    } catch (Throwable t) {
                        uid = -1;
                    }
                    s = "Akses: Shizuku (" + (uid == 0 ? "root" : "shell") + ")";
                } else {
                    s = "Shizuku aktif · izin diminta saat Terapkan";
                }
            } else if (isRoot()) {
                s = "Akses: root";
            } else {
                s = "Shizuku tidak aktif · root dicoba saat Terapkan";
            }
            access.setText(s);
            loadState();
        });
    }

    /** Memilih backend. Dipanggil dari thread latar. */
    private Shell shell() {
        if (shizukuAlive()) {
            if (shizukuGranted()) return shizuku;
            boolean denied;
            try {
                denied = Shizuku.shouldShowRequestPermissionRationale();
            } catch (Throwable t) {
                denied = false;
            }
            if (denied) {
                throw new IllegalStateException("Izin Shizuku ditolak. Aktifkan di aplikasi Shizuku.");
            }
            ui.post(() -> Shizuku.requestPermission(REQ_SHIZUKU));
            throw new IllegalStateException("Beri izin Shizuku, lalu tekan lagi.");
        }
        if (!isRoot()) rootOk = ShellExec.run("su", "-c", "id").contains("uid=0");
        if (isRoot()) return ROOT;
        throw new IllegalStateException("Tidak ada akses. Jalankan Shizuku atau beri izin root.");
    }

    // ------------------------------------------------------------------ pilih game

    @SuppressWarnings("deprecation")
    private void pickGame() {
        io.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<String[]> apps = new ArrayList<>(); // {label, paket, "0"=game | "1"=lainnya}
            Set<String> seen = new HashSet<>();
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                String pn = ai.packageName;
                if (pn.equals(getPackageName()) || !AngleSettings.safe(pn) || !seen.add(pn)) continue;
                boolean game = ai.category == ApplicationInfo.CATEGORY_GAME
                        || (ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
                apps.add(new String[]{String.valueOf(ri.loadLabel(pm)), pn, game ? "0" : "1"});
            }
            Collections.sort(apps, (a, b) ->
                    a[2].equals(b[2]) ? a[0].compareToIgnoreCase(b[0]) : a[2].compareTo(b[2]));
            String[] items = new String[apps.size()];
            for (int i = 0; i < items.length; i++) {
                items[i] = apps.get(i)[0] + (apps.get(i)[2].equals("0") ? "  (game)" : "");
            }
            ui.post(() -> new AlertDialog.Builder(this)
                    .setTitle("Pilih game")
                    .setItems(items, (d, which) -> select(apps.get(which)[1], apps.get(which)[0], true))
                    .show());
        });
    }

    private void select(String p, String label, boolean save) {
        pkg = p;
        gameBtn.setText(label.equals(p) ? p : label + "\n" + p);
        if (save) prefs.edit().putString("pkg", p).putString("label", label).apply();
        loadState();
    }

    // ------------------------------------------------------------------ baca / tulis setelan

    private static String readScript(String p) {
        return "echo \"@p=$(settings get global " + AngleSettings.KEY_PKGS + ")\"; "
                + "echo \"@v=$(settings get global " + AngleSettings.KEY_VALUES + ")\"; "
                + "echo \"@f=$(settings get global " + AngleSettings.KEY_FEATURES + ")\"; "
                + "echo \"@r=$(pidof " + p + ")\"";
    }

    /** Menyelaraskan slider dan pilihan gaya dengan keadaan sebenarnya di sistem. */
    private void loadState() {
        final String p = pkg;
        if (p == null || !ready()) return;
        io.execute(() -> {
            try {
                String out = shell().run(readScript(p));
                AngleSettings s = AngleSettings.parse(
                        ShellExec.tag(out, "p"), ShellExec.tag(out, "v"), ShellExec.tag(out, "f"));
                AngleSettings.Entry e = s.get(p);
                int level = 0;
                boolean bl = false;
                if (e != null && AngleSettings.ANGLE.equals(e.value)) {
                    level = AngleSettings.levelOf(e.features);
                    bl = AngleSettings.blockyOf(e.features);
                }
                final int fl = level;
                final boolean fb = bl;
                ui.post(() -> {
                    if (!p.equals(pkg)) return;
                    seek.setProgress(fl);
                    (fb ? blocky : smooth).setChecked(true);
                });
            } catch (Exception ignored) {
            }
        });
    }

    private static final class Change {
        String message = "";
        boolean running;
    }

    private void go(boolean reset) {
        if (pkg == null) {
            Toast.makeText(this, "Pilih game dulu", Toast.LENGTH_SHORT).show();
            return;
        }
        if (busy) return;
        final String p = pkg;
        final int level = seek.getProgress();
        final boolean bl = blocky.isChecked();
        setBusy(true);
        io.execute(() -> {
            String msg;
            boolean running = false;
            Shell sh = null;
            try {
                sh = shell();
                Change c = change(sh, p, level, bl, reset);
                msg = c.message;
                running = c.running;
            } catch (Exception e) {
                msg = "Gagal: " + e.getMessage();
            }
            final String m = msg;
            final boolean r = running;
            final Shell fsh = sh;
            ui.post(() -> {
                result.setText(m);
                setBusy(false);
                if (r && fsh != null) askRestart(fsh, p);
                loadState();
            });
        });
    }

    private Change change(Shell sh, String p, int level, boolean bl, boolean reset) throws Exception {
        String out = sh.run(readScript(p));
        AngleSettings s = AngleSettings.parse(
                ShellExec.tag(out, "p"), ShellExec.tag(out, "v"), ShellExec.tag(out, "f"));
        AngleSettings.Entry cur = s.get(p);
        Change c = new Change();
        String features = AngleSettings.featuresFor(level, bl);
        String key = "orig:" + p;
        boolean restore = reset || features.isEmpty();

        if (restore) {
            String orig = prefs.getString(key, null);
            if (orig == null) {
                if (cur == null || !cur.isOurs()) {
                    c.message = "Tidak ada perubahan Deji untuk game ini.";
                    return c;
                }
                s.remove(p);
            } else {
                int bar = orig.indexOf('|');
                if (bar < 0) s.remove(p);
                else s.put(p, orig.substring(0, bar), orig.substring(bar + 1));
            }
        } else {
            if (!prefs.contains(key)) {
                prefs.edit().putString(key,
                        cur == null || cur.isOurs() ? "-" : cur.value + "|" + cur.features).apply();
            }
            s.put(p, AngleSettings.ANGLE, features);
        }

        String w = sh.run(s.writeScript());
        if (!ShellExec.ok(w)) throw new IllegalStateException(ShellExec.brief(w));
        if (restore) prefs.edit().remove(key).apply();

        c.running = !ShellExec.tag(out, "r").isEmpty();
        if (restore) {
            c.message = "Dikembalikan ke setelan awal.";
        } else {
            c.message = "Diterapkan · " + (level > 0 ? "Level " + level : "tanpa turun detail")
                    + " · " + (bl ? "Blocky" : "Halus")
                    + "\nTutup paksa lalu buka ulang game agar berlaku.";
        }
        return c;
    }

    private void askRestart(Shell sh, String p) {
        new AlertDialog.Builder(this)
                .setMessage("Game sedang berjalan. Tutup paksa sekarang agar pengaturan berlaku?")
                .setPositiveButton("Tutup paksa", (d, w) -> io.execute(() -> {
                    try {
                        sh.run("am force-stop " + p);
                    } catch (Exception ignored) {
                    }
                }))
                .setNegativeButton("Nanti", null)
                .show();
    }
}
