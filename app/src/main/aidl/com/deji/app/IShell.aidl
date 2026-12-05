package com.deji.app;

interface IShell {
    // Nomor 16777114 dicadangkan Shizuku untuk metode destroy.
    void destroy() = 16777114;
    String exec(String script) = 1;
}
