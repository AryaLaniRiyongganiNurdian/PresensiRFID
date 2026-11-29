package com.PresensiRFID.controller;

import com.PresensiRFID.model.MahasiswaAbsensi;
import com.PresensiRFID.model.NimTidakValidException;
import com.PresensiRFID.model.Pengguna;
import com.PresensiRFID.util.CatatanHarian;
import com.PresensiRFID.util.DataMemori;
import com.PresensiRFID.util.Db;
import com.PresensiRFID.util.TransaksiPresensi;
import com.PresensiRFID.util.TransaksiPresensi.Kunjungan;
import com.PresensiRFID.util.TransaksiPresensi.Ruangan;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;

/**
 * Formulir dosen di index.html mengirim POST /api/masuk atau POST /api/keluar.
 * Servlet memeriksa sesi, memilih prosesMasuk atau prosesKeluar, lalu mengirim
 * pesan JSON yang ditampilkan di web. Kedua jalur memakai satu transaksi per permintaan.
 */
@WebServlet(urlPatterns = {"/api/masuk", "/api/keluar"})
public class PresensiServlet extends HttpServlet {

    private static class InputException extends Exception {
        final int status;
        InputException(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    private record HasilPresensi(String pesan, String catatan) {}

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        Pengguna dosen = Auth.dosen(request);
        if (dosen == null) {
            JsonUtil.write(response, HttpServletResponse.SC_UNAUTHORIZED, JsonUtil.msg("error", "Silakan login terlebih dahulu."));
            return;
        }

        boolean masuk = "/api/masuk".equals(request.getServletPath());

        HasilPresensi hasil = null;
        try (Connection conn = Db.get()) {
            // Basis Data — Menyimpan satu tindakan dosen sebagai satu transaksi
            // "TransaksiPresensi.mulai(conn)" menonaktifkan commit otomatis pada koneksi
            // yang dipakai prosesMasuk atau prosesKeluar. Setelah seluruh langkah berhasil,
            // "conn.commit()" menyimpan hasilnya. Jika salah satu langkah melempar
            // InputException atau SQLException, "TransaksiPresensi.rollback(conn, e)"
            // membatalkan perubahan pada transaksi itu. Misalnya, konflik UID setelah upsert
            // membatalkan perubahan nama dan kelas yang baru dibuat.
            TransaksiPresensi.mulai(conn);
            try {
                HasilPresensi calon = masuk ? prosesMasuk(conn, request, dosen) : prosesKeluar(conn, request, dosen);
                conn.commit();
                hasil = calon;
                if (masuk) {
                    DataMemori.hapusIdentitasMahasiswa();
                }
            } catch (InputException | SQLException e) {
                TransaksiPresensi.rollback(conn, e);
                throw e;
            }
        } catch (InputException e) {
            JsonUtil.write(response, e.status, JsonUtil.msg("error", e.getMessage()));
            return;
        } catch (SQLException e) {
            log("Error presensi", e);
            if (hasil == null) {
                JsonUtil.write(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        JsonUtil.msg("error", "Hasil presensi belum dapat dikonfirmasi. Periksa dashboard."));
                return;
            }
        }
        CatatanHarian.UTAMA.tulisCatatan(CatatanHarian.sekarang(), hasil.catatan());
        JsonUtil.write(response, HttpServletResponse.SC_OK, JsonUtil.msg("success", hasil.pesan()));
    }

