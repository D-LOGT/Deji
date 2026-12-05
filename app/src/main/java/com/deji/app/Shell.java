package com.deji.app;

/** Menjalankan skrip shell dengan hak istimewa (Shizuku atau root). */
interface Shell {
    String run(String script) throws Exception;
}
