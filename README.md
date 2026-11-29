<p align="center">
  <img width="360" height="339" alt="pngwing com" src="https://github.com/user-attachments/assets/124c3323-5f17-43e6-b871-f986033feba4">
</p>

<h1 align="center">KitaHadir</h1>

<p align="center">
  <strong>KitaHadir</strong> is a web-based application that utilizes RFID
  (Radio Frequency Identification) technology to support digital identification
  and attendance management. It aims to simplify data recording, improve
  efficiency, and provide a more convenient attendance management experience.
</p>

## Alur Kerja Aplikasi

**Login dosen.** Dosen mengisi formulir yang mengirim `POST /api/login`. Jika email dan kata sandi cocok dengan data MySQL, `LoginServlet.doPost()` membuat objek `Dosen` dan menyimpannya di sesi. Dashboard memeriksa sesi dengan `GET /api/me`. [LoginServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/LoginServlet.java)

```mermaid
flowchart TD
    form["Dosen mengirim email dan kata sandi"] --> login["POST /api/login"]
    login --> cocok{"Akun cocok di MySQL?"}
    cocok -->|Ya| sesi["Simpan objek Dosen di sesi"]
    sesi --> dashboard["Buka dashboard"]
    cocok -->|Tidak| gagal["Tampilkan pesan login gagal"]
```

**Tap RFID.** Kedua sensor mengirim UID dan ID ruangan sebagai formulir ke `POST /proses_rfid`. `AbsensiServlet` mencari NIM melalui UID, mengunci baris mahasiswa, memeriksa tautan kartu, lalu membaca posisi aktif. Reader menerima pesan teks setelah transaksi berhasil. [AbsensiServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/AbsensiServlet.java) · [TransaksiPresensi](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java)

```mermaid
flowchart TD
    tap(["Reader mengirim POST dengan UID dan ID ruangan"]) --> kartu{"UID ada di mahasiswa?"}
    kartu -->|Tidak| belum["Simpan UID sementara untuk ditautkan dosen"]
    kartu -->|Ya| kunci["Kunci NIM dan verifikasi ulang UID"]
    kunci --> ruang{"ID ruangan dikenal?"}
    ruang -->|Tidak| tolak["Kirim pesan ruangan tidak valid"]
    ruang -->|Ya| posisi{"Di mana NIM tercatat aktif?"}
    posisi -->|Belum aktif| masuk["Masuk · Tambah NIM ke tabel aktif tujuan"]
    posisi -->|Ruangan yang sama| keluar["Keluar · Salin ke log_presensi lalu hapus baris aktif"]
    posisi -->|Ruangan lain| tetap["Tolak tap · Beri tahu ruangan yang masih ditempati"]
```

**Presensi manual.** Dosen membuka **Input Manual** di ruangan tujuan, lalu mengisi NIM, nama, kelas, dan UID opsional. Formulir dapat mengambil identitas NIM yang dikenal lewat `GET /api/tabel?jenis=mahasiswa&nim=...`. `POST /api/masuk` diteruskan ke `PresensiServlet.prosesMasuk()` untuk validasi, penyimpanan mahasiswa, dan pencatatan masuk. UID kosong mempertahankan kartu yang sudah tertaut. Jika mahasiswa masih aktif di ruangan mana pun, formulir menerima HTTP 409. Tombol **Keluar** mengirim NIM ke `POST /api/keluar`. `prosesKeluar()` memindahkan kunjungan aktif ke riwayat. Dashboard menampilkan pesan hasil dan mengambil data terbaru. [Formulir dashboard](PresensiRFID/src/main/webapp/index.html) · [PresensiServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java)

```mermaid
flowchart TD
    ruang["Buka Ruang 17 atau Lab Komputer"] --> aksi{"Tindakan dosen?"}
    aksi -->|Input Manual| form["Isi Input Manual Presensi lalu tekan Simpan"]
    form --> masuk["POST /api/masuk"]
    masuk --> cek{"Identitas dan ruangan valid, NIM bebas, UID dapat dipakai?"}
    cek -->|Ya| simpan["Simpan identitas dan kunjungan aktif dalam satu transaksi"]
    cek -->|Tidak| batal["Batalkan transaksi dan tampilkan alasan"]
    aksi -->|Keluar| keluar["POST /api/keluar dengan NIM terpilih"]
    keluar --> aktif{"Ada kunjungan aktif?"}
    aktif -->|Ya| log["Salin ke riwayat lalu hapus kunjungan aktif"]
    aktif -->|Tidak| kosong["Tampilkan pesan mahasiswa sedang tidak aktif"]
    simpan --> muat["Perbarui dashboard"]
    log --> muat
```

**Penautan kartu.** Dosen menempelkan kartu baru, lalu memilih **Tautkan kartu** pada baris mahasiswa. `GET /api/kartu` mengambil UID terbaru dari `KartuTerakhir` dan membuang entri yang berumur lebih dari 60 detik. `POST /api/kartu` mengirim NIM dan UID ke `KartuServlet.doPost()` untuk memperbarui mahasiswa. Jika UID sudah dipakai mahasiswa lain, dashboard menerima HTTP 409. [KartuServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/KartuServlet.java) · [KartuTerakhir](PresensiRFID/src/main/java/com/PresensiRFID/util/KartuTerakhir.java)

```mermaid
flowchart TD
    tap["Tap kartu baru pada reader"] --> simpan["Simpan UID dan waktu tap sementara"]
    simpan --> pilih["Klik Tautkan kartu pada baris mahasiswa"]
    pilih --> cek{"GET /api/kartu menemukan UID dalam 60 detik?"}
    cek -->|Tidak| ulang["Minta dosen tap kartu lagi"]
    cek -->|Ya| kirim["POST /api/kartu dengan NIM dan UID"]
    kirim --> hasil{"UID sudah dipakai NIM lain?"}
    hasil -->|Ya| konflik["Tampilkan konflik kartu"]
    hasil -->|Tidak, pembaruan berhasil| selesai["Hapus scan sementara dan segarkan data mahasiswa"]
```

