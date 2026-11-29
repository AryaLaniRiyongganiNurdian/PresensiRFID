package com.PresensiRFID.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Operasi bersama untuk tap, formulir dosen, dan pembersih otomatis. */
public final class TransaksiPresensi {
    private TransaksiPresensi() {}

    public record Ruangan(String id, String nama, String tabel) {}
    public record Mahasiswa(String nim, String nama, String uid) {}
    public record Kunjungan(Ruangan ruangan, int idAktif) {}

    // Basis Data — Isolasi dan batas transaksi JDBC
    // "conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED)" membuat
    // pembacaan posisi dapat melihat hasil transaksi lain yang sudah selesai.
    // "conn.setAutoCommit(false)" meminta MySQL menunggu commit pemanggil. Dengan begitu,
    // pencatatan log dan penghapusan kunjungan aktif dapat disimpan atau dibatalkan bersama.
    public static void mulai(Connection conn) throws SQLException {
        conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        conn.setAutoCommit(false);
    }

    // Basis Data — Mengunci mahasiswa sebelum menentukan posisi
    // "WHERE nim = ? FOR UPDATE" meminta kunci untuk baris mahasiswa dengan NIM dari
    // pemanggil. Jika transaksi lain memegang kunci itu, permintaan menunggu pelepasannya.
    // Setelah mendapat giliran, tap reader atau keluar manual memeriksa posisi terbaru di
    // tabel aktif. Hal ini penting karena satu NIM dapat dipindai dari dua reader, sedangkan
    // aturan UNIQUE di tabel aktif hanya berlaku per ruangan.
    public static Mahasiswa kunciMahasiswa(Connection conn, String nim) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT nim, nama, uid_rfid FROM mahasiswa WHERE nim = ? FOR UPDATE")) {
            ps.setString(1, nim);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Mahasiswa(rs.getString(1), rs.getString(2), rs.getString(3)) : null;
            }
        }
    }

    public static List<Ruangan> daftarRuangan(Connection conn) throws SQLException {
        List<Ruangan> ruangan = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id_ruangan, nama_ruangan, tabel_aktif FROM ruangan")) {
            while (rs.next()) {
                String tabel = rs.getString(3);
                if (tabel == null || !tabel.matches("[A-Za-z0-9_]+")) {
                    throw new SQLException("Nama tabel aktif tidak valid.");
                }
                ruangan.add(new Ruangan(rs.getString(1), rs.getString(2), tabel));
            }
        }
        return ruangan;
    }

    // READ COMMITTED membaca posisi terbaru setelah transaksi sebelumnya melepas kunci NIM.
    public static Kunjungan posisi(Connection conn, List<Ruangan> ruangan, String nim) throws SQLException {
        for (Ruangan ruang : ruangan) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT id_aktif FROM " + ruang.tabel() + " WHERE nim = ?")) {
                ps.setString(1, nim);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new Kunjungan(ruang, rs.getInt(1));
                    }
                }
            }
        }
        return null;
    }

    // Basis Data Pertemuan 2 — INSERT saat mahasiswa masuk
    // "tujuan.tabel()" memberi nama tabel aktif dari objek Ruangan tujuan.
    // "ps.setString(1, nim)" memasukkan NIM sebagai nilai untuk kolom nim. Setelah
    // executeUpdate(), MySQL mengisi waktu_masuk dengan nilai bawaan tabel. Setelah commit,
    // dashboard ruangan dapat menampilkan kunjungan aktif tersebut.
    public static void masuk(Connection conn, Ruangan tujuan, String nim) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + tujuan.tabel() + " (nim) VALUES (?)")) {
            ps.setString(1, nim);
            ps.executeUpdate();
        }
    }

    // Basis Data Pertemuan 2 — INSERT dan DELETE saat mahasiswa keluar
    // Objek "kunjungan" membawa ruangan serta idAktif yang ditemukan saat memeriksa posisi.
    // "INSERT INTO log_presensi" mengambil NIM dan waktu masuk dari baris aktif yang dipilih
    // oleh "WHERE id_aktif = ?". Kemudian "DELETE FROM" menghapus baris dengan ID yang sama.
    // Jika jumlah baris yang disalin atau dihapus berbeda dari satu, method melempar
    // SQLException sehingga pemanggil dapat melakukan rollback.
    // Basis Data — Menghitung durasi kunjungan
    // "TIMEDIFF(CURRENT_TIMESTAMP, waktu_masuk)" menghitung selisih waktu saat keluar dan
    // waktu masuk yang tersimpan. Misalnya, masuk pukul 08.00 dan keluar pukul 09.15 pada
    // hari yang sama menghasilkan durasi 01:15:00 untuk log.
    public static void pindahKeRiwayat(Connection conn, Kunjungan kunjungan) throws SQLException {
        Ruangan ruang = kunjungan.ruangan();
        try (PreparedStatement salin = conn.prepareStatement(
                "INSERT INTO log_presensi (nim, id_ruangan, waktu_masuk, durasi_kunjungan) "
                        + "SELECT nim, ?, waktu_masuk, TIMEDIFF(CURRENT_TIMESTAMP, waktu_masuk) "
                        + "FROM " + ruang.tabel() + " WHERE id_aktif = ?");
             PreparedStatement hapus = conn.prepareStatement(
                     "DELETE FROM " + ruang.tabel() + " WHERE id_aktif = ?")) {
            salin.setString(1, ruang.id());
            salin.setInt(2, kunjungan.idAktif());
            hapus.setInt(1, kunjungan.idAktif());
            if (salin.executeUpdate() != 1 || hapus.executeUpdate() != 1) {
                throw new SQLException("Kunjungan aktif tidak dapat dipindahkan ke riwayat.");
            }
        }
    }

    public static void rollback(Connection conn, Exception penyebab) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            penyebab.addSuppressed(e);
        }
    }
}
