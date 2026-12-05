package com.deji.app;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Tiga daftar Settings.Global yang dibaca sistem secara sejajar menurut indeks:
 *   angle_gl_driver_selection_pkgs    paket1,paket2,...
 *   angle_gl_driver_selection_values  angle,native,...        (satu nilai per paket)
 *   angle_egl_features                fitur:fitur,fitur,...   (satu daftar per paket, dipisah ':')
 * Entri aplikasi lain dipertahankan apa adanya.
 */
final class AngleSettings {
    static final String KEY_PKGS = "angle_gl_driver_selection_pkgs";
    static final String KEY_VALUES = "angle_gl_driver_selection_values";
    static final String KEY_FEATURES = "angle_egl_features";
    static final String ANGLE = "angle";

    /** Fitur backend Vulkan ANGLE: naikkan level-of-detail minimum 1..4 (tekstur makin buram). */
    static final String F_LOD = "force_texture_lod_offset_";
    /** Fitur backend Vulkan ANGLE: paksa sampling nearest (tepi tekstur kotak-kotak). */
    static final String F_BLOCKY = "force_nearest_filtering";
    static final int MAX_LEVEL = 4;

    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9._:\\-]*");

    private final List<String> pkgs = new ArrayList<>();
    private final List<String> values = new ArrayList<>();
    private final List<String> features = new ArrayList<>();

    static final class Entry {
        final String value;
        final String features;

        Entry(String value, String features) {
            this.value = value;
            this.features = features;
        }

        /** Apakah entri ini buatan Deji (memuat salah satu fitur yang kita kelola). */
        boolean isOurs() {
            return features.contains(F_LOD) || features.contains(F_BLOCKY);
        }
    }

    /** Token aman dipakai di dalam tanda kutip tunggal shell. */
    static boolean safe(String s) {
        return s != null && !s.isEmpty() && SAFE.matcher(s).matches();
    }

    static AngleSettings parse(String p, String v, String f) {
        AngleSettings s = new AngleSettings();
        s.pkgs.addAll(split(p));
        s.values.addAll(split(v));
        s.features.addAll(split(f));
        // Sistem mengabaikan semua pilihan bila panjang daftar tidak sama; rapikan.
        while (s.values.size() < s.pkgs.size()) s.values.add("default");
        while (s.values.size() > s.pkgs.size()) s.values.remove(s.values.size() - 1);
        while (s.features.size() > s.pkgs.size()) s.features.remove(s.features.size() - 1);
        for (List<String> l : java.util.Arrays.asList(s.pkgs, s.values, s.features)) {
            for (String t : l) {
                if (!SAFE.matcher(t).matches()) {
                    throw new IllegalArgumentException("Daftar ANGLE berisi karakter tak dikenal");
                }
            }
        }
        return s;
    }

    private static List<String> split(String x) {
        List<String> r = new ArrayList<>();
        if (x == null) return r;
        x = x.trim();
        if (x.isEmpty() || x.equals("null")) return r;
        for (String t : x.split(",", -1)) r.add(t.trim());
        return r;
    }

    private int indexOf(String pkg) {
        return pkgs.indexOf(pkg);
    }

    Entry get(String pkg) {
        int i = indexOf(pkg);
        if (i < 0) return null;
        return new Entry(values.get(i), i < features.size() ? features.get(i) : "");
    }

    /** Tambah atau ganti entri paket (fitur dipisah ':'). */
    void put(String pkg, String value, String featuresColon) {
        int i = indexOf(pkg);
        if (i < 0) {
            pkgs.add(pkg);
            values.add(value);
            i = pkgs.size() - 1;
        } else {
            values.set(i, value);
        }
        if (featuresColon.isEmpty()) {
            if (i < features.size()) features.set(i, "");
        } else {
            while (features.size() <= i) features.add("");
            features.set(i, featuresColon);
        }
    }

    void remove(String pkg) {
        int i = indexOf(pkg);
        if (i < 0) return;
        pkgs.remove(i);
        values.remove(i);
        if (i < features.size()) features.remove(i);
    }

    String pkgsCsv() {
        return String.join(",", pkgs);
    }

    String valuesCsv() {
        return String.join(",", values);
    }

    String featuresCsv() {
        List<String> f = new ArrayList<>(features);
        while (!f.isEmpty() && f.get(f.size() - 1).isEmpty()) f.remove(f.size() - 1);
        return String.join(",", f);
    }

    /** Skrip shell yang menulis keadaan ini ke Settings.Global (hapus kunci bila daftar kosong). */
    String writeScript() {
        StringBuilder sb = new StringBuilder();
        if (pkgs.isEmpty()) {
            return sb.append("settings delete global ").append(KEY_PKGS)
                    .append("; settings delete global ").append(KEY_VALUES)
                    .append("; settings delete global ").append(KEY_FEATURES).toString();
        }
        // Nilai dan fitur ditulis lebih dulu, daftar paket terakhir.
        sb.append("settings put global ").append(KEY_VALUES).append(" '").append(valuesCsv()).append("'");
        String f = featuresCsv();
        if (f.isEmpty()) {
            sb.append(" && settings delete global ").append(KEY_FEATURES);
        } else {
            sb.append(" && settings put global ").append(KEY_FEATURES).append(" '").append(f).append("'");
        }
        sb.append(" && settings put global ").append(KEY_PKGS).append(" '").append(pkgsCsv()).append("'");
        return sb.toString();
    }

    // ---- level & gaya <-> daftar fitur ANGLE ----

    /** Daftar fitur (dipisah ':') untuk level 0..4 dan gaya blocky; "" berarti tidak ada perubahan. */
    static String featuresFor(int level, boolean blocky) {
        List<String> f = new ArrayList<>();
        if (level >= 1 && level <= MAX_LEVEL) f.add(F_LOD + level);
        if (blocky) f.add(F_BLOCKY);
        return String.join(":", f);
    }

    static int levelOf(String featuresColon) {
        for (int l = MAX_LEVEL; l >= 1; l--) {
            if (featuresColon.contains(F_LOD + l)) return l;
        }
        return 0;
    }

    static boolean blockyOf(String featuresColon) {
        return featuresColon.contains(F_BLOCKY);
    }
}