    private HasilPresensi prosesMasuk(Connection conn, HttpServletRequest request, Pengguna dosen)
            throws SQLException, InputException {
        // Asal data — Input Manual Presensi
        // Di dashboard dosen, tombol "Input Manual" pada Ruang 17 atau Lab Komputer membuka
        // jendela "Input Manual Presensi". Setelah dosen menekan "Simpan (Masuk Sekarang)",
        // "handleManualSubmit(event)" membaca Ruangan, NIM, Nama Mahasiswa, Kelas, dan UID
        // Kartu RFID (opsional).
        // Sebagai contoh, JavaScript membaca "$('manual-uid').value" lalu mengirimnya dengan
        // nama "uid" ke POST /api/masuk. Di sini, “request.getParameter("uid")” membaca
        // parameter itu dari permintaan yang sedang diproses. Demikian pula, "nim", "nama",
        // "kelas", dan "id_ruangan" berasal dari kolom masing-masing. Setiap nilai melewati
        // "bersih()" sebelum dipakai.
        String nim = bersih(request.getParameter("nim"));
        String nama = bersih(request.getParameter("nama"));
        String kelas = bersih(request.getParameter("kelas"));
        String idRuangan = bersih(request.getParameter("id_ruangan"));
        String uid = bersih(request.getParameter("uid"));

        if (nim.isEmpty() || nama.isEmpty() || kelas.isEmpty() || idRuangan.isEmpty()) {
            throw new InputException(400, "NIM, nama, kelas, dan ruangan wajib diisi.");
        }
        if (nim.length() > 20 || nama.length() > 100 || kelas.length() > 50) {
            throw new InputException(400, "Input terlalu panjang (NIM maks 20, nama maks 100, kelas maks 50 karakter).");
        }

        // PBO Modul 3 — Menangani exception saat NIM diperiksa
        // Di dalam "try", "MahasiswaAbsensi.validasiNim(nim)" memeriksa NIM dari Input
        // Manual Presensi. Misalnya, L12X gagal pada karakter keempat.
        // "catch (NimTidakValidException e)" menangkap kesalahan itu dan
        // "new InputException(400, e.getMessage())" membawa alasannya ke doPost(). Karena
        // proses berhenti sebelum objek mahasiswa dibuat, dosen dapat memperbaiki NIM
        // berdasarkan pesan dari server.
        try {
            MahasiswaAbsensi.validasiNim(nim);
        } catch (NimTidakValidException e) {
            throw new InputException(400, e.getMessage());
        }
        // PBO Modul 2 — Percabangan berdasarkan isian UID
        // "uid.isEmpty()" memeriksa nilai yang sudah dirapikan. Operator "?" memilih cabang
        // tiga parameter jika kolom kosong. Jika dosen mengisi UID, bagian setelah ":"
        // memilih cabang empat parameter.
        // PBO Modul 1 — Membuat objek dari Input Manual Presensi
        // "new MahasiswaAbsensi(nama, nim, kelas)" membuat satu objek dari tiga kolom
        // identitas. Bentuk "new MahasiswaAbsensi(nama, nim, kelas, uid)" juga membawa UID.
        // Variabel "mhs" merujuk objek hasil cabang yang dipilih. Misalnya, jika dosen
        // memasukkan Rani, L123, kelas A, dan a1b2c3d4, mhs merujuk objek untuk Rani.
        // Setelah constructor selesai, "mhs.sudahTerdaftar()" memeriksa apakah setter
        // menyimpan UID pada objek itu. Jika dosen mengisi UID yang gagal diperiksa, servlet
        // mengirim HTTP 400.
        MahasiswaAbsensi mhs = uid.isEmpty() ? new MahasiswaAbsensi(nama, nim, kelas)
                : new MahasiswaAbsensi(nama, nim, kelas, uid);
        if (!uid.isEmpty() && !mhs.sudahTerdaftar()) {
            throw new InputException(400, "Format UID kartu tidak valid.");
        }

        List<Ruangan> ruangan = TransaksiPresensi.daftarRuangan(conn);
        Ruangan tujuan = ruangan.stream().filter(r -> r.id().equalsIgnoreCase(idRuangan)).findFirst().orElse(null);
        if (tujuan == null) {
            throw new InputException(400, "Ruangan tidak valid.");
        }

        // Basis Data — Upsert identitas mahasiswa sebelum mencatat masuk
        // "INSERT INTO mahasiswa (nim, nama, kelas)" mengambil identitas dari objek "mhs"
        // melalui getter. Untuk NIM baru MySQL membuat baris. Jika NIM sudah ada,
        // "ON DUPLICATE KEY UPDATE" memperbarui nama dan kelas. Upsert juga mengunci baris
        // NIM ini sampai transaksi selesai. Setelah itu "posisi(conn, ruangan, nim)"
        // memeriksa semua ruangan. Jika NIM masih aktif, InputException memicu rollback sehingga
        // perubahan identitas sebelumnya ikut dibatalkan.
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO mahasiswa (nim, nama, kelas) VALUES (?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE nama = VALUES(nama), kelas = VALUES(kelas)")) {
            ps.setString(1, mhs.getNomorIdentitas());
            ps.setString(2, mhs.getNama());
            ps.setString(3, mhs.getKelas());
            ps.executeUpdate();
        }

        Kunjungan aktif = TransaksiPresensi.posisi(conn, ruangan, nim);
        if (aktif != null) {
            throw new InputException(409, "DITOLAK: " + nim + " masih berada di "
                    + aktif.ruangan().nama() + ". Keluarkan dulu.");
        }

        // PBO Modul 8 — Memakai kontrak Kartu pada objek mahasiswa
        // "mhs.sudahTerdaftar()" membaca status UID pada objek dari formulir. Jika bernilai
        // true, "mhs.getUidRfid()" memberi UID untuk UPDATE berdasarkan NIM. Jika kolom
        // kosong, servlet melewati UPDATE sehingga kartu yang sudah tersimpan tetap tertaut.
        // MySQL memeriksa keunikan UID saat UPDATE dijalankan. Konflik dengan pemilik lain
        // menghasilkan HTTP 409.
        if (mhs.sudahTerdaftar()) {   // method dari interface Kartu
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE mahasiswa SET uid_rfid = ? WHERE nim = ?")) {
                ps.setString(1, mhs.getUidRfid());
                ps.setString(2, mhs.getNomorIdentitas());
                ps.executeUpdate();
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new InputException(409, "Kartu ini sudah dipakai mahasiswa lain.");
            }
        }

