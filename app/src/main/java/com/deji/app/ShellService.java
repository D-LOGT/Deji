package com.deji.app;

/** Dijalankan Shizuku di proses terpisah dengan identitas shell/root. */
public class ShellService extends IShell.Stub {
    public ShellService() {}

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public String exec(String script) {
        return ShellExec.run("/system/bin/sh", "-c", script);
    }
}
