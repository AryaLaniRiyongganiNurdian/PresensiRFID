package com.PresensiRFID.model;

/**
 * PBO Modul 8 — Class abstrak untuk identitas dosen dan mahasiswa
 * Kedua turunan memakai nama dan nomorIdentitas yang sama melalui constructor induk.
 * Getter menyediakan akses baca. Setiap turunan menentukan getPeran() sendiri.
 * Saat ringkas() memanggil getPeran(), objek Dosen menghasilkan peran dosen
 * dan MahasiswaAbsensi menghasilkan peran mahasiswa.
 */
public abstract class Pengguna implements java.io.Serializable {
    // PBO Modul 6 — Atribut privat dan getter warisan
    // "private final String nomorIdentitas" menyimpan NIM untuk objek MahasiswaAbsensi atau
    // NIP untuk objek Dosen. Constructor mengisi atribut bersama ini dan nama. Kemudian
    // "getNomorIdentitas()" serta "getNama()" memberi akses baca, misalnya saat servlet
    // mengambil identitas dari mhs untuk perintah INSERT.
    private final String nama;
    private final String nomorIdentitas;

    public Pengguna(String nama, String nomorIdentitas) {
        this.nama = nama;
        this.nomorIdentitas = nomorIdentitas;
    }

    public String getNama() {
        return nama;
    }

    public String getNomorIdentitas() {
        return nomorIdentitas;
    }

    // PBO Modul 8 — Method abstrak pada class induk
    // "public abstract String getPeran()" menetapkan nama method dan tipe hasil yang harus
    // disediakan turunan. Saat "ringkas()" memanggil getPeran(), Java memilih implementasi
    // sesuai objek sebenarnya. Dengan demikian catatan manual dapat menyebut Dosen atau
    // Mahasiswa meski pemanggil memegang referensi bertipe Pengguna.
    public abstract String getPeran();

    /** Ringkasan dasar yang dipakai turunan lewat super.ringkas() untuk catatan presensi manual. */
    public String ringkas() {
        return getPeran() + " " + nama + " (" + nomorIdentitas + ")";
    }
}
