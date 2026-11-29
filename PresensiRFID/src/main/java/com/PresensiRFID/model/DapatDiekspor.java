package com.PresensiRFID.model;

import java.util.StringJoiner;

// PBO Modul 8 — Kontrak satu baris CSV
// "String keBarisCsv()" menetapkan operasi yang bisa dipanggil penulis CSV untuk setiap
// peserta. Objek MahasiswaAbsensi memberi implementasinya dan memanggil "formatBaris" dengan
// empat nilai. Jika nama mengandung koma, formatter membungkus kolom dengan kutip agar nama
// tetap terbaca sebagai satu nilai saat diimpor kembali.
public interface DapatDiekspor {
    String keBarisCsv();

    /** Kolom berkoma, berkutip, atau berganti baris dibungkus kutip. Kutip di dalamnya digandakan. */
    static String formatBaris(String... kolom) {
        StringJoiner baris = new StringJoiner(",");
        for (String nilai : kolom) {
            if (nilai == null) {
                baris.add("");
            } else if (nilai.indexOf(',') >= 0 || nilai.indexOf('"') >= 0
                    || nilai.indexOf('\r') >= 0 || nilai.indexOf('\n') >= 0) {
                baris.add("\"" + nilai.replace("\"", "\"\"") + "\"");
            } else {
                baris.add(nilai);
            }
        }
        return baris.toString();
    }
}