**Impor CSV.** Di tab **Mahasiswa**, dosen memilih berkas UTF-8 hingga 2 MB dan menekan **Impor CSV**. Browser mengirim `POST /api/impor` sebagai `multipart/form-data` dengan bagian bernama `csv`. `BerkasCsv.bacaMahasiswa()` membaca header `NIM,Nama,Kelas,UID`, dengan kolom UID opsional. Contoh nama berkoma dan berkutip adalah `L123,"Nur, ""Nuri""",A,`. `BerkasServlet.impor()` menyimpan identitas yang valid melalui transaksi MySQL. UID kosong mempertahankan kartu lama. Jika format UID salah atau UID dimiliki NIM lain, identitas tetap dapat tersimpan dan alasan penolakan ditampilkan. Ringkasan memuat jumlah record data yang terbaca, jumlah mahasiswa tersimpan, dan alasan penolakan. Setelah commit, server menghapus cache Mahasiswa dan Riwayat agar kunjungan lama menampilkan nama terkini. Dashboard memuat ulang data. [BerkasCsv](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java) · [BerkasServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java)

Untuk NIM yang berulang, impor memproses record sesuai urutan berkas dan menghitung satu mahasiswa tersimpan per NIM. Nilai nama dan kelas dari record valid terakhir menjadi data terkini.

```mermaid
flowchart TD
    pilih["Pilih file di tab Mahasiswa lalu tekan Impor CSV"] --> baca["POST /api/impor membaca unggahan UTF-8"]
    baca --> format{"Ukuran, encoding, dan header dapat diterima?"}
    format -->|Tidak| gagal["Tampilkan alasan kegagalan unggahan"]
    format -->|Ya| record["Periksa identitas dan UID setiap record"]
    record --> tulis["Simpan identitas yang valid dan coba tautkan UID yang valid"]
    tulis --> hasil{"Transaksi berhasil?"}
    hasil -->|Ya| ringkas["Tampilkan jumlah terbaca, tersimpan, dan alasan penolakan"]
    hasil -->|Galat SQL fatal| batal["Rollback lalu laporkan kegagalan"]
```

**Unduh CSV.** Di tampilan ruangan, dosen menekan **Unduh CSV**. `GET /api/ekspor?ruangan=17` atau `?ruangan=LAB` meminta `BerkasServlet.ekspor()` memeriksa ruangan dan mengambil semua mahasiswa yang sedang aktif di sana. `BerkasCsv.tulis()` mengirim lampiran UTF-8 bernama `data_hadir_<id_ruangan>.csv`. Ruangan kosong menghasilkan satu baris header. [BerkasServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java) · [BerkasCsv](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java)

```mermaid
flowchart TD
    klik["Klik Unduh CSV di ruangan"] --> cari["GET /api/ekspor mencari tabel aktif ruangan"]
    cari --> valid{"Ruangan ditemukan?"}
    valid -->|Tidak| gagal["Laporkan kesalahan ruangan"]
    valid -->|Ya| data["Ambil peserta aktif dan urutkan berdasarkan NIM"]
    data --> isi{"Ada peserta?"}
    isi -->|Ya| csv["Unduh header dan record peserta"]
    isi -->|Tidak| kosong["Unduh CSV berisi header saja"]
```

Impor dan ekspor mengembalikan HTTP 401 jika sesi dosen tidak ada. [BerkasServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java)

**Pencarian dan riwayat.** Pada tabel Mahasiswa atau Riwayat, pencarian mengirim `GET /api/tabel` dengan `jenis`, `cari`, dan `kolom`. `TabelServlet` mencari dan mengurutkan data lalu mengembalikan halaman berisi maksimal 20 baris. Tab Riwayat memakai `jenis=log` untuk melihat kunjungan selesai dari MySQL. Dashboard memakai `GET /api/data` setiap tiga detik untuk memperbarui status ruangan. [TabelServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/TabelServlet.java) · [DataServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/DataServlet.java)

```mermaid
flowchart TD
    tab["Pilih tabel Mahasiswa atau Riwayat"] --> input["Pilih kolom dan isi kata pencarian"]
    input --> tabel["GET /api/tabel membaca data sesuai jenis tabel"]
    tabel --> cari["Cari dan urutkan sesuai pilihan dosen"]
    cari --> halaman["Tampilkan halaman hasil hingga 20 baris"]
    timer["Pembaruan dashboard setiap tiga detik"] --> data["GET /api/data"]
    data --> ruang["Perbarui status ruangan dan daftar aktif"]
```

**Catatan server.** `GET /api/status` melaporkan jumlah tap dan kondisi pembersih. `GET /api/catatan` membaca hingga 50 baris terakhir dari `catatan_presensi.txt` di folder kerja Tomcat. Pesan multiline diratakan saat ditulis agar satu kejadian tetap satu baris. [AwalServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/AwalServlet.java) · [BerkasServlet](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java) · [CatatanHarian](PresensiRFID/src/main/java/com/PresensiRFID/util/CatatanHarian.java)

```mermaid
flowchart TD
    aksi["Permintaan dengan sesi dosen"] --> jenis{"Informasi yang diminta?"}
    jenis -->|GET /api/status| status["Baca total tap dan status thread pembersih"]
    jenis -->|GET /api/catatan| file["Baca catatan_presensi.txt per baris"]
    file --> pilih["Ambil hingga 50 kejadian terakhir"]
    pilih --> hasil["Kirim data catatan"]
    status --> hasilStatus["Kirim data status"]
```

Folder [BenchmarkDAA](BenchmarkDAA/) berisi program terpisah untuk membandingkan kinerja algoritma pengurutan dan pencarian.

## Penerapan Materi PBO

Untuk presentasi, pilih konsep pada tabel, lalu klik rujukan untuk menyorot baris implementasinya. Setiap rujukan memiliki penjelasan dengan judul yang sama pada kolom **Kegunaan di aplikasi**. Komentar di dekat kode menjelaskan asal data, objek yang terlibat, dan hasilnya. Materi mencakup Modul 1–6, 8, dan 9.

