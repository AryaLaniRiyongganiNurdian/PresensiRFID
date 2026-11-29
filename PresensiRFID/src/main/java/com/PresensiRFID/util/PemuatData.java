package com.PresensiRFID.util;

import java.sql.Connection;
import java.sql.SQLException;

// PBO Modul 9 — Thread pemuat satu tabel
// "extends Thread" membuat tiap objek PemuatData dapat dijadwalkan melalui start().
// Constructor menyimpan referensi ke objek "DataMemori.Tabel" yang diterimanya. Saat run()
// berjalan, "tabel.mentah(conn)" meminta isi tabel itu dengan koneksi worker, sehingga data
// tersedia dalam cache untuk permintaan dashboard.
public class PemuatData extends Thread {
    private final String namaTabel;
    private final DataMemori.Tabel tabel;
    private volatile Connection koneksi;

    public PemuatData(String namaTabel, DataMemori.Tabel tabel) {
        super("pemuat-" + namaTabel);
        this.namaTabel = namaTabel;
        this.tabel = tabel;
        setDaemon(true);   // tidak menahan server saat dimatikan
    }

    @Override
    public void run() {
        long mulai = System.currentTimeMillis();
        try (Connection conn = Db.getUntukWorker()) {
            koneksi = conn;
            if (isInterrupted()) {
                return;
            }
            tabel.mentah(conn);
        } catch (SQLException e) {
            if (!isInterrupted()) {
                System.out.println("Gagal memuat tabel " + namaTabel + ": " + e.getMessage());
            }
            return;
        } finally {
            // PBO Modul 3 — Pembersihan melalui finally
            // "koneksi = null" melepas referensi pada field milik worker ini setelah
            // percobaan memuat tabel, termasuk saat catch atau pemeriksaan interrupt
            // mengembalikan kontrol lebih awal. try-with-resources menutup objek Connection.
            // Dengan field dikosongkan, hentikan() hanya membatalkan koneksi yang masih
            // dirujuk worker.
            koneksi = null;
        }
        if (!isInterrupted()) {
            System.out.println("Tabel " + namaTabel + " dimuat ke memori dalam "
                    + (System.currentTimeMillis() - mulai) + " ms.");
        }
    }

    public void hentikan() throws SQLException {
        Connection conn = koneksi;
        if (conn != null) {
            // Putuskan koneksi streaming agar baca socket yang sedang menunggu bisa berhenti.
            conn.abort(Runnable::run);
        }
    }

}
