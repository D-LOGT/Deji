package com.deji.app;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Menjalankan proses; hasilnya keluaran gabungan ditambah baris akhir "@exit=KODE". */
final class ShellExec {
    private ShellExec() {}

    static String run(String... cmd) {
        StringBuilder sb = new StringBuilder();
        int code;
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[2048];
                int n;
                while ((n = r.read(buf)) != -1) sb.append(buf, 0, n);
            }
            code = p.waitFor();
        } catch (Exception e) {
            sb.append(e);
            code = -1;
        }
        return sb.append("\n@exit=").append(code).toString();
    }

    static boolean ok(String out) {
        return out != null && out.trim().endsWith("@exit=0");
    }

    /** Nilai dari baris "@tag=nilai" pada keluaran skrip, atau "" bila tidak ada. */
    static String tag(String out, String tag) {
        String prefix = "@" + tag + "=";
        for (String line : out.split("\n")) {
            if (line.startsWith(prefix)) return line.substring(prefix.length()).trim();
        }
        return "";
    }

    /** Ringkasan galat: baris pertama yang bukan penanda. */
    static String brief(String out) {
        for (String line : out.split("\n")) {
            String t = line.trim();
            if (!t.isEmpty() && !t.startsWith("@exit=")) return t;
        }
        return "perintah gagal";
    }
}
