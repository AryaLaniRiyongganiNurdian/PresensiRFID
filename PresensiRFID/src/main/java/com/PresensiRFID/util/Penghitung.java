package com.PresensiRFID.util;

// PBO Modul 1 — Class dan constructor default implisit
// "public class Penghitung" mendefinisikan objek yang menyimpan jumlah tap. Karena class ini
// tidak mendeklarasikan constructor, Java menyediakan constructor tanpa parameter yang
// dipakai oleh "new Penghitung()" di AbsensiServlet.
// PBO Modul 2 — Nilai primitif milik objek
// "private int nilai = 0" menyimpan angka pada objek penghitung. Referensi TOTAL_TAP di
// servlet menunjuk objek ini sepanjang umur class pada deployment.
public class Penghitung {
    private int nilai = 0;

    // PBO Modul 9 — Sinkronisasi pada objek TOTAL_TAP
    // "nilai++" membaca angka, menambah satu, lalu menyimpan hasilnya. Dua request yang
    // datang bersamaan harus mendapat giliran agar kedua kenaikan tercatat. "synchronized"
    // pada tambah() dan getNilai() memakai kunci objek Penghitung yang sama. Dashboard dan
    // endpoint status membaca hasil lewat "getNilai()".
    public synchronized void tambah() {
        nilai++;
    }

    public synchronized int getNilai() {
        return nilai;
    }
}