| Modul | Konsep | Lokasi kode | Kegunaan di aplikasi |
| --- | --- | --- | --- |
| 1 | Class, objek, constructor default implisit | [Penghitung.java · Class penghitung (baris 10–11)](PresensiRFID/src/main/java/com/PresensiRFID/util/Penghitung.java#L10-L11)<br><br>[AbsensiServlet.java · Objek milik servlet (baris 40)](PresensiRFID/src/main/java/com/PresensiRFID/controller/AbsensiServlet.java#L40)<br><br>[AbsensiServlet.java · Pemakaian objek (baris 67–75)](PresensiRFID/src/main/java/com/PresensiRFID/controller/AbsensiServlet.java#L67-L75) | **Class penghitung.** `Penghitung` menyimpan total tap di atribut `nilai`, yang dimulai dari nol. Java menyediakan constructor tanpa parameter karena class ini tidak mendeklarasikan constructor.<br><br>**Objek milik servlet.** `new Penghitung()` membuat objek yang dirujuk `TOTAL_TAP`. Kedua reader memakai objek yang sama selama aplikasi berjalan.<br><br>**Pemakaian objek.** Setelah UID dan ID ruangan terisi, servlet memanggil `TOTAL_TAP.tambah()`. Angka ini menghitung permintaan tap, termasuk kartu yang kemudian ditolak. |
| 1 | Constructor berparameter, overloading, `this(...)` | [index.html · Input Manual Presensi (baris 713–751)](PresensiRFID/src/main/webapp/index.html#L713-L751)<br><br>[index.html · Pengiriman isian (baris 1289–1298)](PresensiRFID/src/main/webapp/index.html#L1289-L1298)<br><br>[PresensiServlet.java · Parameter di server (baris 104–108)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L104-L108)<br><br>[PresensiServlet.java · Pemilihan constructor (baris 141–145)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L141-L145)<br><br>[MahasiswaAbsensi.java · Tiga parameter (baris 22–25)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L22-L25)<br><br>[MahasiswaAbsensi.java · Empat parameter (baris 33–36)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L33-L36) | **Input Manual Presensi.** Di Ruang 17 atau Lab Komputer, tombol **Input Manual** membuka formulir ini. Dosen mengisi identitas dan UID opsional lalu menekan **Simpan (Masuk Sekarang)**.<br><br>**Pengiriman isian.** `handleManualSubmit` membaca kelima kolom. Nilai `manual-uid` dikirim sebagai parameter `uid` ke `POST /api/masuk`.<br><br>**Parameter di server.** `prosesMasuk` membaca NIM, nama, kelas, ruangan, dan UID dari permintaan. Nilai yang sudah dirapikan dipakai untuk membentuk objek.<br><br>**Pemilihan constructor.** UID kosong memilih `new MahasiswaAbsensi(nama, nim, kelas)`. Jika UID diisi, servlet memilih versi empat parameter. Variabel `mhs` merujuk objek hasil pilihan tersebut.<br><br>**Tiga parameter.** Constructor mengirim nama dan NIM ke `Pengguna`, lalu menyimpan kelas pada objek mahasiswa yang sedang dibuat.<br><br>**Empat parameter.** `this(nama, nim, kelas)` menjalankan constructor tiga parameter pada objek yang sama. Setelah identitas terisi, `setUidRfid(uidRfid)` memeriksa dan menyimpan UID. |
| 2 | Primitif, referensi, percabangan, perulangan | [BerkasCsv.java · Memproses record impor (baris 72–97)](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java#L72-L97) | **Memproses record impor.** Saat dosen mengimpor CSV dari tab Mahasiswa, `int terbaca` menghitung record data. Referensi `record` menunjuk satu hasil baca. Perulangan `while` mengambil record berikutnya, sedangkan `if` membedakan baris kosong, header, dan data yang perlu diperiksa. |
| 3 | `Character`, `String`, `StringBuilder`, exception, `throw`, `throws`, `try-catch`, `finally` | [PresensiServlet.java · Merapikan masukan (baris 235–237)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L235-L237)<br><br>[MahasiswaAbsensi.java · Validasi dan throw (baris 104–119)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L104-L119)<br><br>[PresensiServlet.java · Menangkap galat (baris 124–128)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L124-L128)<br><br>[MahasiswaAbsensi.java · Menyamarkan UID (baris 127–139)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L127-L139)<br><br>[MahasiswaAbsensi.java · Memformat UID (baris 146–155)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L146-L155)<br><br>[PemuatData.java · Membersihkan referensi (baris 26–45)](PresensiRFID/src/main/java/com/PresensiRFID/util/PemuatData.java#L26-L45) | **Merapikan masukan.** `bersih()` mengubah parameter yang tidak dikirim menjadi string kosong. Untuk string yang tersedia, `trim()` membuang spasi di tepi sebelum validasi.<br><br>**Validasi dan throw.** `validasiNim` menyatakan `throws NimTidakValidException`, memeriksa panjang 2–20, meminta huruf pertama lalu angka pada posisi berikutnya. Untuk L12X, `throw` mengirim alasan kegagalan pada karakter keempat.<br><br>**Menangkap galat.** Saat dosen menyimpan Input Manual Presensi, `catch` mengubah exception NIM menjadi galat HTTP 400. Pesan pemeriksaan dapat ditampilkan sebelum objek dibuat atau disimpan.<br><br>**Menyamarkan UID.** `StringBuilder.replace` mengganti bagian akhir salinan UID dengan bintang. Contohnya A1B2C3D4 menjadi A1B2**** dalam catatan aktivitas.<br><br>**Memformat UID.** `StringBuilder.insert` menambahkan pemisah tiap dua karakter. Impor dapat menampilkan A1:B2:C3:D4 ketika melaporkan konflik kartu.<br><br>**Membersihkan referensi.** Koneksi pemuat ditutup oleh try-with-resources. Blok `finally` mengosongkan field `koneksi` milik worker setelah pembacaan selesai, gagal, atau berhenti lebih awal. |
| 4 | Array objek tetap, `ArrayList`, `LinkedList`, `Iterator`, dan operasi koleksi | [AwalServlet.java · Array pemuat (baris 37–49)](PresensiRFID/src/main/java/com/PresensiRFID/controller/AwalServlet.java#L37-L49)<br><br>[BerkasCsv.java · ArrayList hasil impor (baris 72–97)](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java#L72-L97)<br><br>[KartuTerakhir.java · Menambah dan membatasi daftar (baris 24–38)](PresensiRFID/src/main/java/com/PresensiRFID/util/KartuTerakhir.java#L24-L38)<br><br>[KartuTerakhir.java · Membaca dan menghapus (baris 50–69)](PresensiRFID/src/main/java/com/PresensiRFID/util/KartuTerakhir.java#L50-L69) | **Array pemuat.** Saat Tomcat memuat aplikasi, array berisi tiga referensi PemuatData untuk mahasiswa, dosen, dan riwayat. Servlet mengunjungi tiap elemen untuk memulai pemuatan.<br><br>**ArrayList hasil impor.** Satu daftar menampung objek mahasiswa dan satu lagi menampung alasan penolakan. Identitas valid dengan UID salah dapat diteruskan sambil mencatat masalah UID pada daftar kedua.<br><br>**Menambah dan membatasi daftar.** `LinkedList` menyimpan UID beserta waktu tap. Scan ulang mengganti entri sebelumnya, dan entri tertua dibuang ketika daftar melebihi sepuluh.<br><br>**Membaca dan menghapus.** Iterator membuang scan berumur lebih dari 60 detik sebelum UID terbaru diambil. Setelah penautan berhasil, daftar ditelusuri lagi untuk menghapus UID yang sudah dipakai. |
| 5 | I/O, CSV UTF-8, try-with-resources, persistensi file | [BerkasCsv.java · Membaca unggahan (baris 75–97)](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java#L75-L97)<br><br>[BerkasCsv.java · Menulis unduhan (baris 44–53)](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java#L44-L53)<br><br>[CatatanHarian.java · Menyimpan kejadian (baris 22–41)](PresensiRFID/src/main/java/com/PresensiRFID/util/CatatanHarian.java#L22-L41)<br><br>[CatatanHarian.java · Membaca catatan (baris 48–62)](PresensiRFID/src/main/java/com/PresensiRFID/util/CatatanHarian.java#L48-L62) | **Membaca unggahan.** Pembaca UTF-8 mengambil record dari aliran unggahan. try-with-resources menutup pembaca setelah selesai maupun saat terjadi galat.<br><br>**Menulis unduhan.** Writer UTF-8 menulis header, lalu satu record per peserta aktif. Jika ruangan kosong, dosen tetap menerima berkas berheader.<br><br>**Menyimpan kejadian.** `FileWriter(namaFile, true)` menambahkan kejadian bertanggal ke catatan_presensi.txt. Pindah baris dalam pesan diratakan agar satu kejadian menempati satu baris.<br><br>**Membaca catatan.** Pembaca menelusuri file dan menyimpan paling banyak jumlah baris yang diminta. Endpoint catatan meminta 50 baris terbaru. |
| 6 | Atribut privat, getter, setter, pewarisan, `super` | [Pengguna.java · Atribut privat dan getter (baris 10–30)](PresensiRFID/src/main/java/com/PresensiRFID/model/Pengguna.java#L10-L30)<br><br>[MahasiswaAbsensi.java · Pewarisan identitas (baris 9–24)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L9-L24)<br><br>[MahasiswaAbsensi.java · Getter dan setter UID (baris 42–66)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L42-L66) | **Atribut privat dan getter.** Nama dan nomor identitas diisi oleh constructor induk. Servlet kemudian dapat membaca nama dan NIM mahasiswa melalui getter saat menyiapkan perintah SQL.<br><br>**Pewarisan identitas.** `extends Pengguna` memberi mahasiswa perilaku bersama dengan dosen. `super(nama, nim)` mengisi identitas pada objek mahasiswa, lalu constructor menyimpan kelas.<br><br>**Getter dan setter UID.** `setUidRfid` menyimpan UID heksadesimal 8–20 karakter dalam bentuk kapital. Getter memberi akses ke hasilnya, dan `sudahTerdaftar()` memeriksa apakah objek memiliki UID. |
| 8 | Class dan method abstrak, overriding, polimorfisme | [Pengguna.java · Kontrak abstrak (baris 37–42)](PresensiRFID/src/main/java/com/PresensiRFID/model/Pengguna.java#L37-L42)<br><br>[Dosen.java · Override dosen (baris 28–36)](PresensiRFID/src/main/java/com/PresensiRFID/model/Dosen.java#L28-L36)<br><br>[MahasiswaAbsensi.java · Override mahasiswa (baris 72–80)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L72-L80)<br><br>[PresensiServlet.java · Polimorfisme pada catatan (baris 200–205)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L200-L205) | **Kontrak abstrak.** Class induk menetapkan `getPeran()`. Ketika `ringkas()` memanggilnya, hasil peran berasal dari objek turunan yang sedang digunakan.<br><br>**Override dosen.** Objek dosen dari sesi login menghasilkan peran Dosen dan menambahkan email ke ringkasan yang sudah memuat nama dan NIP.<br><br>**Override mahasiswa.** Objek mahasiswa dari formulir menghasilkan peran Mahasiswa dan menambahkan kelas ke ringkasan nama dan NIM.<br><br>**Polimorfisme pada catatan.** Array `Pengguna[]` berisi dosen dan mahasiswa. Panggilan `p.ringkas()` menjalankan override masing-masing saat menyusun catatan masuk manual. |
| 8 | Interface `Kartu` dan `DapatDiekspor` | [Kartu.java · Kontrak kartu (baris 8–12)](PresensiRFID/src/main/java/com/PresensiRFID/model/Kartu.java#L8-L12)<br><br>[MahasiswaAbsensi.java · Implementasi kartu (baris 42–66)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L42-L66)<br><br>[PresensiServlet.java · Pemakaian saat masuk (baris 181–190)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L181-L190)<br><br>[DapatDiekspor.java · Kontrak ekspor (baris 10–26)](PresensiRFID/src/main/java/com/PresensiRFID/model/DapatDiekspor.java#L10-L26)<br><br>[MahasiswaAbsensi.java · Implementasi ekspor (baris 87–90)](PresensiRFID/src/main/java/com/PresensiRFID/model/MahasiswaAbsensi.java#L87-L90)<br><br>[BerkasCsv.java · Pemanggil interface (baris 44–53)](PresensiRFID/src/main/java/com/PresensiRFID/util/BerkasCsv.java#L44-L53) | **Kontrak kartu.** Dua method interface menetapkan cara membaca UID dan memeriksa keberadaannya pada objek.<br><br>**Implementasi kartu.** Getter mengembalikan UID milik mahasiswa tersebut. `sudahTerdaftar()` bernilai true ketika setter telah menyimpan UID berformat valid.<br><br>**Pemakaian saat masuk.** Servlet memeriksa UID pada objek sebelum menjalankan UPDATE. UID kosong melewati pembaruan, sedangkan konflik pemilik di MySQL menghasilkan HTTP 409.<br><br>**Kontrak ekspor.** Interface menyediakan operasi satu baris CSV dan formatter yang menangani nilai kosong, koma, kutip, serta pindah baris di dalam kolom.<br><br>**Implementasi ekspor.** `keBarisCsv()` meneruskan NIM, nama, kelas, serta UID milik mahasiswa ke formatter sesuai urutan header.<br><br>**Pemanggil interface.** Pada Unduh CSV, tiap `peserta` diakses sebagai DapatDiekspor. Writer memanggil implementasi `keBarisCsv()` dari objek yang sedang ditulis. |
| 9 | `Thread`, `start()`, `join()`, `Runnable`, `sleep()`, `interrupt()` | [AwalServlet.java · Memulai thread (baris 37–54)](PresensiRFID/src/main/java/com/PresensiRFID/controller/AwalServlet.java#L37-L54)<br><br>[PemuatData.java · Thread pemuat (baris 11–32)](PresensiRFID/src/main/java/com/PresensiRFID/util/PemuatData.java#L11-L32)<br><br>[PembersihPresensi.java · Runnable berkala (baris 14–36)](PresensiRFID/src/main/java/com/PresensiRFID/util/PembersihPresensi.java#L14-L36)<br><br>[AwalServlet.java · Menghentikan dan menunggu (baris 58–98)](PresensiRFID/src/main/java/com/PresensiRFID/controller/AwalServlet.java#L58-L98) | **Memulai thread.** `start()` menjadwalkan tiga pemuat cache dan satu thread yang menjalankan tugas pembersih saat aplikasi dimuat.<br><br>**Thread pemuat.** Setiap objek mewarisi Thread dan memegang satu tabel DataMemori. Method run membuka koneksi khusus untuk memuat isi tabel itu.<br><br>**Runnable berkala.** Thread menunggu sepuluh menit dengan `sleep` sebelum memeriksa kunjungan lebih dari dua belas jam. Interupsi saat menunggu mengakhiri tugas.<br><br>**Menghentikan dan menunggu.** Saat Tomcat melepas aplikasi, servlet mengirim interrupt, membatalkan koneksi pemuat aktif, lalu menggunakan join dengan sisa tenggat bersama 15 detik. |
| 9 | `synchronized` | [Penghitung.java · Pembacaan dan penambahan serentak (baris 18–24)](PresensiRFID/src/main/java/com/PresensiRFID/util/Penghitung.java#L18-L24) | **Pembacaan dan penambahan serentak.** Kedua method synchronized mengunci objek TOTAL_TAP yang sama. Dengan demikian dua reader dapat menambah total tanpa kehilangan satu kenaikan, dan dashboard membaca nilai melalui getter. |

## Penerapan Materi Basis Data

| Pertemuan atau topik | Konsep | Lokasi kode | Kegunaan di aplikasi |
| --- | --- | --- | --- |
| Pertemuan 2 | DDL dan data awal | [Query.sql · Menyiapkan skema (baris 3–13)](DataBase/Query.sql#L3-L13)<br><br>[Query.sql · Membuat tabel ruangan (baris 34–38)](DataBase/Query.sql#L34-L38)<br><br>[Query.sql · Mengisi ruangan awal (baris 44–46)](DataBase/Query.sql#L44-L46) | **Menyiapkan skema.** Skrip memilih db_absensi, lalu menghapus keenam tabel lama ketika skema dibangun ulang. Pemeriksaan foreign key diaktifkan kembali sebelum tabel dibuat.<br><br>**Membuat tabel ruangan.** CREATE TABLE menentukan ID, nama tampilan, serta nama tabel aktif setiap ruangan. Aplikasi membaca pemetaan ini saat memproses tap dan ekspor.<br><br>**Mengisi ruangan awal.** INSERT memasangkan 17 dengan presensi_aktif_17 dan LAB dengan presensi_aktif_lab. Pemetaan itu menghubungkan pilihan dashboard atau reader dengan daftar kunjungan yang sesuai. |
| Pertemuan 2 | Primary key, UNIQUE, dan NOT NULL | [Query.sql · Batasan identitas mahasiswa (baris 56–61)](DataBase/Query.sql#L56-L61) | **Batasan identitas mahasiswa.** NIM menjadi primary key sehingga satu NIM mengenali satu mahasiswa. Nama dan kelas wajib memiliki nilai. UID boleh NULL, tetapi dua mahasiswa tidak dapat menyimpan UID terisi yang sama. |
| Pertemuan 2 | Foreign key dan ON DELETE CASCADE | [Query.sql · Relasi riwayat (baris 109–118)](DataBase/Query.sql#L109-L118)<br><br>[Query.sql · Kunjungan aktif Ruang 17 (baris 82–87)](DataBase/Query.sql#L82-L87)<br><br>[Query.sql · Kunjungan aktif Lab (baris 95–100)](DataBase/Query.sql#L95-L100) | **Relasi riwayat.** Setiap kunjungan selesai merujuk NIM mahasiswa dan ID ruangan. ON DELETE CASCADE menghapus log terkait jika baris induk mahasiswa atau ruangannya dihapus.<br><br>**Kunjungan aktif Ruang 17.** Foreign key memastikan NIM sudah ada di mahasiswa. Jika mahasiswa dihapus, baris aktifnya ikut dihapus. UNIQUE membatasi satu baris per NIM di tabel ini.<br><br>**Kunjungan aktif Lab.** Lab memiliki tabel aktif sendiri dengan aturan NIM yang sama. Pemeriksaan posisi lintas ruangan di transaksi melengkapi batasan per tabel ini. |
| Pertemuan 2 | DML dengan INSERT, UPDATE, dan DELETE | [TransaksiPresensi.java · INSERT saat masuk (baris 81–86)](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java#L81-L86)<br><br>[TransaksiPresensi.java · INSERT dan DELETE saat keluar (baris 98–113)](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java#L98-L113)<br><br>[KartuServlet.java · UPDATE saat menautkan kartu (baris 65–81)](PresensiRFID/src/main/java/com/PresensiRFID/controller/KartuServlet.java#L65-L81) | **INSERT saat masuk.** Koneksi menulis NIM ke tabel aktif ruangan tujuan. MySQL memberi waktu masuk bawaan dan hasilnya tersedia di daftar aktif setelah commit.<br><br>**INSERT dan DELETE saat keluar.** INSERT … SELECT menyalin kunjungan aktif ke log_presensi, lalu DELETE menghapus kunjungan dengan id_aktif yang sama. Kedua operasi harus memengaruhi tepat satu baris.<br><br>**UPDATE saat menautkan kartu.** NIM baris yang dipilih menentukan mahasiswa yang UID-nya diperbarui. Penautan berhasil membersihkan scan sementara dan cache mahasiswa. UID milik mahasiswa lain menghasilkan HTTP 409. |
| Pertemuan 4 | SELECT, WHERE, dan ORDER BY | [BerkasServlet.java · SELECT dan WHERE (baris 104–116)](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java#L104-L116)<br><br>[BerkasServlet.java · SELECT dan ORDER BY (baris 132–142)](PresensiRFID/src/main/java/com/PresensiRFID/controller/BerkasServlet.java#L132-L142) | **SELECT dan WHERE.** ID dari tombol Unduh CSV dipasang pada WHERE untuk membaca satu ruangan dan nama tabel aktifnya. Jika ruangan tidak ditemukan, ekspor mengembalikan 404.<br><br>**SELECT dan ORDER BY.** Dari tabel aktif yang dipilih, servlet mengambil NIM, nama, kelas, dan UID. ORDER BY m.nim menentukan urutan objek peserta yang kemudian ditulis ke CSV. |
| Pertemuan 5 | JOIN dan LEFT JOIN | [DataServlet.java · JOIN daftar aktif (baris 67–79)](PresensiRFID/src/main/java/com/PresensiRFID/controller/DataServlet.java#L67-L79)<br><br>[DataMemori.java · LEFT JOIN riwayat (baris 34–43)](PresensiRFID/src/main/java/com/PresensiRFID/util/DataMemori.java#L34-L43) | **JOIN daftar aktif.** Dashboard mengambil waktu masuk dari tabel aktif dan identitas dari mahasiswa dengan mencocokkan NIM. Setiap hasil menjadi satu peserta di ruangan terkait.<br><br>**LEFT JOIN riwayat.** Kueri mulai dari log_presensi, lalu melengkapi kunjungan dengan nama mahasiswa dan ruangan. LEFT JOIN mempertahankan baris log dan COALESCE menyediakan nilai tampilan cadangan. |
| Pertemuan 5 | Agregasi COUNT, MAX, dan subquery | [DataMemori.java · COUNT dan subquery MAX (baris 58–62)](PresensiRFID/src/main/java/com/PresensiRFID/util/DataMemori.java#L58-L62)<br><br>[DataMemori.java · Keputusan pembaruan (baris 149–174)](PresensiRFID/src/main/java/com/PresensiRFID/util/DataMemori.java#L149-L174) | **COUNT dan subquery MAX.** COUNT menghitung log dalam rentang ID yang telah dimuat. Subquery MAX mencari ID terbesar seluruh tabel, dengan nol untuk tabel kosong.<br><br>**Keputusan pembaruan.** Jika jumlah baris pada rentang lama berubah, cache riwayat dimuat ulang. Jika hanya ID terbesar bertambah, baris baru ditambahkan. Langkah ini juga menangani transaksi dengan ID kecil yang commit belakangan. |
| Perhitungan durasi | TIMEDIFF, DATE_FORMAT, dan TIME_FORMAT | [TransaksiPresensi.java · TIMEDIFF saat keluar (baris 100–109)](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java#L100-L109)<br><br>[DataMemori.java · Format riwayat (baris 38–40)](PresensiRFID/src/main/java/com/PresensiRFID/util/DataMemori.java#L38-L40) | **TIMEDIFF saat keluar.** Kueri mengurangi waktu sekarang dengan waktu masuk dari kunjungan aktif. Durasi disimpan bersama NIM, ruangan, dan waktu masuk saat kunjungan dipindahkan ke log.<br><br>**Format riwayat.** DATE_FORMAT menghasilkan tanggal dan jam untuk masuk serta keluar. TIME_FORMAT menampilkan durasi tersimpan dalam jam, menit, dan detik untuk tab Riwayat. |
| Transaksi JDBC | `FOR UPDATE`, upsert, READ COMMITTED, commit dan rollback | [TransaksiPresensi.java · Isolasi transaksi (baris 24–27)](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java#L24-L27)<br><br>[TransaksiPresensi.java · Kunci baris NIM (baris 35–43)](PresensiRFID/src/main/java/com/PresensiRFID/util/TransaksiPresensi.java#L35-L43)<br><br>[PresensiServlet.java · Upsert saat masuk manual (baris 160–173)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L160-L173)<br><br>[PresensiServlet.java · Menyimpan atau membatalkan (baris 65–76)](PresensiRFID/src/main/java/com/PresensiRFID/controller/PresensiServlet.java#L65-L76) | **Isolasi transaksi.** READ COMMITTED memungkinkan pembacaan posisi melihat perubahan yang sudah disimpan transaksi sebelumnya. Auto-commit dimatikan agar satu tindakan presensi bisa disimpan sebagai satu kesatuan.<br><br>**Kunci baris NIM.** FOR UPDATE meminta kunci pada baris mahasiswa. Tap reader dan keluar manual menggunakan kunci ini untuk mengatur giliran sebelum memeriksa posisi lintas ruangan.<br><br>**Upsert saat masuk manual.** NIM baru membuat baris, sedangkan NIM lama memperbarui nama dan kelas. Upsert mengunci baris itu. Jika mahasiswa masih aktif, proses berhenti dan transaksi dibatalkan.<br><br>**Menyimpan atau membatalkan.** Setelah masuk atau keluar berhasil, commit menyimpan seluruh tindakan. InputException atau SQLException memicu rollback, termasuk pembatalan perubahan identitas yang mendahului konflik UID. |

Materi Basis Data untuk nomor pertemuan mengikuti [DDL dan DML dasar](https://fiuly.github.io/Praktikum-DBMS-Informatika-Kelas-A-B/docs/pertemuan-2/), [kueri dasar](https://fiuly.github.io/Praktikum-DBMS-Informatika-Kelas-A-B/docs/pertemuan-4/), dan [kueri lanjutan](https://fiuly.github.io/Praktikum-DBMS-Informatika-Kelas-A-B/docs/pertemuan-5/).

## Build dan deploy lokal

1. Untuk database baru, jalankan dari root workspace `mysql --host=127.0.0.1 --user=root --execute="source DataBase/Query.sql"`. Gunakan `-p` jika akun MySQL memakai kata sandi. `Query.sql` menghapus enam tabel di `db_absensi` jika dijalankan ulang. Untuk database yang sudah dipakai, deploy WAR langsung. [Query.sql](DataBase/Query.sql)
2. Untuk membuat akun dosen, jalankan `python DataBase/buat_akun_dosen.py` dari terminal. Masukkan NIP, nama, email login, dan kata sandi pilihan sendiri dengan minimal 12 karakter. Skrip menambahkan akun baru dan memakai format hash SHA-256 yang juga dapat dibaca `LoginServlet` untuk akun lama. Untuk database yang masih memiliki akun dengan sandi awal dari versi lama, ganti sandinya sebelum menerbitkan dashboard. Jika kredensial Wi-Fi lama pernah dibagikan di repo, ganti juga kata sandi Wi-Fi. [Skrip akun dosen](DataBase/buat_akun_dosen.py)
3. Jalankan `gradle build test` dari direktori `PresensiRFID` dengan JDK 21 dan Gradle 9.9.x. Hasil build ada di `PresensiRFID/build/libs/PresensiRFID.war`. Gunakan nama WAR itu saat deploy agar context path tetap `/PresensiRFID`. [build.gradle](PresensiRFID/build.gradle)

Tomcat dan MySQL berjalan lokal. `Db` memakai MySQL `localhost:3306/db_absensi` secara default. Jika berbeda, atur `KITAHADIR_DB_URL`, `KITAHADIR_DB_USER`, dan `KITAHADIR_DB_PASSWORD` di lingkungan proses Tomcat. Contoh URL untuk instance uji adalah `jdbc:mysql://127.0.0.1:43306/db_absensi?useSSL=false&characterEncoding=UTF-8`. [Db](PresensiRFID/src/main/java/com/PresensiRFID/util/Db.java)

### Seed untuk pengujian

`DataBase/impor.bat` menjalankan `Query.sql` yang berada di samping skrip, lalu empat berkas seed. Skrip berhenti pada perintah pertama yang gagal dan mencatat hasil ke `log_impor.txt` di folder seed. Uji skrip ini hanya pada instance MySQL uji yang terpisah karena nama schema tetap `db_absensi`.

Kedua skrip memakai `KITAHADIR_MYSQL_EXE` jika MySQL CLI berada di luar `PATH`. Jika `KITAHADIR_MYSQL_LOGIN_PATH` diisi dengan nama profil dari `mysql_config_editor`, host, port, dan user mengikuti profil. Variabel `KITAHADIR_MYSQL_HOST`, `KITAHADIR_MYSQL_PORT`, dan `KITAHADIR_MYSQL_USER` mengesampingkan nilai masing-masing bila diisi. Tanpa login path, nilai bawaan adalah TCP ke `127.0.0.1:3306` sebagai `root`. Skrip akun dapat memakai konfigurasi ini untuk menambah akun pada database lokal yang sudah ada. [impor.bat](DataBase/impor.bat) · [Skrip akun dosen](DataBase/buat_akun_dosen.py)

Khusus `impor.bat`, tetapkan `KITAHADIR_MYSQL_PORT` secara eksplisit ke port instance uji meskipun login path sudah menyimpan port. Skrip memeriksa port, mencatat target koneksi, dan menampilkan identitas server sebelum meminta konfirmasi. Periksa baris `Instance MySQL` lalu ketik `YA` untuk menjalankan `Query.sql`. Jawaban lain, input kosong, atau kegagalan koneksi menghentikan skrip sebelum tabel dihapus. Atur `KITAHADIR_SEED_DIR` jika berkas seed berada di luar folder skrip. Contoh PowerShell untuk instance uji pada port `43306`:

```powershell
$env:KITAHADIR_MYSQL_PORT = '43306'
$env:KITAHADIR_SEED_DIR = 'C:\folder-seed-uji'
.\DataBase\impor.bat
```

Untuk membuat seed kecil, jalankan `python DataBase/generate_seed.py 100 10 "folder-seed"` lalu `python DataBase/generate_log.py "folder-seed/seed_mahasiswa.sql" "folder-seed" 200`. [Generator mahasiswa dan dosen](DataBase/generate_seed.py) · [Generator riwayat](DataBase/generate_log.py)

## Koneksi dan demo

| Akses | Alamat contoh |
| --- | --- |
| ESP32 lewat Wi-Fi LAN | `http://192.168.1.10:8080/PresensiRFID/` |
| Origin web untuk `cloudflared` di PC server | `http://127.0.0.1:8081` |
| Dashboard dosen dari luar LAN | `https://<nama-tunnel>.trycloudflare.com/PresensiRFID/` |

Dua listener HTTP Tomcat melayani satu deployment KitaHadir. `AbsensiServlet` hanya menerima tap pada port LAN yang ditetapkan di Tomcat. Listener web mengembalikan HTTP 404 untuk handler itu, termasuk saat ada sesi dosen. Dashboard tetap membaca presensi dari `/api/data` dan `/api/tabel`, serta UID kartu baru dari `/api/kartu`, dengan autentikasi sesi dosen.

### Siapkan PC server

1. Jalankan `ipconfig` dan catat **IPv4 Address** pada adapter Wi-Fi atau Ethernet yang satu jaringan dengan ESP32. `192.168.1.10` adalah contoh. Jika memungkinkan, reservasi alamat tersebut di DHCP router agar konfigurasi firmware tetap cocok setelah restart.
2. Gunakan [contoh konfigurasi Tomcat](deploy/tomcat/server.example.xml) sebagai `%CATALINA_BASE%\conf\server.xml` pada instance khusus KitaHadir. Untuk `CATALINA_BASE` baru, salin dulu folder `conf` bawaan Tomcat. Cadangkan file lama jika sudah ada. Ganti `address="192.168.1.10"` dengan IPv4 yang ditemukan. Pertahankan `127.0.0.1:8081` untuk origin web. Buat folder `%CATALINA_BASE%\webapps-kitahadir` dan salin `PresensiRFID.war` ke sana. Jika MySQL berjalan di Laragon atau XAMPP, jalankan layanan MySQL di sana. Kedua listener HTTP tetap dikelola Tomcat.
3. Pada Windows Firewall, izinkan TCP `8080` dari subnet LAN ESP32 pada profil Private. Jaga port LAN bebas dari port forwarding router dan proxy publik. Hentikan instance Tomcat lama yang masih memakai port `8080` dan tunnel lama yang masih meneruskan request ke port itu. Jika menyesuaikan port LAN, tetapkan properti JVM `-Dkitahadir.reader.port=<port>` di `CATALINA_OPTS` dan gunakan port yang sama pada firewall serta `READER_BASE_URL`.
4. Buka PowerShell, isi `KITAHADIR_READER_TOKEN` dengan token acak pilihan sendiri, lalu mulai Tomcat dari sesi yang sama. Jika `CATALINA_BASE` kosong, contoh ini mengasumsikan konfigurasi dan WAR dipasang di `CATALINA_HOME`.

   ```powershell
   $env:CATALINA_HOME = 'C:\path\ke\apache-tomcat-11'
   $env:KITAHADIR_READER_TOKEN = '<TOKEN_READER_ACAK>'
   & "$env:CATALINA_HOME\bin\catalina.bat" run
   ```

### Atur dan unggah firmware ESP32

Gunakan Arduino ESP32 core 3.3.12 dan library `MFRC522` serta `LiquidCrystal_I2C`. Di `Arduino/PresensiRFID`, salin `ReaderConfig.example.h` menjadi `ReaderConfig.h` jika belum tersedia. Isi `WIFI_SSID` dan `WIFI_PASSWORD` untuk jaringan ESP32, lalu samakan `READER_TOKEN` dengan token Tomcat. Sesuaikan `READER_BASE_URL` dengan IPv4 LAN server. Git mengabaikan `ReaderConfig.h`. Buka `PresensiRFID.ino` di folder itu, lalu kompilasi dan unggah. Gunakan LAN tepercaya karena token dan tap dikirim lewat HTTP. [Template reader](Arduino/PresensiRFID/ReaderConfig.example.h) · [Sketch](Arduino/PresensiRFID/PresensiRFID.ino)

Reader mengirim `POST /PresensiRFID/proses_rfid` dengan header `X-Reader-Token`, `Content-Type: application/x-www-form-urlencoded`, dan badan seperti `uid=A1B2C3D4&id_ruangan=17`. Kedua sensor tetap memakai ID `17` dan `LAB` serta cooldown 2,5 detik per kartu.

| Respons tap | Makna di reader |
| --- | --- |
| `200` dengan `X-Presensi-Hasil: masuk` atau `keluar` | LCD menampilkan hasil dan nama mahasiswa. |
| `409` dengan `X-Presensi-Hasil: tolak` atau `kartu_baru` | LCD menampilkan alasan atau pesan kartu belum terdaftar untuk ditautkan dosen. |
| `403` | LCD menampilkan kesalahan HTTP. Periksa `READER_TOKEN` di firmware dan `KITAHADIR_READER_TOKEN` di Tomcat. |
| `400`, `404`, `500`, redirect, atau respons di luar kontrak | LCD menampilkan kesalahan HTTP atau pesan galat server. |
| Koneksi putus, timeout, atau respons terpotong | LCD meminta pengguna memeriksa status di dashboard. |

Respons tap memakai `Cache-Control: no-store`. Firmware membatasi waktu koneksi dan baca serta mematikan redirect. Setiap tap menghasilkan paling banyak satu POST dari firmware. Jika hasil belum diketahui, periksa dashboard sebelum tap ulang karena tap berikutnya di ruangan yang sama dapat membalik status.

### Buka dashboard dengan Cloudflare Quick Tunnel

Di terminal lain pada PC server, jalankan perintah ini. Quick Tunnel menyediakan URL sementara tanpa domain sendiri. [Dokumentasi Quick Tunnel](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)

```powershell
cloudflared tunnel --url http://127.0.0.1:8081
```

Cari URL `https://…trycloudflare.com` di output terminal. Tambahkan `/PresensiRFID/` pada akhir URL itu dan kirim tautan lengkap ke dosen. Biarkan terminal tetap berjalan selama demo. Dosen masuk menggunakan akun KitaHadir. Setiap kali Quick Tunnel dimulai ulang, ambil URL baru dari output terminal.

1. Dari jaringan luar LAN, buka URL demo, login, dan buka ruangan tempat reader diuji. Tap kartu uji yang sudah ditautkan lalu periksa bahwa nama muncul di daftar aktif. Tap lagi setelah cooldown dan periksa tab **Riwayat**. Untuk kartu baru, periksa **Tautkan kartu** dalam 60 detik setelah tap.
2. Pastikan `POST /PresensiRFID/proses_rfid` ke URL HTTPS demo mengembalikan 404 tanpa `X-Presensi-Hasil`, termasuk ketika browser sudah login. Pada listener LAN, request tanpa token atau dengan token salah harus menghasilkan 403.
3. Hentikan `cloudflared` dengan Ctrl+C dan tap kartu uji saat Tomcat dan MySQL tetap berjalan. Periksa respons LCD atau dashboard LAN. Nyalakan kembali Quick Tunnel, buka URL yang baru, dan pastikan dashboard menampilkan hasil tap tersebut.
