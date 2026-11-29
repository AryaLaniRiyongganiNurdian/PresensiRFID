package com.PresensiRFID.model;

/**
 * PresensiServlet membuat satu objek dari isian dosen. BerkasCsv membuat objek
 * yang sama dari kolom impor. Keduanya memakai getter untuk menyimpan data.
 * PBO Modul 8 — Kartu memberi akses ke UID, sedangkan DapatDiekspor
 * menyediakan record berisi NIM, nama, kelas, dan UID untuk penulis CSV.
 */
public class MahasiswaAbsensi extends Pengguna implements DapatDiekspor, Kartu {
    private final String kelas;
    private String uidRfid;

    // PBO Modul 1 — Constructor tiga parameter
    // "MahasiswaAbsensi(String nama, String nim, String kelas)" menerima tiga nilai awal.
    // Misalnya, untuk Rani, L123, kelas A, "this.kelas = kelas" menyalin A dari parameter di
    // kanan ke atribut objek di kiri. Dalam alur masuk manual, objek inilah yang kemudian
    // dirujuk "mhs" di PresensiServlet.
    // PBO Modul 6 — Constructor induk melalui super
    // Karena deklarasinya memuat "extends Pengguna", langkah pertama "super(nama, nim)"
    // menjalankan constructor Pengguna pada objek Rani. Pengguna menyimpan Rani di atribut
    // nama dan L123 di nomorIdentitas. Setelah itu barulah MahasiswaAbsensi mengisi kelas.
    public MahasiswaAbsensi(String nama, String nim, String kelas) {
        super(nama, nim);
        this.kelas = kelas;
    }

    // PBO Modul 1 — Constructor overloading dan this(...)
    // Kedua constructor bernama "MahasiswaAbsensi", dengan daftar parameter berbeda. Saat
    // dosen menyertakan UID, servlet memilih versi empat parameter ini.
    // "this(nama, nim, kelas)" menjalankan versi tiga parameter pada objek yang sama
    // sehingga kedua jalur berbagi cara mengisi identitas. Sesudahnya, "setUidRfid(uidRfid)"
    // meneruskan nilai UID ke setter milik objek tersebut.
    public MahasiswaAbsensi(String nama, String nim, String kelas, String uidRfid) {
        this(nama, nim, kelas);
        setUidRfid(uidRfid);
    }

    public String getKelas() {
        return kelas;
    }

    @Override
    public String getUidRfid() {
        return uidRfid;
    }

    // PBO Modul 6 — Enkapsulasi UID melalui setter
    // Atribut "private String uidRfid" menyimpan UID pada satu objek mahasiswa. Parameter
    // "uid" membawa nilai calon pengganti. Pertama, "uid != null" memastikan nilai tersedia,
    // lalu pola "[0-9A-Fa-f]{8,20}" meminta 8 sampai 20 karakter berupa angka atau huruf A
    // hingga F.
    // Jika cocok, "this.uidRfid = uid.toUpperCase()" menyimpan bentuk kapital. Misalnya
    // a1b2c3d4 menjadi A1B2C3D4. Untuk AB12, syarat panjang gagal sehingga atribut pada
    // objek baru tetap null. PresensiServlet membaca hasil itu melalui
    // "mhs.sudahTerdaftar()" dan mengirim HTTP 400 jika dosen tadi mengisi UID. Dalam impor
    // CSV, parser masih bisa meneruskan identitas dan mencatat alasan penolakan UID.
    public void setUidRfid(String uid) {
        if (uid != null && uid.matches("[0-9A-Fa-f]{8,20}")) {
            this.uidRfid = uid.toUpperCase();
        }
    }

    @Override
    public boolean sudahTerdaftar() {
        return uidRfid != null;
    }

    // PBO Modul 8 — Override pada objek MahasiswaAbsensi
    // "getPeran()" memberi teks Mahasiswa. Ketika "ringkas()" dijalankan untuk objek ini,
    // "super.ringkas()" menyusun peran, nama, dan NIM lalu method turunan menambahkan nilai
    // kelas. Karena itu, catatan masuk manual memuat kelas mahasiswa yang dipilih dosen.
    @Override
    public String getPeran() {
        return "Mahasiswa";
    }