        TransaksiPresensi.masuk(conn, tujuan, nim);
        // PBO Modul 8 — Polimorfisme pada catatan masuk manual
        // "Pengguna[] pihak = {dosen, mhs}" menyimpan dua referensi dengan tipe induk
        // Pengguna. Elemen pertama merujuk objek Dosen dari sesi login. Elemen kedua merujuk
        // MahasiswaAbsensi dari Input Manual Presensi. Pada setiap putaran, "p.ringkas()"
        // memilih method milik objek yang sedang dirujuk p. Hasil pertama memuat email dosen
        // dan hasil kedua memuat kelas mahasiswa. doPost menulis gabungan teks ini ke
        // CatatanHarian setelah commit.
        Pengguna[] pihak = {dosen, mhs};
        StringBuilder sb = new StringBuilder("INPUT MANUAL MASUK (" + tujuan.nama() + ")");
        for (Pengguna p : pihak) {
            sb.append(" | ").append(p.ringkas());
        }
        return new HasilPresensi("MASUK (" + tujuan.nama() + "): " + nama + " tercatat masuk.", sb.toString());
    }

    private HasilPresensi prosesKeluar(Connection conn, HttpServletRequest request, Pengguna dosen)
            throws SQLException, InputException {
        String nim = bersih(request.getParameter("nim"));
        if (nim.isEmpty()) {
            throw new InputException(400, "NIM wajib diisi.");
        }

        Kunjungan aktif = null;
        if (TransaksiPresensi.kunciMahasiswa(conn, nim) != null) {
            aktif = TransaksiPresensi.posisi(conn, TransaksiPresensi.daftarRuangan(conn), nim);
        }
        if (aktif == null) {
            throw new InputException(404, "Mahasiswa ini tidak sedang berada di ruangan manapun.");
        }

        TransaksiPresensi.pindahKeRiwayat(conn, aktif);
        String namaRuangan = aktif.ruangan().nama();
        return new HasilPresensi("KELUAR (" + namaRuangan + "): " + nim + " tercatat keluar.",
                "INPUT MANUAL KELUAR (" + namaRuangan + ") | " + dosen.ringkas() + " | NIM " + nim);
    }

    // PBO Modul 3 — Merapikan String dari permintaan
    // Parameter "s" adalah satu nilai yang dibaca dari permintaan. Jika parameter tidak
    // dikirim, "s == null" menghasilkan true sehingga method mengembalikan string kosong.
    // Untuk nilai yang tersedia, "s.trim()" membuang spasi di awal dan akhir. Misalnya,
    // "  L123  " menjadi "L123". Kolom UID berisi spasi saja menjadi kosong sehingga servlet
    // memilih constructor tiga parameter.
    private static String bersih(String s) {
        return s == null ? "" : s.trim();
    }
}
