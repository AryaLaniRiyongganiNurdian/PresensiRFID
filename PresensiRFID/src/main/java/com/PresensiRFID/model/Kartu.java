package com.PresensiRFID.model;

// PBO Modul 8 — Kontrak akses kartu
// "getUidRfid()" meminta nilai UID dan "sudahTerdaftar()" meminta jawaban boolean.
// MahasiswaAbsensi menyediakan kedua implementasi itu. Pada Input Manual Presensi, objek
// yang sudah mengandung UID valid memberikan true sehingga servlet mencoba UPDATE. MySQL
// kemudian memeriksa apakah UID itu telah dimiliki NIM lain.
public interface Kartu {
    String getUidRfid();

    boolean sudahTerdaftar();
}