    @Override
    public String ringkas() {
        return super.ringkas() + " kelas " + kelas;
    }

    // PBO Modul 8 — Implementasi DapatDiekspor
    // "keBarisCsv()" memberi satu record untuk objek mahasiswa saat BerkasCsv menulis
    // unduhan. "DapatDiekspor.formatBaris" menerima NIM dan nama melalui getter warisan,
    // lalu kelas dan UID dari objek yang sama. Urutan argumen ini sesuai dengan header
    // NIM,Nama,Kelas,UID.
    @Override
    public String keBarisCsv() {
        return DapatDiekspor.formatBaris(getNomorIdentitas(), getNama(), getKelas(), getUidRfid());
    }

    // PBO Modul 3 — Character, throw, dan throws pada validasi NIM
    // "throws NimTidakValidException" menyatakan galat yang dapat diteruskan kepada
    // pemanggil. Pemeriksaan panjang memastikan charAt(0) aman dibaca.
    // "Character.isLetter(nim.charAt(0))" meminta satu huruf di awal. Jika
    // "Character.isDigit(nim.charAt(i))" gagal untuk karakter berikutnya,
    // "throw new NimTidakValidException" menghentikan pemeriksaan dan membawa pesan beserta
    // posisi karakter.
    // PBO Modul 2 — Perulangan berindeks
    // "for (int i = 1; i < nim.length(); i++)" mulai dari karakter kedua karena karakter
    // pertama sudah diperiksa. Untuk L12X, indeks 3 mengarah ke X sehingga pesan menyebut
    // karakter keempat. Formulir menampilkan galat, sedangkan impor menandai record yang
    // gagal.
    public static void validasiNim(String nim) throws NimTidakValidException {
        if (nim == null || nim.length() < 2) {
            throw new NimTidakValidException("NIM terlalu pendek.");
        }
        if (nim.length() > 20) {
            throw new NimTidakValidException("NIM maksimal 20 karakter.");
        }
        if (!Character.isLetter(nim.charAt(0))) {
            throw new NimTidakValidException("NIM harus diawali huruf.");
        }
        for (int i = 1; i < nim.length(); i++) {
            if (!Character.isDigit(nim.charAt(i))) {
                throw new NimTidakValidException("NIM hanya boleh berisi angka setelah huruf pertama (karakter ke-" + (i + 1) + ").");
            }
        }
    }

    // PBO Modul 3 — Menyamarkan UID untuk catatan aktivitas
    // "Math.min(4, uid.length() / 2)" menentukan banyak karakter awal yang ditampilkan.
    // "bintang.append('*')" menyiapkan satu bintang untuk tiap karakter sisanya.
    // "new StringBuilder(uid)" membuat salinan, lalu "sb.replace" mengganti bagian akhirnya.
    // A1B2C3D4 menjadi A1B2**** untuk catatan, sementara nilai UID asli masih tersedia untuk
    // pencocokan.
    public static String maskingUid(String uid) {
        if (uid == null || uid.isEmpty()) {
            return "-";
        }
        int tampil = Math.min(4, uid.length() / 2);
        StringBuilder bintang = new StringBuilder();
        for (int i = tampil; i < uid.length(); i++) {
            bintang.append('*');
        }
        StringBuilder sb = new StringBuilder(uid);
        sb.replace(tampil, sb.length(), bintang.toString());
        return sb.toString();
    }

    // PBO Modul 3 — Memformat UID untuk pesan konflik impor
    // "new StringBuilder(uidRfid)" menyalin UID milik objek yang sedang diimpor.
    // "sb.insert(i, ':')" menyisipkan pemisah setelah setiap pasangan karakter. Langkah
    // "i += 3" memperhitungkan dua karakter dan satu pemisah. A1B2C3D4 ditampilkan sebagai
    // A1:B2:C3:D4 ketika impor melaporkan kartu yang telah dipakai.
    public String uidTerformat() {
        if (uidRfid == null) {
            return "-";
        }
        StringBuilder sb = new StringBuilder(uidRfid);
        for (int i = 2; i < sb.length(); i += 3) {
            sb.insert(i, ':');
        }
        return sb.toString();
    }
}
