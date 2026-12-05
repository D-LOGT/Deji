# Kelas ini dimuat oleh proses Shizuku lewat nama kelas, jadi tidak boleh di-rename.
-keep class com.deji.app.ShellService { *; }
-keep class com.deji.app.IShell { *; }
-keep class com.deji.app.IShell$Stub { *; }
-keep class com.deji.app.IShell$Stub$Proxy { *; }
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.**
-dontwarn moe.shizuku.**
