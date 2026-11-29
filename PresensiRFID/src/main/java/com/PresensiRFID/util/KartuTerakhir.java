package com.PresensiRFID.util;

import java.util.Iterator;
import java.util.LinkedList;

/**
 * AbsensiServlet menitipkan UID yang belum terdaftar di sini. KartuServlet mengambil
 * UID terbaru untuk formulir dosen. Daftar berada di memori selama aplikasi berjalan.
 */
public final class KartuTerakhir {
    private static final long MASA_MS = 60_000;
    private static final int MAKSIMAL = 10;

    private static class KartuBaru {
        final String uid;
        final long waktu;

        KartuBaru(String uid, long waktu) {
            this.uid = uid;
            this.waktu = waktu;
        }
    }

    private static final LinkedList<KartuBaru> DAFTAR = new LinkedList<>();

    private KartuTerakhir() {}

    // PBO Modul 4 — Menyimpan objek kartu pada LinkedList
    // "DAFTAR" menampung objek KartuBaru yang masing-masing berisi UID dan waktu tap. Ketika
    // reader menemukan kartu baru, "hapus(uid)" membersihkan entri lama untuk UID itu. Lalu
    // "DAFTAR.addLast" memasukkan tap terbaru di belakang. Jika jumlahnya melewati sepuluh,
    // "DAFTAR.removeFirst()" membuang entri paling awal.
    public static synchronized void simpan(String uid) {
        hapus(uid);
        DAFTAR.addLast(new KartuBaru(uid, System.currentTimeMillis()));
        if (DAFTAR.size() > MAKSIMAL) {
            DAFTAR.removeFirst();
        }
    }

    // PBO Modul 4 — Membaca dan menghapus dengan Iterator
    // "DAFTAR.iterator()" menjelajahi objek KartuBaru saat dosen meminta scan terakhir.
    // "it.remove()" membuang entri yang berumur lebih dari 60 detik. Setelah itu,
    // "DAFTAR.getLast().uid" memberi UID terbaru yang masih berlaku. Daftar kosong
    // menghasilkan null sehingga dashboard meminta dosen menempelkan kartu.
    // PBO Modul 9 — Sinkronisasi pada class
    // Ketiga method "static synchronized" memakai kunci class KartuTerakhir. Karena itu,
    // daftar tetap konsisten ketika reader mengirim tap saat dosen membaca atau menghapus
    // UID.
    public static synchronized String ambil() {
        long sekarang = System.currentTimeMillis();
        Iterator<KartuBaru> it = DAFTAR.iterator();
        while (it.hasNext()) {
            if (sekarang - it.next().waktu > MASA_MS) {
                it.remove();
            }
        }
        return DAFTAR.isEmpty() ? null : DAFTAR.getLast().uid;
    }

    // KartuServlet menghapus kartu dari daftar setelah penautan berhasil.
    public static synchronized void hapus(String uid) {
        Iterator<KartuBaru> it = DAFTAR.iterator();
        while (it.hasNext()) {
            if (it.next().uid.equals(uid)) {
                it.remove();
            }
        }
    }
}
