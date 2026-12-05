package com.deji.app;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import rikka.shizuku.Shizuku;

/** Mengikat ShellService lewat Shizuku dan meneruskan skrip ke sana. */
final class ShizukuShell implements Shell {
    private final Object lock = new Object();
    private final Shizuku.UserServiceArgs args;
    private IShell svc;
    private boolean binding;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            synchronized (lock) {
                svc = IShell.Stub.asInterface(binder);
                binding = false;
                lock.notifyAll();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            synchronized (lock) {
                svc = null;
                binding = false;
            }
        }
    };

    ShizukuShell(String appPackage) {
        args = new Shizuku.UserServiceArgs(new ComponentName(appPackage, ShellService.class.getName()))
                .tag("deji-shell")
                .processNameSuffix("shell")
                .daemon(false)
                .version(1);
    }

    @Override
    public String run(String script) throws Exception {
        return bound().exec(script);
    }

    private IShell bound() throws Exception {
        synchronized (lock) {
            if (svc != null && !svc.asBinder().pingBinder()) svc = null;
            if (svc == null && !binding) {
                binding = true;
                new Handler(Looper.getMainLooper()).post(() -> Shizuku.bindUserService(args, conn));
            }
            long end = SystemClock.uptimeMillis() + 10_000;
            while (svc == null) {
                long left = end - SystemClock.uptimeMillis();
                if (left <= 0) {
                    binding = false;
                    throw new IllegalStateException("Layanan Shizuku tidak merespons");
                }
                lock.wait(left);
            }
            return svc;
        }
    }

    void unbind() {
        synchronized (lock) {
            try {
                Shizuku.unbindUserService(args, conn, true);
            } catch (Throwable ignored) {
            }
            svc = null;
            binding = false;
        }
    }
}
