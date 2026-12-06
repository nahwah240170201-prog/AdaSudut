/*
 * Mengisi Firestore AdaSudut dengan data contoh (topik, argumen, sanggahan, peserta).
 *
 *   node seed.js --dry      Hanya memeriksa data dan mencetak ringkasan (tanpa koneksi)
 *   node seed.js            Menulis data (menimpa dokumen seed-* yang sama, tidak membuat ganda)
 *   node seed.js --reset    Menghapus SEMUA dokumen koleksi "topics" dulu, lalu menulis data
 *
 * Skrip memakai Firebase Admin SDK sehingga melewati aturan keamanan Firestore.
 * File serviceAccountKey.json adalah RAHASIA: jangan di-commit dan jangan dibagikan.
 */

const DRY = process.argv.includes('--dry');
const RESET = process.argv.includes('--reset');
const ME_ARG = process.argv.find((a) => a.startsWith('--me='));
let ME = null;

// ---------------------------------------------------------------- konfigurasi

const PRESETS = {
  SANTAI: { peserta: 0, argumen: 3, sanggahan: 10 },
  STANDAR: { peserta: 0, argumen: 1, sanggahan: 3 },
  ARENA: { peserta: 10, argumen: 1, sanggahan: 2 },
};

// Pengguna palsu. Nama tampil dibuat seperti username agar sesuai mockup (@dina_k, @rafi, ...).
const USERS = {
  dina_k: { id: 'seed_dina_k', nama: 'dina_k' },
  rafi: { id: 'seed_rafi', nama: 'rafi' },
  nisa: { id: 'seed_nisa', nama: 'nisa' },
  tia: { id: 'seed_tia', nama: 'tia' },
  hafiz: { id: 'seed_hafiz', nama: 'hafiz' },
  arif: { id: 'seed_arif', nama: 'arif' },
  rina: { id: 'seed_rina', nama: 'rina' },
};

const HOUR = 3600 * 1000;
const DAY = 24 * HOUR;
const NOW = Date.now();

function mulberry32(seed) {
  let a = seed;
  return function () {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(2026);
const randVotes = () => 24 + Math.floor(rand() * 170);

function ymd(d) {
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mm}-${dd}`;
}
function dayWithOffset(offset) {
  const d = new Date();
  d.setHours(12, 0, 0, 0);
  d.setDate(d.getDate() + offset);
  return d;
}
const endOfDay = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate(), 23, 59, 59).getTime();
const sixAm = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate(), 6, 0, 0).getTime();

// ---------------------------------------------------------------- data topik resmi
// Urutan = urutan tanggal: 9 topik lampau (offset -9..-1), 1 topik hari ini, 20 topik mendatang.
// Pro = "ya / setuju", Kontra = "tidak / tidak setuju".

const OFFICIAL = [
  // ---- 9 topik lampau (sudah selesai)
  {
    judul: 'Kuliah daring lebih baik daripada kuliah tatap muka?',
    deskripsi: 'Setelah pandemi, banyak kampus memadukan kuliah daring dan tatap muka. Mana yang sebenarnya lebih baik untuk belajar?',
    kategori: 'Kampus', preset: 'STANDAR',
    args: [
      { u: 'rina', side: 'pro', klaim: 'Kuliah daring menghemat waktu dan biaya mahasiswa.', alasan: 'Tanpa perjalanan ke kampus, mahasiswa menghemat ongkos dan waktu berjam-jam setiap pekan. Rekaman kuliah juga bisa diulang saat materi belum dipahami.', yakin: 9 },
      { u: 'hafiz', side: 'pro', klaim: 'Rekaman kuliah memudahkan belajar ulang.', alasan: 'Materi yang terlewat atau sulit bisa diputar kembali kapan saja, sesuatu yang tidak mungkin pada kuliah tatap muka.', yakin: 5 },
      { u: 'dina_k', side: 'kontra', klaim: 'Tatap muka membuat diskusi jauh lebih hidup.', alasan: 'Pertanyaan spontan, bahasa tubuh, dan suasana kelas mendorong mahasiswa lebih aktif. Di kelas daring banyak peserta mematikan kamera dan sulit fokus.', yakin: 11 },
      { u: 'rafi', side: 'kontra', klaim: 'Kuliah daring bergantung pada sinyal yang belum merata.', alasan: 'Di sejumlah wilayah Aceh, jaringan internet masih tidak stabil. Mahasiswa yang tertinggal koneksi otomatis tertinggal materi.', sumber: 'Pengalaman perkuliahan semester lalu', yakin: 7 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Hemat ongkos benar, tetapi kuota dan perangkat juga biaya. Belum tentu lebih murah untuk semua mahasiswa.' },
      { on: 3, u: 'rina', isi: 'Sinyal memang masalah, tetapi kampus bisa menyediakan rekaman yang dapat diunduh dan ditonton belakangan.' },
    ],
  },
  {
    judul: 'Kopi hitam lebih nikmat daripada kopi susu?',
    deskripsi: 'Perdebatan abadi di warung kopi: dinikmati apa adanya, atau dengan susu agar lebih lembut?',
    kategori: 'Gaya Hidup', preset: 'STANDAR',
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Kopi hitam menonjolkan rasa asli biji kopi.', alasan: 'Tanpa susu dan gula, karakter asam, pahit, dan aroma kopi terasa jelas. Itulah sebabnya kualitas biji biasanya dinilai lewat kopi hitam.', yakin: 6 },
      { u: 'arif', side: 'pro', klaim: 'Kopi hitam lebih sehat karena minim gula.', alasan: 'Kopi susu kekinian biasanya mengandung banyak gula dan krimer. Kopi hitam hanya menambah sedikit kalori.', yakin: 4 },
      { u: 'rina', side: 'kontra', klaim: 'Kopi susu lebih ramah untuk lambung.', alasan: 'Susu menetralkan sebagian asam kopi sehingga tidak mudah membuat perih. Banyak mahasiswa yang begadang merasakan bedanya.', yakin: 8 },
    ],
    rebuttals: [
      { on: 0, u: 'rina', isi: 'Rasa asli memang jelas, tetapi tidak semua orang menyukai pahit. Selera tidak bisa jadi ukuran satu-satunya.' },
    ],
  },
  {
    judul: 'Mi Aceh kuah lebih enak daripada mi Aceh goreng?',
    deskripsi: 'Dua versi hidangan kebanggaan Aceh. Mana yang menurutmu paling juara?',
    kategori: 'Aceh', preset: 'STANDAR',
    args: [
      { u: 'hafiz', side: 'pro', klaim: 'Kuah mi Aceh memadukan rempah dengan sempurna.', alasan: 'Kuah kari yang gurih membuat bumbu meresap ke setiap helai mi, apalagi dinikmati hangat bersama emping dan acar.', yakin: 10 },
      { u: 'tia', side: 'pro', klaim: 'Mi kuah cocok untuk segala cuaca.', alasan: 'Saat hujan atau malam yang dingin, semangkuk mi berkuah terasa menghangatkan badan lebih baik daripada versi goreng.', yakin: 3 },
      { u: 'rafi', side: 'kontra', klaim: 'Mi goreng lebih kaya bumbu dan tidak encer.', alasan: 'Bumbu pada mi goreng lebih pekat karena langsung menyatu dengan mi. Daging dan telurnya juga terasa lebih utuh.', yakin: 9 },
      { u: 'nisa', side: 'kontra', klaim: 'Mi goreng lebih praktis dibawa pulang.', alasan: 'Dibungkus pun tidak tumpah dan tetap enak walau sudah dingin. Mi kuah gampang melembek kalau dibawa.', yakin: 5 },
    ],
    rebuttals: [
      { on: 2, u: 'tia', isi: 'Bumbu pekat memang menggoda, tetapi justru kuahnya yang membuat mi Aceh berbeda dari mi goreng biasa.' },
      { on: 0, u: 'rafi', isi: 'Kalau kuahnya terlalu banyak, rasanya jadi encer dan mi cepat lembek.' },
    ],
  },
  {
    judul: 'Belajar subuh lebih efektif daripada belajar malam?',
    deskripsi: 'Sebagian orang bersumpah belajar paling enak setelah subuh, sebagian lagi hanya hidup setelah isya.',
    kategori: 'Gaya Hidup', preset: 'STANDAR',
    args: [
      { u: 'arif', side: 'pro', klaim: 'Otak lebih segar setelah tidur.', alasan: 'Setelah beristirahat semalam, konsentrasi dan daya ingat biasanya sedang baik. Suasana subuh juga tenang tanpa gangguan.', yakin: 8 },
      { u: 'nisa', side: 'pro', klaim: 'Belajar subuh mendorong tidur lebih awal.', alasan: 'Agar bisa bangun subuh, kita terdorong tidur lebih cepat. Pola ini lebih sehat dibanding begadang.', yakin: 4 },
      { u: 'rina', side: 'kontra', klaim: 'Malam hari lebih panjang dan tenang untuk belajar.', alasan: 'Waktu malam tidak diburu jadwal kuliah. Belajar malam juga membantu materi hari itu langsung diulang.', yakin: 6 },
      { u: 'hafiz', side: 'kontra', klaim: 'Tidak semua orang bisa bangun subuh dengan segar.', alasan: 'Orang bertipe malam justru paling produktif setelah isya. Memaksakan subuh bisa membuat mengantuk sepanjang hari.', yakin: 7 },
    ],
    rebuttals: [
      { on: 0, u: 'hafiz', isi: 'Segar setelah tidur benar, tapi hanya jika tidurnya cukup. Mahasiswa yang tugasnya menumpuk sering kurang tidur.' },
    ],
  },
  {
    judul: 'Bolehkah mahasiswa membuka HP saat ujian open book?',
    deskripsi: 'Open book biasanya hanya mengizinkan buku dan catatan. Bagaimana dengan HP sebagai sumber rujukan?',
    kategori: 'Kampus', preset: 'STANDAR', args: [], rebuttals: [],
  },
  {
    judul: 'Warung kopi cocok dijadikan tempat belajar?',
    deskripsi: 'Banyak mahasiswa mengerjakan tugas di warung kopi. Apakah suasananya membantu atau malah mengganggu?',
    kategori: 'Aceh', preset: 'STANDAR',
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Suasana warung kopi membantu banyak orang fokus.', alasan: 'Kebisingan ringan dan aroma kopi justru membuat sebagian orang lebih tenang. Wi-Fi gratis juga memudahkan mencari referensi.', yakin: 7 },
      { u: 'hafiz', side: 'pro', klaim: 'Belajar di warung kopi memudahkan diskusi kelompok.', alasan: 'Tempatnya santai sehingga diskusi mengalir. Kita bisa bertukar pikiran tanpa suasana kaku ala perpustakaan.', yakin: 5 },
      { u: 'tia', side: 'kontra', klaim: 'Warung kopi terlalu ramai untuk bahan yang sulit.', alasan: 'Obrolan orang lain, asap, dan suara musik sering memecah konsentrasi. Perpustakaan tetap pilihan terbaik untuk bahan berat.', yakin: 8 },
    ],
    rebuttals: [
      { on: 0, u: 'tia', isi: 'Tidak semua warung menyediakan Wi-Fi atau colokan yang cukup. Kadang malah jadi alasan lama nongkrong.' },
    ],
  },
  {
    judul: 'Mendengarkan musik saat belajar membantu fokus?',
    deskripsi: 'Ada yang tidak bisa belajar tanpa headphone, ada yang butuh hening total.',
    kategori: 'Hiburan', preset: 'STANDAR',
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Musik instrumental membantu menutup suara pengganggu.', alasan: 'Alunan tanpa lirik meredam bising sekitar sehingga kita lebih mudah masuk ke dalam materi.', yakin: 6 },
      { u: 'rina', side: 'pro', klaim: 'Musik menjaga suasana hati tetap baik saat belajar lama.', alasan: 'Suasana hati yang baik membuat kita betah belajar. Musik juga menjadi penanda kapan harus mulai dan istirahat.', yakin: 3 },
      { u: 'arif', side: 'kontra', klaim: 'Musik berlirik memecah perhatian saat membaca.', alasan: 'Otak ikut memproses kata-kata lagu sehingga sulit memahami teks bacaan secara bersamaan.', yakin: 9 },
      { u: 'hafiz', side: 'kontra', klaim: 'Keheningan lebih baik untuk menghafal.', alasan: 'Menghafal butuh konsentrasi penuh. Suara apa pun, termasuk musik, bisa mengganggu proses mengingat.', yakin: 4 },
    ],
    rebuttals: [
      { on: 0, u: 'arif', isi: 'Instrumental pun tetap menyita sebagian perhatian. Bagi yang mudah teralihkan, hening lebih aman.' },
    ],
  },
  {
    judul: 'Nonton film lebih seru di bioskop daripada di rumah?',
    deskripsi: 'Layar besar dan suara menggelegar, atau kenyamanan rebahan di rumah?',
    kategori: 'Hiburan', preset: 'SANTAI', args: [], rebuttals: [],
  },
  {
    judul: 'Haruskah skripsi bisa diganti proyek atau portofolio?',
    deskripsi: 'Sebagian jurusan mulai membolehkan karya nyata sebagai pengganti skripsi tertulis.',
    kategori: 'Kampus', preset: 'STANDAR', args: [], rebuttals: [],
  },

  // ---- topik hari ini
  {
    judul: 'Haruskah absen kuliah tidak lagi jadi syarat ikut ujian?',
    deskripsi: 'Banyak kampus mewajibkan kehadiran minimal 75% untuk boleh ikut ujian. Apakah aturan ini masih relevan?',
    kategori: 'Kampus', preset: 'STANDAR', pro: 124, kontra: 90,
    args: [
      { u: 'rina', side: 'pro', klaim: 'Yang dinilai seharusnya kemampuan, bukan kehadiran.', alasan: 'Mahasiswa yang menguasai materi tetap bisa lulus tanpa hadir terus. Kehadiran fisik tidak selalu berarti paham.', yakin: 18 },
      { u: 'tia', side: 'pro', klaim: 'Mahasiswa yang bekerja atau sakit jadi dirugikan.', alasan: 'Aturan yang kaku membuat mahasiswa yang punya alasan sah tetap terancam tidak boleh ujian. Perlu kebijakan yang lebih fleksibel.', yakin: 12 },
      { u: 'rafi', side: 'kontra', klaim: 'Batas absensi menjaga disiplin dan keterlibatan.', alasan: 'Tanpa aturan yang jelas, banyak mahasiswa akan jarang hadir dan tertinggal materi. Batas 75% adalah standar minimal yang wajar.', yakin: 15 },
      { u: 'arif', side: 'kontra', klaim: 'Kehadiran adalah bagian dari proses belajar.', alasan: 'Diskusi dan latihan di kelas tidak bisa sepenuhnya digantikan catatan teman. Kehadiran memastikan mahasiswa ikut prosesnya.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Kalau hanya kemampuan yang dinilai, siapa yang mengukur proses belajarnya? Kehadiran mendorong keterlibatan.' },
      { on: 2, u: 'rina', isi: 'Disiplin bisa dibangun lewat tugas dan partisipasi, tidak harus lewat daftar hadir.' },
    ],
  },

  // ---- 20 topik mendatang (baru tampil pada tanggalnya)
  { judul: 'Haruskah nilai tugas kelompok diberikan per orang?', deskripsi: 'Tugas kelompok sering dikerjakan tidak merata. Apakah penilaian individu lebih adil?', kategori: 'Kampus', preset: 'STANDAR' },
  { judul: 'Apakah kuliah pagi lebih baik daripada kuliah sore?', deskripsi: 'Jadwal pagi membuat bangun lebih awal, jadwal sore membuat hari terasa panjang. Mana yang lebih baik?', kategori: 'Kampus', preset: 'STANDAR' },
  { judul: 'Haruskah pengumuman tugas dosen lewat satu platform saja?', deskripsi: 'Grup WhatsApp, e-learning, email, dan kelas daring sering membuat informasi tercecer.', kategori: 'Kampus', preset: 'SANTAI' },
  { judul: 'Apakah ujian lisan lebih adil daripada ujian tertulis?', deskripsi: 'Ujian lisan menguji pemahaman secara langsung, ujian tertulis memberi waktu berpikir lebih tenang.', kategori: 'Kampus', preset: 'STANDAR' },
  { judul: 'Apakah buku cetak masih lebih baik daripada e-book?', deskripsi: 'Aroma kertas melawan kepraktisan membawa ratusan buku di satu perangkat.', kategori: 'Teknologi', preset: 'SANTAI' },
  { judul: 'Haruskah notifikasi HP dimatikan saat belajar?', deskripsi: 'Satu notifikasi bisa memecah fokus belasan menit. Perlukah dimatikan sepenuhnya?', kategori: 'Teknologi', preset: 'STANDAR' },
  { judul: 'Apakah belajar coding otodidak lebih baik daripada kelas formal?', deskripsi: 'Video gratis di internet melawan kurikulum terstruktur dengan dosen pembimbing.', kategori: 'Teknologi', preset: 'STANDAR' },
  { judul: 'Apakah media sosial lebih banyak manfaat daripada mudaratnya?', deskripsi: 'Informasi dan koneksi di satu sisi, distraksi dan perbandingan sosial di sisi lain.', kategori: 'Teknologi', preset: 'ARENA' },
  { judul: 'Apakah mode gelap lebih nyaman daripada mode terang?', deskripsi: 'Banyak aplikasi menawarkan mode gelap. Benarkah lebih nyaman untuk mata?', kategori: 'Teknologi', preset: 'SANTAI' },
  { judul: 'Haruskah mahasiswa mulai berinvestasi sejak kuliah?', deskripsi: 'Mulai dari nominal kecil sejak dini, atau fokus kuliah dulu sebelum urusan uang?', kategori: 'Gaya Hidup', preset: 'STANDAR' },
  { judul: 'Apakah tinggal di kos lebih baik daripada bersama orang tua?', deskripsi: 'Kemandirian dan kebebasan melawan kenyamanan dan penghematan biaya.', kategori: 'Gaya Hidup', preset: 'STANDAR' },
  { judul: 'Apakah olahraga pagi lebih baik daripada olahraga sore?', deskripsi: 'Udara segar sebelum beraktivitas, atau pelepas penat setelah seharian kuliah?', kategori: 'Gaya Hidup', preset: 'SANTAI' },
  { judul: 'Apakah memasak sendiri lebih hemat daripada membeli makan?', deskripsi: 'Hemat biaya dan lebih sehat, tapi butuh waktu dan tenaga. Sepadan?', kategori: 'Gaya Hidup', preset: 'STANDAR' },
  { judul: 'Apakah game online termasuk hiburan yang sehat?', deskripsi: 'Melepas penat bersama teman, atau pintu menuju kecanduan dan lupa waktu?', kategori: 'Hiburan', preset: 'ARENA' },
  { judul: 'Apakah membaca buku cetak lebih menyenangkan daripada di aplikasi?', deskripsi: 'Sensasi membalik halaman melawan kemudahan membaca di mana saja.', kategori: 'Hiburan', preset: 'SANTAI' },
  { judul: 'Haruskah Rumoh Aceh tetap dilestarikan sebagai rumah tinggal?', deskripsi: 'Rumah adat Aceh indah dan penuh makna. Apakah cukup dijadikan museum, atau tetap dihuni?', kategori: 'Aceh', preset: 'STANDAR' },
  { judul: 'Apakah naik angkutan umum lebih baik daripada motor pribadi di Banda Aceh?', deskripsi: 'Biaya, waktu, dan kenyamanan: mana yang lebih masuk akal untuk mobilitas sehari-hari?', kategori: 'Aceh', preset: 'STANDAR' },
  { judul: 'Apakah Sabang lebih menarik daripada Takengon untuk liburan?', deskripsi: 'Laut dan pantai di ujung barat Indonesia, atau danau dan kebun kopi di dataran tinggi Gayo.', kategori: 'Aceh', preset: 'SANTAI' },
  { judul: 'Apakah kopi saring khas Aceh lebih nikmat daripada kopi espresso?', deskripsi: 'Seduhan tradisional dengan kain saring melawan mesin espresso ala kafe modern.', kategori: 'Aceh', preset: 'STANDAR' },
  { judul: 'Apakah festival kuliner Aceh perlu digelar tiap bulan?', deskripsi: 'Mengangkat usaha lokal dan wisata, tetapi apakah terlalu sering justru mengurangi daya tariknya?', kategori: 'Aceh', preset: 'SANTAI' },
];

// ---------------------------------------------------------------- data topik buatan pengguna
// jam = berapa jam lalu topik dibuat; tutup = berapa jam lagi ruang ditutup (negatif = sudah ditutup).

const USER_TOPICS = [
  {
    pembuat: 'dina_k', jam: 2, tutup: 3,
    judul: 'Wajibkah mahasiswa menguasai AI?',
    deskripsi: 'AI makin sering dipakai di kampus dan dunia kerja. Haruskah kemampuan memakainya jadi bekal wajib mahasiswa?',
    kategori: 'Teknologi', preset: 'ARENA', batas: { peserta: 30, argumen: 1, sanggahan: 3 },
    pro: 160, kontra: 150, peserta: 18,
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'AI sudah jadi alat kerja dasar', alasan: 'Perusahaan kini menilai kemampuan memakai AI sama pentingnya dengan Excel.', yakin: 24 },
      { u: 'tia', side: 'pro', klaim: 'Dosen pun sudah memakainya', alasan: 'Mahasiswa yang tidak paham akan tertinggal dalam riset.', yakin: 11 },
      { u: 'rafi', side: 'kontra', klaim: 'Dasar berpikir kritis harus dikuasai dulu', alasan: 'Tanpa dasar yang kuat, mahasiswa tidak bisa menilai apakah jawaban AI benar atau keliru.', yakin: 15 },
      { u: 'nisa', side: 'kontra', klaim: 'AI bisa memberi jawaban keliru dengan meyakinkan', alasan: 'Model AI kadang mengarang fakta atau sumber. Mahasiswa yang percaya begitu saja berisiko mengumpulkan tugas yang salah.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Dasar berpikir kritis tetap harus dikuasai dulu.' },
      { on: 2, u: 'tia', isi: 'Berpikir kritis justru terasah saat kita belajar memeriksa jawaban AI.' },
    ],
  },
  {
    pembuat: 'rafi', jam: 5, tutup: 19,
    judul: 'Warung kopi Aceh lebih berjasa daripada kafe modern?',
    deskripsi: 'Warung kopi sudah lama jadi ruang berkumpul warga Aceh, sementara kafe modern tumbuh pesat. Siapa yang lebih berjasa?',
    kategori: 'Aceh', preset: 'STANDAR', pro: 70, kontra: 92,
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Warung kopi Aceh sudah menjadi ruang berkumpul sejak lama.', alasan: 'Dari urusan kerja sampai diskusi warga, warung kopi menjadi tempat bertemu yang murah dan terbuka bagi semua kalangan.', yakin: 8 },
      { u: 'tia', side: 'pro', klaim: 'Warung kopi menghidupi banyak petani dan penyeduh lokal.', alasan: 'Rantai usahanya panjang, dari petani kopi hingga penyaji. Kafe modern umumnya menyerap lebih sedikit tenaga lokal.', yakin: 5 },
      { u: 'arif', side: 'kontra', klaim: 'Kafe modern membuka lapangan kerja baru bagi anak muda.', alasan: 'Kafe memperkenalkan teknik seduh dan wirausaha baru, sehingga anak muda punya jalur karier di dunia kopi.', yakin: 6 },
    ],
    rebuttals: [
      { on: 2, u: 'nisa', isi: 'Lapangan kerja baru memang bagus, tetapi banyak kafe memakai merek waralaba sehingga hasilnya tidak selalu kembali ke daerah.' },
    ],
  },
  {
    pembuat: 'nisa', jam: 24, tutup: 10,
    judul: 'Kerja sambil kuliah lebih banyak untungnya daripada buntungnya?',
    deskripsi: 'Penghasilan dan pengalaman melawan waktu istirahat dan fokus belajar.',
    kategori: 'Gaya Hidup', preset: 'STANDAR', pro: 48, kontra: 40,
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'Bekerja melatih tanggung jawab dan manajemen waktu.', alasan: 'Mahasiswa yang bekerja terbiasa mengatur jadwal dan menepati komitmen, kemampuan yang dicari banyak perusahaan.', yakin: 9 },
      { u: 'rina', side: 'pro', klaim: 'Penghasilan sendiri meringankan beban orang tua.', alasan: 'Biaya kuliah dan hidup tidak murah. Pekerjaan paruh waktu membantu mahasiswa memenuhi kebutuhannya sendiri.', yakin: 4 },
      { u: 'hafiz', side: 'kontra', klaim: 'Waktu belajar dan istirahat jadi berkurang drastis.', alasan: 'Jadwal kuliah dan kerja yang padat membuat tugas terbengkalai dan kesehatan menurun, ujungnya nilai ikut turun.', yakin: 7 },
    ],
    rebuttals: [
      { on: 2, u: 'dina_k', isi: 'Itu soal pengaturan waktu. Pekerjaan paruh waktu dengan jam fleksibel masih bisa diselaraskan dengan kuliah.' },
    ],
  },
  {
    pembuat: 'rina', jam: 8, tutup: 48,
    judul: 'Haruskah magang diwajibkan bagi mahasiswa semester akhir?',
    deskripsi: 'Pengalaman kerja nyata sebelum lulus, atau justru menambah beban di tengah skripsi?',
    kategori: 'Kampus', preset: 'STANDAR', pro: 33, kontra: 21,
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'Magang memberi pengalaman yang tidak ada di kelas.', alasan: 'Dunia kerja punya ritme dan tantangan yang tidak bisa disimulasikan di perkuliahan. Magang menjembatani teori dan praktik.', yakin: 7 },
      { u: 'hafiz', side: 'pro', klaim: 'Magang membuka jaringan dan peluang kerja.', alasan: 'Banyak mahasiswa mendapat tawaran kerja dari tempat magangnya. Koneksi profesional juga mulai terbentuk sejak dini.', yakin: 5 },
      { u: 'arif', side: 'kontra', klaim: 'Wajib magang membebani mahasiswa yang sulit mencari tempat.', alasan: 'Tidak semua jurusan punya mitra yang cukup. Kewajiban tanpa fasilitas justru menambah beban dan biaya mahasiswa.', yakin: 6 },
    ],
    rebuttals: [
      { on: 0, u: 'arif', isi: 'Pengalaman itu penting, tetapi kewajiban tanpa tempat yang memadai menjadi beban baru.' },
    ],
  },
  {
    pembuat: 'tia', jam: 3, tutup: 30,
    judul: 'Apakah podcast lebih efektif daripada video untuk belajar?',
    deskripsi: 'Audio bisa didengar sambil beraktivitas, video menyajikan gambar dan contoh langsung.',
    kategori: 'Teknologi', preset: 'SANTAI', pro: 19, kontra: 27,
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Podcast bisa didengarkan sambil mengerjakan hal lain.', alasan: 'Di perjalanan atau saat membereskan kamar, kita tetap bisa belajar. Video menuntut layar dan perhatian penuh.', yakin: 5 },
      { u: 'hafiz', side: 'kontra', klaim: 'Video membantu memahami materi yang butuh gambar.', alasan: 'Rumus, diagram, dan kode pemrograman sulit dijelaskan hanya lewat suara. Visual mempercepat pemahaman.', yakin: 7 },
      { u: 'rafi', side: 'kontra', klaim: 'Podcast sulit untuk mengulang bagian tertentu.', alasan: 'Mencari menit tertentu pada audio jauh lebih sulit dibanding video yang punya bab dan transkrip.', yakin: 3 },
    ],
    rebuttals: [
      { on: 1, u: 'nisa', isi: 'Untuk materi bergambar itu benar, tetapi banyak materi konsep dan diskusi yang justru enak didengarkan.' },
    ],
  },
  {
    pembuat: 'arif', jam: 6, tutup: 20,
    judul: 'Haruskah sarapan diwajibkan sebelum kuliah pagi?',
    deskripsi: 'Sarapan dianggap penting untuk energi dan fokus. Tapi apakah perlu sampai diwajibkan?',
    kategori: 'Gaya Hidup', preset: 'ARENA', pro: 15, kontra: 18,
    args: [
      { u: 'rina', side: 'pro', klaim: 'Sarapan menjaga energi dan fokus sepanjang kuliah pagi.', alasan: 'Tanpa sarapan, tubuh cepat lemas dan konsentrasi menurun menjelang siang. Kuliah pagi menuntut tenaga yang cukup.', yakin: 6 },
      { u: 'tia', side: 'pro', klaim: 'Sarapan membantu mengendalikan makan berlebihan di siang hari.', alasan: 'Orang yang melewatkan sarapan cenderung lapar mata saat siang dan makan lebih banyak dari kebutuhan.', yakin: 4 },
      { u: 'rafi', side: 'kontra', klaim: 'Tidak semua orang lapar di pagi hari.', alasan: 'Memaksa sarapan saat belum lapar justru membuat mual. Tubuh tiap orang punya ritme yang berbeda.', yakin: 5 },
      { u: 'nisa', side: 'kontra', klaim: 'Kata wajib terlalu keras untuk urusan pribadi.', alasan: 'Pola makan adalah pilihan masing-masing. Cukup dianjurkan, tidak perlu diwajibkan.', yakin: 3 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Fokus bisa dijaga dengan minum air dan camilan ringan kalau memang belum lapar.' },
    ],
  },
  {
    pembuat: 'hafiz', jam: 12, tutup: 24,
    judul: 'Perlukah konser musik kampus lebih sering diadakan?',
    deskripsi: 'Hiburan dan wadah bakat mahasiswa, atau pemborosan anggaran kampus?',
    kategori: 'Hiburan', preset: 'STANDAR', pro: 41, kontra: 17,
    args: [
      { u: 'rina', side: 'pro', klaim: 'Konser kampus mempererat kebersamaan antarmahasiswa.', alasan: 'Acara musik mempertemukan mahasiswa lintas jurusan dan menjadi wadah bakat seni di kampus.', yakin: 8 },
      { u: 'dina_k', side: 'pro', klaim: 'Konser memberi panggung bagi musisi kampus.', alasan: 'Mahasiswa berbakat membutuhkan tempat tampil. Acara rutin membantu mereka berkembang.', yakin: 5 },
      { u: 'arif', side: 'kontra', klaim: 'Anggaran kampus lebih baik dipakai untuk fasilitas belajar.', alasan: 'Dana acara besar bisa dipakai memperbaiki laboratorium atau perpustakaan yang lebih langsung membantu kuliah.', yakin: 4 },
    ],
    rebuttals: [
      { on: 2, u: 'rina', isi: 'Anggaran konser biasanya berasal dari sponsor, bukan dari dana fasilitas belajar.' },
    ],
  },
  {
    pembuat: 'rafi', jam: 40, tutup: -20,
    judul: 'Ngopi bareng teman lebih penting daripada belajar sendirian?',
    deskripsi: 'Relasi dan kebersamaan melawan target belajar. Mana yang harus didahulukan?',
    kategori: 'Gaya Hidup', preset: 'SANTAI', pro: 22, kontra: 30,
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Pertemanan yang baik menopang kesehatan mental mahasiswa.', alasan: 'Berbagi cerita bersama teman mengurangi stres. Mahasiswa yang punya dukungan sosial biasanya lebih kuat menghadapi tekanan kuliah.', yakin: 6 },
      { u: 'tia', side: 'kontra', klaim: 'Belajar sendirian membangun disiplin yang tidak bisa ditawar.', alasan: 'Ujian dikerjakan sendiri, jadi kebiasaan belajar mandiri tetap menjadi kunci. Kebersamaan baiknya mengisi waktu luang.', yakin: 8 },
    ],
    rebuttals: [],
  },
];


// ---------------------------------------------------------------- argumen tambahan topik resmi
// Dipasangkan ke topik resmi berdasarkan judul, supaya SEMUA topik (termasuk yang tampil di hari
// mendatang) sudah punya argumen dan sanggahan saat demo.

const EXTRA = {
  'Bolehkah mahasiswa membuka HP saat ujian open book?': {
    args: [
      { u: 'hafiz', side: 'pro', klaim: 'Di era sekarang HP adalah alat belajar yang sah.', alasan: 'Informasi bisa dicari dalam hitungan detik. Ujian open book seharusnya menguji kemampuan menalar, bukan mengingat.', yakin: 8 },
      { u: 'tia', side: 'pro', klaim: 'Melarang HP sulit diawasi, lebih baik soalnya yang diperbaiki.', alasan: 'Daripada sibuk melarang, dosen bisa membuat soal analisis yang jawabannya tidak bisa ditemukan begitu saja di internet.', yakin: 6 },
      { u: 'rina', side: 'kontra', klaim: 'Membuka HP membuka peluang menyontek.', alasan: 'Lewat HP mahasiswa bisa bertanya ke teman atau memakai alat bantu jawaban, sehingga ujian kehilangan keadilannya.', yakin: 10 },
    ],
    rebuttals: [
      { on: 0, u: 'rina', isi: 'Alat memang berguna, tetapi tanpa pengawasan ketat ujian jadi tidak adil bagi yang mematuhi aturan.' },
    ],
  },
  'Nonton film lebih seru di bioskop daripada di rumah?': {
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Layar besar dan suara bioskop tidak tertandingi.', alasan: 'Pengalaman menonton bersama banyak orang dengan audio dan layar raksasa membuat film terasa lebih hidup dan menegangkan.', yakin: 9 },
      { u: 'nisa', side: 'pro', klaim: 'Bioskop memaksa kita fokus tanpa gangguan.', alasan: 'Di rumah kita mudah teralihkan oleh HP dan pekerjaan. Di bioskop, kita benar-benar hanya menonton.', yakin: 5 },
      { u: 'dina_k', side: 'kontra', klaim: 'Menonton di rumah lebih hemat dan nyaman.', alasan: 'Tidak perlu tiket mahal dan perjalanan. Kita bisa berhenti sejenak, mengulang adegan, dan makan dengan santai.', yakin: 12 },
    ],
    rebuttals: [
      { on: 0, u: 'dina_k', isi: 'Pengalaman bioskop memang hebat, tetapi tidak sebanding dengan harga tiket dan makanan jika sering menonton.' },
    ],
  },
  'Haruskah skripsi bisa diganti proyek atau portofolio?': {
    args: [
      { u: 'arif', side: 'pro', klaim: 'Proyek nyata lebih menunjukkan kemampuan.', alasan: 'Portofolio proyek memperlihatkan keterampilan yang langsung dipakai di dunia kerja, dibanding laporan tertulis yang jarang dibaca.', yakin: 8 },
      { u: 'rina', side: 'pro', klaim: 'Tidak semua jurusan cocok dengan skripsi.', alasan: 'Bidang kreatif dan teknis lebih tepat dinilai lewat karya. Skripsi bisa menjadi formalitas yang justru menghambat kelulusan.', yakin: 7 },
      { u: 'hafiz', side: 'kontra', klaim: 'Skripsi melatih berpikir ilmiah dan menulis.', alasan: 'Menyusun skripsi mengajarkan metode penelitian, argumentasi, dan ketekunan yang tidak selalu didapat dari proyek biasa.', yakin: 11 },
    ],
    rebuttals: [
      { on: 0, u: 'hafiz', isi: 'Proyek bisa dikerjakan dengan bantuan banyak pihak, sedangkan skripsi memastikan kemampuan analisis tiap mahasiswa.' },
    ],
  },
  'Haruskah nilai tugas kelompok diberikan per orang?': {
    args: [
      { u: 'tia', side: 'pro', klaim: 'Penilaian per orang lebih adil bagi yang bekerja keras.', alasan: 'Dalam kerja kelompok sering ada anggota yang bekerja lebih banyak. Nilai individu memastikan usaha setiap orang dihargai sesuai kontribusinya.', yakin: 14 },
      { u: 'nisa', side: 'pro', klaim: 'Nilai bersama membuat sebagian orang menumpang usaha teman.', alasan: 'Tanpa penilaian pribadi, anggota yang pasif tetap mendapat nilai sama. Ini membuat motivasi kelompok turun dan menimbulkan kekesalan.', yakin: 8 },
      { u: 'hafiz', side: 'kontra', klaim: 'Nilai kelompok melatih tanggung jawab bersama.', alasan: 'Dunia kerja menilai hasil tim. Belajar saling menutup kekurangan dan berbagi beban adalah bagian dari tujuan tugas kelompok.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'hafiz', isi: 'Menilai per orang itu sulit dan bisa subjektif. Siapa yang menentukan siapa yang bekerja paling keras?' },
    ],
  },
  'Apakah kuliah pagi lebih baik daripada kuliah sore?': {
    args: [
      { u: 'rina', side: 'pro', klaim: 'Kuliah pagi memanfaatkan otak yang masih segar.', alasan: 'Di pagi hari kita belum lelah oleh aktivitas lain, sehingga lebih mudah menyerap materi baru. Sore sering diwarnai rasa kantuk setelah makan siang.', yakin: 12 },
      { u: 'arif', side: 'pro', klaim: 'Jadwal pagi menyisakan sore untuk kegiatan lain.', alasan: 'Selesai kuliah lebih awal, mahasiswa punya waktu untuk organisasi, bekerja paruh waktu, atau beristirahat tanpa terburu-buru.', yakin: 7 },
      { u: 'rafi', side: 'kontra', klaim: 'Tidak semua orang siap berangkat pagi-pagi.', alasan: 'Mahasiswa yang kosnya jauh atau tidurnya larut sering terlambat dan mengantuk di kelas. Kuliah sore memberi waktu persiapan yang lebih longgar.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Kesegaran pagi tidak berlaku untuk semua orang. Ada yang justru baru fokus menjelang siang.' },
    ],
  },
  'Haruskah pengumuman tugas dosen lewat satu platform saja?': {
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Satu platform mencegah informasi tercecer.', alasan: 'Kalau pengumuman tersebar di grup WhatsApp, email, dan e-learning, mahasiswa mudah ketinggalan. Satu pintu membuat semua orang melihat info yang sama.', yakin: 11 },
      { u: 'dina_k', side: 'pro', klaim: 'Dosen jadi lebih mudah mengelola tugas.', alasan: 'Pengumuman, pengumpulan, dan nilai di satu tempat menghemat waktu dosen dan mengurangi pertanyaan yang sama berulang kali.', yakin: 6 },
      { u: 'tia', side: 'kontra', klaim: 'Setiap dosen punya cara kerja yang berbeda.', alasan: 'Memaksa satu platform bisa menyulitkan dosen yang terbiasa dengan alat lain. Fleksibilitas sering lebih penting daripada keseragaman.', yakin: 5 },
    ],
    rebuttals: [
      { on: 0, u: 'tia', isi: 'Informasi tercecer lebih karena kebiasaan, bukan jumlah platform. Aturan yang jelas bisa menyelesaikannya tanpa memaksa satu alat.' },
    ],
  },
  'Apakah ujian lisan lebih adil daripada ujian tertulis?': {
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Ujian lisan menguji pemahaman, bukan hafalan.', alasan: 'Dosen bisa menggali jawaban lewat pertanyaan lanjutan, sehingga mahasiswa yang benar-benar paham sulit tertutupi oleh yang hanya menghafal.', yakin: 10 },
      { u: 'hafiz', side: 'pro', klaim: 'Ujian lisan sulit dicontek.', alasan: 'Karena jawabannya langsung diucapkan di depan penguji, peluang berbuat curang jauh lebih kecil dibanding ujian tertulis.', yakin: 6 },
      { u: 'nisa', side: 'kontra', klaim: 'Ujian lisan membuat mahasiswa yang gugup dirugikan.', alasan: 'Tekanan berbicara di depan penguji bisa membuat orang yang paham tetap blank. Ujian tertulis memberi ruang berpikir yang lebih tenang.', yakin: 13 },
    ],
    rebuttals: [
      { on: 0, u: 'nisa', isi: 'Pertanyaan lanjutan memang menggali, tetapi hasilnya sangat bergantung pada suasana hati penguji dan sulit distandarkan.' },
    ],
  },
  'Apakah buku cetak masih lebih baik daripada e-book?': {
    args: [
      { u: 'tia', side: 'pro', klaim: 'Membaca di kertas lebih nyaman untuk mata.', alasan: 'Layar mengeluarkan cahaya yang cepat melelahkan mata, sedangkan kertas lebih tenang untuk dibaca berjam-jam.', yakin: 7 },
      { u: 'rina', side: 'pro', klaim: 'Buku cetak minim gangguan notifikasi.', alasan: 'Saat memegang buku, kita tidak tergoda membuka aplikasi lain. Fokus membaca jadi lebih terjaga.', yakin: 9 },
      { u: 'arif', side: 'kontra', klaim: 'E-book bisa membawa ratusan judul sekaligus.', alasan: 'Satu perangkat memuat seluruh perpustakaan, lengkap dengan fitur cari kata dan catatan. Praktis untuk mahasiswa yang sering berpindah tempat.', yakin: 12 },
    ],
    rebuttals: [
      { on: 0, u: 'arif', isi: 'Banyak perangkat kini punya layar tinta elektronik yang nyaman di mata seperti kertas, jadi alasan itu mulai tidak relevan.' },
    ],
  },
  'Haruskah notifikasi HP dimatikan saat belajar?': {
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'Satu notifikasi bisa memecah fokus belasan menit.', alasan: 'Setelah terganggu, otak butuh waktu untuk kembali pada materi. Mematikan notifikasi melindungi waktu belajar yang berharga.', yakin: 15 },
      { u: 'nisa', side: 'pro', klaim: 'Notifikasi memancing kebiasaan mengecek HP.', alasan: 'Bunyi atau getar kecil saja membuat tangan refleks meraih HP. Tanpa notifikasi, godaan itu hilang.', yakin: 8 },
      { u: 'hafiz', side: 'kontra', klaim: 'Sebagian notifikasi memang penting.', alasan: 'Kabar dari dosen atau keluarga bisa datang kapan saja. Mematikan semua notifikasi berisiko melewatkan informasi mendesak.', yakin: 6 },
    ],
    rebuttals: [
      { on: 0, u: 'hafiz', isi: 'Cukup aktifkan mode fokus yang hanya mengizinkan kontak penting. Tidak perlu mematikan semuanya.' },
    ],
  },
  'Apakah belajar coding otodidak lebih baik daripada kelas formal?': {
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Otodidak bisa disesuaikan dengan kecepatan sendiri.', alasan: 'Kita bebas mengulang materi sulit dan melewati yang sudah dikuasai. Sumber belajar gratis tersedia dalam jumlah besar.', yakin: 9 },
      { u: 'tia', side: 'pro', klaim: 'Belajar sambil membuat proyek nyata lebih cepat paham.', alasan: 'Otodidak biasanya langsung praktik membuat aplikasi, sehingga keterampilan terasah lebih cepat dibanding hanya mendengar teori.', yakin: 7 },
      { u: 'rina', side: 'kontra', klaim: 'Kelas formal memberi dasar yang terstruktur.', alasan: 'Kurikulum yang tersusun menjamin konsep penting seperti algoritma dan struktur data tidak terlewat, dan ada dosen yang mengoreksi kesalahan.', yakin: 12 },
    ],
    rebuttals: [
      { on: 0, u: 'rina', isi: 'Kecepatan sendiri sering berarti melewatkan dasar yang membosankan tapi penting. Akibatnya banyak kebiasaan buruk baru terasa belakangan.' },
    ],
  },
  'Apakah media sosial lebih banyak manfaat daripada mudaratnya?': {
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'Media sosial membuka akses informasi dan peluang.', alasan: 'Dari belajar keterampilan baru sampai mencari pekerjaan, banyak peluang datang lewat jejaring yang dibangun di media sosial.', yakin: 11 },
      { u: 'arif', side: 'pro', klaim: 'Media sosial membantu usaha kecil berkembang.', alasan: 'Pelaku UMKM bisa menjangkau pembeli di luar kotanya tanpa modal besar untuk iklan, termasuk usaha kuliner dan kopi di Aceh.', yakin: 8 },
      { u: 'nisa', side: 'kontra', klaim: 'Media sosial mendorong perbandingan yang merugikan.', alasan: 'Melihat sorotan terbaik hidup orang lain bisa menurunkan rasa percaya diri dan memicu cemas, terutama di kalangan mahasiswa.', yakin: 10 },
    ],
    rebuttals: [
      { on: 0, u: 'nisa', isi: 'Peluang memang ada, tetapi waktu yang hilang untuk menggulir layar sering lebih besar daripada manfaat yang didapat.' },
    ],
  },
  'Apakah mode gelap lebih nyaman daripada mode terang?': {
    args: [
      { u: 'hafiz', side: 'pro', klaim: 'Mode gelap lebih lembut di mata saat malam.', alasan: 'Layar yang tidak terlalu terang mengurangi silau di ruangan redup, sehingga mata tidak cepat lelah.', yakin: 6 },
      { u: 'rafi', side: 'pro', klaim: 'Mode gelap menghemat baterai pada layar OLED.', alasan: 'Piksel hitam pada layar OLED tidak menyala, jadi konsumsi daya turun, terutama saat dipakai lama.', yakin: 8 },
      { u: 'tia', side: 'kontra', klaim: 'Teks di mode terang lebih mudah dibaca di siang hari.', alasan: 'Di tempat terang, tulisan gelap di latar putih lebih kontras dan jelas. Mode gelap bisa membuat tulisan tampak berpendar.', yakin: 5 },
    ],
    rebuttals: [
      { on: 1, u: 'tia', isi: 'Hemat baterai hanya berlaku untuk layar OLED. Banyak HP masih memakai layar LCD yang tidak terpengaruh.' },
    ],
  },
  'Haruskah mahasiswa mulai berinvestasi sejak kuliah?': {
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Mulai lebih awal memberi waktu lebih panjang untuk tumbuh.', alasan: 'Meski nominalnya kecil, investasi sejak kuliah memanfaatkan waktu bertahun-tahun sehingga hasilnya bisa jauh lebih besar kelak.', yakin: 10 },
      { u: 'dina_k', side: 'pro', klaim: 'Berinvestasi melatih literasi keuangan.', alasan: 'Belajar mengelola risiko dan uang sejak dini membuat mahasiswa lebih bijak mengambil keputusan finansial setelah lulus.', yakin: 7 },
      { u: 'arif', side: 'kontra', klaim: 'Mahasiswa sebaiknya mengutamakan kebutuhan pokok dulu.', alasan: 'Uang saku yang terbatas lebih baik dipakai untuk biaya hidup dan kuliah. Investasi tanpa pengetahuan cukup berisiko menimbulkan kerugian.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'arif', isi: 'Waktu panjang memang membantu, tetapi hanya jika uangnya benar-benar sisa dan bukan dipaksakan dari kebutuhan sehari-hari.' },
    ],
  },
  'Apakah tinggal di kos lebih baik daripada bersama orang tua?': {
    args: [
      { u: 'rina', side: 'pro', klaim: 'Kos melatih kemandirian.', alasan: 'Mengatur uang, makan, dan waktu sendiri membuat mahasiswa lebih dewasa dan siap menghadapi kehidupan setelah lulus.', yakin: 9 },
      { u: 'tia', side: 'pro', klaim: 'Kos dekat kampus menghemat waktu perjalanan.', alasan: 'Tidak perlu menempuh jarak jauh setiap hari, sehingga waktu dan tenaga bisa dipakai untuk belajar dan kegiatan kampus.', yakin: 6 },
      { u: 'hafiz', side: 'kontra', klaim: 'Tinggal bersama orang tua jauh lebih hemat.', alasan: 'Biaya sewa, makan, dan listrik bisa ditekan, sehingga uang kuliah dan kebutuhan lain lebih terjaga.', yakin: 12 },
    ],
    rebuttals: [
      { on: 0, u: 'hafiz', isi: 'Kemandirian juga bisa dilatih di rumah lewat berbagi tugas, tanpa harus menanggung biaya sewa setiap bulan.' },
    ],
  },
  'Apakah olahraga pagi lebih baik daripada olahraga sore?': {
    args: [
      { u: 'arif', side: 'pro', klaim: 'Olahraga pagi memulai hari dengan energi.', alasan: 'Aktivitas fisik di pagi hari melancarkan peredaran darah dan membuat tubuh terasa lebih bugar sepanjang hari.', yakin: 7 },
      { u: 'nisa', side: 'pro', klaim: 'Udara pagi lebih segar dan sejuk.', alasan: 'Polusi dan suhu biasanya lebih rendah di pagi hari, sehingga olahraga di luar ruangan terasa lebih nyaman.', yakin: 5 },
      { u: 'rafi', side: 'kontra', klaim: 'Tubuh lebih siap berolahraga di sore hari.', alasan: 'Otot sudah hangat setelah beraktivitas seharian sehingga performa umumnya lebih baik dan risiko cedera lebih kecil.', yakin: 8 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Energi pagi bergantung pada tidur semalam. Bagi yang sering begadang, olahraga pagi justru terasa berat.' },
    ],
  },
  'Apakah memasak sendiri lebih hemat daripada membeli makan?': {
    args: [
      { u: 'dina_k', side: 'pro', klaim: 'Bahan masakan biasanya lebih murah per porsi.', alasan: 'Dengan belanja bahan sendiri, satu kali masak bisa menjadi beberapa porsi yang jauh lebih murah dibanding membeli satu per satu.', yakin: 10 },
      { u: 'hafiz', side: 'pro', klaim: 'Memasak sendiri lebih terkontrol gizinya.', alasan: 'Kita bisa mengatur bahan, gula, dan minyak sendiri, sehingga makanan lebih sehat dibanding makanan jajanan.', yakin: 6 },
      { u: 'rina', side: 'kontra', klaim: 'Memasak menyita waktu dan tenaga.', alasan: 'Belanja, memasak, dan mencuci peralatan memakan waktu yang bagi mahasiswa sibuk bisa dipakai untuk belajar atau beristirahat.', yakin: 8 },
    ],
    rebuttals: [
      { on: 0, u: 'rina', isi: 'Hemat hanya kalau bahan habis terpakai. Kalau sering terbuang atau hanya memasak untuk satu orang, selisihnya bisa kecil.' },
    ],
  },
  'Apakah game online termasuk hiburan yang sehat?': {
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Game online menjadi sarana melepas penat.', alasan: 'Bermain bersama teman setelah belajar membantu menurunkan stres dan mempererat pertemanan, selama dimainkan secukupnya.', yakin: 9 },
      { u: 'tia', side: 'pro', klaim: 'Game melatih kerja sama dan strategi.', alasan: 'Banyak game tim menuntut komunikasi, pembagian peran, dan pengambilan keputusan cepat yang berguna di kehidupan nyata.', yakin: 7 },
      { u: 'nisa', side: 'kontra', klaim: 'Game online mudah membuat lupa waktu.', alasan: 'Sistem hadiah dan permainan tanpa akhir mendorong orang bermain berjam-jam, mengorbankan tidur dan waktu belajar.', yakin: 12 },
    ],
    rebuttals: [
      { on: 0, u: 'nisa', isi: 'Melepas penat itu baik, tetapi batas waktunya sering kabur. Banyak yang niatnya satu jam berakhir sampai dini hari.' },
    ],
  },
  'Apakah membaca buku cetak lebih menyenangkan daripada di aplikasi?': {
    args: [
      { u: 'arif', side: 'pro', klaim: 'Membalik halaman memberi pengalaman membaca yang khas.', alasan: 'Sensasi memegang buku dan mencium aroma kertas membuat membaca terasa lebih personal dan menyenangkan.', yakin: 6 },
      { u: 'dina_k', side: 'pro', klaim: 'Buku cetak bisa dikoleksi dan dipamerkan.', alasan: 'Rak buku yang terisi menjadi kebanggaan tersendiri, dan buku bisa dipinjamkan atau diwariskan ke orang lain.', yakin: 5 },
      { u: 'rina', side: 'kontra', klaim: 'Aplikasi memudahkan membaca di mana saja.', alasan: 'Cukup membuka HP, kita bisa melanjutkan bacaan di perjalanan atau saat antre tanpa membawa buku tebal.', yakin: 9 },
    ],
    rebuttals: [
      { on: 0, u: 'rina', isi: 'Sensasi kertas memang menarik, tetapi bagi banyak orang kemudahan akses lebih menentukan apakah mereka benar-benar membaca.' },
    ],
  },
  'Haruskah Rumoh Aceh tetap dilestarikan sebagai rumah tinggal?': {
    args: [
      { u: 'nisa', side: 'pro', klaim: 'Rumoh Aceh hidup karena dihuni, bukan dipajang.', alasan: 'Rumah adat yang ditinggali tetap terawat dan menjaga tradisi membangun, sedangkan bangunan kosong cepat rusak.', yakin: 13 },
      { u: 'hafiz', side: 'pro', klaim: 'Rumoh Aceh cocok dengan iklim dan alam kita.', alasan: 'Rumah panggung dengan sirkulasi udara yang baik terbukti nyaman dan tahan kondisi lingkungan, termasuk saat banjir.', yakin: 9 },
      { u: 'arif', side: 'kontra', klaim: 'Rumah modern lebih praktis dan aman.', alasan: 'Kebutuhan ruang, listrik, dan sanitasi masa kini sulit dipenuhi rumah adat tanpa perubahan besar yang mengurangi keasliannya.', yakin: 7 },
    ],
    rebuttals: [
      { on: 0, u: 'arif', isi: 'Melestarikan sebagai tempat tinggal membebani pemilik dengan biaya perawatan tinggi. Tanpa dukungan dana, banyak yang akhirnya menjualnya.' },
    ],
  },
  'Apakah naik angkutan umum lebih baik daripada motor pribadi di Banda Aceh?': {
    args: [
      { u: 'rina', side: 'pro', klaim: 'Angkutan umum mengurangi kemacetan dan polusi.', alasan: 'Satu kendaraan bisa mengangkut banyak orang sehingga jalan lebih lengang dan udara kota lebih bersih.', yakin: 8 },
      { u: 'dina_k', side: 'pro', klaim: 'Naik angkutan umum lebih hemat bagi mahasiswa.', alasan: 'Ongkosnya lebih murah daripada membeli bensin, perawatan, dan pajak kendaraan pribadi setiap bulan.', yakin: 6 },
      { u: 'rafi', side: 'kontra', klaim: 'Motor pribadi lebih fleksibel dan tepat waktu.', alasan: 'Jadwal dan rute angkutan umum di kota ini masih terbatas, sehingga motor jauh lebih praktis untuk mengejar jam kuliah.', yakin: 14 },
    ],
    rebuttals: [
      { on: 2, u: 'dina_k', isi: 'Keterbatasan rute memang nyata, tetapi bisa membaik kalau semakin banyak orang memakainya dan dukungan pemerintah meningkat.' },
    ],
  },
  'Apakah Sabang lebih menarik daripada Takengon untuk liburan?': {
    args: [
      { u: 'tia', side: 'pro', klaim: 'Sabang menawarkan laut dan pantai yang jernih.', alasan: 'Snorkeling, menyelam, dan Tugu Nol Kilometer menjadikan Sabang destinasi yang unik dan tidak ada duanya di Indonesia.', yakin: 9 },
      { u: 'hafiz', side: 'pro', klaim: 'Suasana pulau membuat liburan terasa jauh dari rutinitas.', alasan: 'Perjalanan dengan kapal dan suasana tenang pulau memberi pengalaman berlibur yang berbeda dari kota.', yakin: 5 },
      { u: 'nisa', side: 'kontra', klaim: 'Takengon punya udara sejuk dan pemandangan danau.', alasan: 'Danau Laut Tawar, kebun kopi Gayo, dan udara dataran tinggi cocok untuk bersantai sambil menikmati kopi khas.', yakin: 11 },
    ],
    rebuttals: [
      { on: 0, u: 'nisa', isi: 'Laut memang indah, tetapi cuaca dan jadwal kapal ke Sabang sering membuat rencana berubah. Takengon bisa dicapai lewat darat.' },
    ],
  },
  'Apakah kopi saring khas Aceh lebih nikmat daripada kopi espresso?': {
    args: [
      { u: 'rafi', side: 'pro', klaim: 'Kopi saring menghasilkan rasa yang kaya dan lembut.', alasan: 'Seduhan dengan kain saring menyisakan aroma dan body yang khas, dinikmati santai sambil mengobrol di warung kopi.', yakin: 10 },
      { u: 'dina_k', side: 'pro', klaim: 'Kopi saring adalah identitas kopi Aceh.', alasan: 'Menikmatinya berarti ikut melestarikan tradisi minum kopi yang sudah ada turun-temurun di tanah ini.', yakin: 8 },
      { u: 'arif', side: 'kontra', klaim: 'Espresso menawarkan rasa yang lebih pekat dan kompleks.', alasan: 'Tekanan tinggi pada mesin espresso mengekstrak minyak dan aroma yang berbeda, memberi karakter yang tidak ada pada seduhan saring.', yakin: 6 },
    ],
    rebuttals: [
      { on: 1, u: 'arif', isi: 'Tradisi memang berharga, tetapi rasa tidak seharusnya dinilai dari tradisinya saja. Espresso juga bagian dari kopi hari ini.' },
    ],
  },
  'Apakah festival kuliner Aceh perlu digelar tiap bulan?': {
    args: [
      { u: 'rina', side: 'pro', klaim: 'Festival rutin mengangkat usaha kuliner lokal.', alasan: 'Pelaku usaha kecil mendapat tempat berjualan dan pelanggan baru, sehingga ekonomi daerah ikut bergerak setiap bulan.', yakin: 9 },
      { u: 'nisa', side: 'pro', klaim: 'Festival menjadi daya tarik wisata.', alasan: 'Wisatawan datang untuk mencicipi hidangan khas seperti mi Aceh dan kuah beulangong, yang menambah citra Aceh.', yakin: 7 },
      { u: 'tia', side: 'kontra', klaim: 'Terlalu sering justru mengurangi daya tarik.', alasan: 'Acara yang terlalu sering bisa terasa biasa saja dan menguras tenaga serta biaya penyelenggara dan pedagang.', yakin: 5 },
    ],
    rebuttals: [
      { on: 0, u: 'tia', isi: 'Pedagang kecil kadang merugi karena biaya sewa lapak dan persiapan, sedangkan pembelinya tidak selalu ramai setiap bulan.' },
    ],
  },
};

// ---------------------------------------------------------------- membangun dokumen

const docs = []; // { path, data }
const summary = { official: 0, user: 0, args: 0, rebuttals: 0, participants: 0 };

function buildTopic(def, idx) {
  const preset = PRESETS[def.preset];
  const quota = def.batas || preset;
  const args = def.args || [];
  const rebuttals = def.rebuttals || [];

  const authors = {};
  args.forEach((a) => {
    authors[a.u] = authors[a.u] || { side: a.side, args: 0, rebuttals: 0, joined: def.dibuat };
    authors[a.u].args += 1;
  });
  rebuttals.forEach((r) => {
    if (!authors[r.u]) throw new Error(`${def.id}: penyanggah ${r.u} belum menjadi peserta`);
    authors[r.u].rebuttals += 1;
  });

  const topicData = {
    judul: def.judul,
    deskripsi: def.deskripsi,
    kategori: def.kategori,
    pembuatId: def.pembuatId,
    pembuatNama: def.pembuatNama,
    tipe: def.tipe,
    tanggalTampil: def.tanggalTampil,
    tanggalTutup: def.tanggalTutup,
    status: def.tanggalTutup > NOW ? 'aktif' : 'selesai',
    jumlahPro: def.pro !== undefined ? def.pro : args.length ? randVotes() : 0,
    jumlahKontra: def.kontra !== undefined ? def.kontra : args.length ? randVotes() : 0,
    preset: def.preset,
    batasPeserta: quota.peserta,
    batasArgumen: quota.argumen,
    batasSanggahan: quota.sanggahan,
    jumlahPeserta: def.peserta !== undefined ? def.peserta : Object.keys(authors).length,
    dibuat: def.dibuat,
    seed: true,
  };
  docs.push({ path: `topics/${def.id}`, data: topicData });

  const argIds = [];
  args.forEach((a, i) => {
    const user = USERS[a.u];
    const dibuat = Math.min(NOW - 60 * 1000, def.dibuat + (i + 1) * 17 * 60 * 1000);
    const argId = `a${i + 1}`;
    argIds.push({ id: argId, side: a.side, dibuat });
    docs.push({
      path: `topics/${def.id}/arguments/${argId}`,
      data: {
        penulisId: user.id,
        penulisNama: user.nama,
        sisi: a.side,
        klaim: a.klaim,
        alasan: a.alasan,
        sumber: a.sumber || '',
        jumlahMeyakinkan: a.yakin,
        dibuat,
      },
    });
    summary.args += 1;
  });

  rebuttals.forEach((r, j) => {
    const target = argIds[r.on];
    if (!target) throw new Error(`${def.id}: sanggahan merujuk argumen ${r.on} yang tidak ada`);
    const user = USERS[r.u];
    const side = authors[r.u].side;
    if (side === target.side) {
      throw new Error(`${def.id}: ${r.u} (${side}) menyanggah argumen sisi yang sama`);
    }
    docs.push({
      path: `topics/${def.id}/arguments/${target.id}/rebuttals/r${j + 1}`,
      data: {
        penulisId: user.id,
        penulisNama: user.nama,
        sisi: side,
        isi: r.isi,
        dibuat: Math.min(NOW - 30 * 1000, target.dibuat + (j + 1) * 25 * 60 * 1000),
      },
    });
    summary.rebuttals += 1;
  });

  Object.entries(authors).forEach(([name, info]) => {
    docs.push({
      path: `topics/${def.id}/participants/${USERS[name].id}`,
      data: {
        sisi: info.side,
        jumlahArgumen: info.args,
        jumlahSanggahan: info.rebuttals,
        waktuGabung: Math.min(NOW - 60 * 1000, def.dibuat + 17 * 60 * 1000),
      },
    });
    summary.participants += 1;
  });

  validate(def, topicData, args, rebuttals, authors, quota);
}

function validate(def, topic, args, rebuttals, authors, quota) {
  const fail = (msg) => {
    throw new Error(`${def.id}: ${msg}`);
  };
  if (topic.judul.length < 5 || topic.judul.length > 100) fail('judul harus 5-100 karakter');
  if (topic.deskripsi.length < 10 || topic.deskripsi.length > 500) fail('deskripsi harus 10-500 karakter');
  args.forEach((a, i) => {
    if (a.klaim.length < 10 || a.klaim.length > 150) fail(`klaim #${i + 1} harus 10-150 karakter`);
    if (a.alasan.length < 20 || a.alasan.length > 600) fail(`alasan #${i + 1} harus 20-600 karakter`);
    if ((a.sumber || '').length > 200) fail(`sumber #${i + 1} maksimal 200 karakter`);
  });
  rebuttals.forEach((r, i) => {
    if (r.isi.length < 10 || r.isi.length > 400) fail(`sanggahan #${i + 1} harus 10-400 karakter`);
  });
  Object.entries(authors).forEach(([name, info]) => {
    if (info.args > quota.argumen) fail(`${name} melebihi jatah argumen`);
    if (info.rebuttals > quota.sanggahan) fail(`${name} melebihi jatah sanggahan`);
  });
  const sides = new Set(args.map((a) => a.side));
  if (args.length && sides.size < 2) fail('sebaiknya ada argumen dari kedua sisi');
  if (quota.peserta > 0 && topic.jumlahPeserta > quota.peserta) fail('jumlahPeserta melebihi kuota');
}

// topik resmi
OFFICIAL.forEach((def, i) => {
  const offset = i - 9; // indeks 9 = hari ini
  const date = dayWithOffset(offset);
  const id = `seed-o${String(i + 1).padStart(2, '0')}`;
  buildTopic(
    {
      ...def,
      ...(EXTRA[def.judul] || {}),
      id,
      pembuatId: 'admin',
      pembuatNama: 'AdaSudut',
      tipe: 'resmi',
      tanggalTampil: ymd(date),
      tanggalTutup: endOfDay(date),
      dibuat: sixAm(date),
    },
    i
  );
  summary.official += 1;
});

// topik buatan pengguna
USER_TOPICS.forEach((def, i) => {
  const creator = USERS[def.pembuat];
  buildTopic(
    {
      ...def,
      id: `seed-u${String(i + 1).padStart(2, '0')}`,
      pembuatId: creator.id,
      pembuatNama: creator.nama,
      tipe: 'pengguna',
      tanggalTampil: '',
      tanggalTutup: NOW + def.tutup * HOUR,
      dibuat: NOW - def.jam * HOUR,
    },
    i
  );
  summary.user += 1;
});


// ---------------------------------------------------------------- aktivitas akun demo (--me=email)
// Membuat akunmu tampak sudah aktif: argumen di beberapa hari berturut-turut (streak), sanggahan,
// penilaian "Meyakinkan", dan dua topik buatan sendiri. Semua dibuat sebagai data contoh.

const ME_TOPICS = [
  {
    jam: 20, tutup: 28,
    judul: 'Haruskah kampus menyediakan ruang belajar 24 jam?',
    deskripsi: 'Perpustakaan biasanya tutup sore hari. Perlukah ada ruang belajar yang selalu terbuka, terutama saat masa ujian?',
    kategori: 'Kampus', preset: 'STANDAR', pro: 58, kontra: 31,
    args: [
      { u: 'hafiz', side: 'pro', klaim: 'Mahasiswa butuh tempat belajar saat malam.', alasan: 'Banyak mahasiswa baru bisa fokus menjelang tengah malam. Ruang belajar yang buka 24 jam menjawab kebutuhan itu tanpa harus ke warung kopi.', yakin: 9 },
      { u: 'dina_k', side: 'pro', klaim: 'Ruang belajar 24 jam mendukung masa ujian.', alasan: 'Saat ujian dekat, jam perpustakaan reguler sering tidak cukup. Ruang yang selalu terbuka mengurangi tekanan dan memberi pilihan tempat belajar.', yakin: 6 },
      { u: 'rafi', side: 'kontra', klaim: 'Biaya operasional dan keamanannya besar.', alasan: 'Listrik, petugas jaga, dan keamanan malam hari membutuhkan anggaran yang tidak kecil. Dana itu bisa dipakai untuk memperbaiki koleksi buku.', yakin: 7 },
    ],
    rebuttals: [
      { on: 0, u: 'rafi', isi: 'Kebutuhan malam bisa dipenuhi dengan jam buka diperpanjang sampai tengah malam, tidak perlu 24 jam penuh.' },
    ],
  },
  {
    jam: 72, tutup: -24,
    judul: 'Apakah belajar kelompok lebih efektif daripada belajar sendirian?',
    deskripsi: 'Berdiskusi bersama teman atau menyendiri dengan catatan sendiri: mana yang membuat materi lebih cepat masuk?',
    kategori: 'Gaya Hidup', preset: 'SANTAI', pro: 44, kontra: 38,
    args: [
      { u: 'rina', side: 'pro', klaim: 'Belajar kelompok membuat materi lebih mudah dipahami.', alasan: 'Menjelaskan materi ke teman memaksa kita benar-benar paham, dan teman bisa menutup bagian yang kita lewatkan.', yakin: 8 },
      { u: 'hafiz', side: 'pro', klaim: 'Teman belajar menjaga semangat tetap tinggi.', alasan: 'Saat malas, ajakan teman membuat kita tetap duduk dan mengerjakan. Target bersama terasa lebih ringan daripada target sendirian.', yakin: 5 },
      { u: 'dina_k', side: 'kontra', klaim: 'Belajar sendiri lebih fokus dan sesuai ritme.', alasan: 'Di kelompok sering terjadi mengobrol di luar topik. Sendirian, kita menentukan sendiri tempo dan bagian yang perlu diulang.', yakin: 10 },
    ],
    rebuttals: [
      { on: 2, u: 'rina', isi: 'Mengobrol di luar topik bisa dicegah dengan target yang jelas di awal. Fokus kelompok tetap bisa dijaga.' },
    ],
  },
];

// Argumen akun demo di topik yang sudah ada. daysAgo = berapa hari lalu (0 = hari ini).
const ME_ARGS = [
  {
    topic: 'seed-o10', side: 'pro', daysAgo: 0, minutesAgo: 25, yakin: 14, sumber: 'Pengalaman pribadi',
    klaim: 'Absen seharusnya tidak jadi syarat ikut ujian.',
    alasan: 'Kehadiran tidak menjamin pemahaman. Mahasiswa yang menguasai materi lewat belajar mandiri tetap layak ikut ujian, apalagi bila ada alasan yang sah.',
  },
  {
    topic: 'seed-u01', side: 'pro', daysAgo: 0, minutesAgo: 40, yakin: 11,
    klaim: 'Menguasai AI penting, asal disertai sikap kritis.',
    alasan: 'AI mempercepat riset dan menulis, tetapi mahasiswa tetap harus memeriksa hasilnya. Kemampuan memakainya dengan bijak layak menjadi bekal wajib.',
  },
  {
    topic: 'seed-u04', side: 'pro', daysAgo: 0, minutesAgo: 70, yakin: 6,
    klaim: 'Magang sebaiknya diwajibkan dengan pendampingan kampus.',
    alasan: 'Jika kampus ikut menyiapkan tempat dan pembimbingnya, magang tidak lagi menjadi beban dan semua mahasiswa mendapat pengalaman yang setara.',
  },
  {
    topic: 'seed-o09', side: 'pro', daysAgo: 1, hour: 19, minute: 20, yakin: 8,
    klaim: 'Portofolio proyek bisa menjadi alternatif yang adil.',
    alasan: 'Asalkan ada rubrik penilaian yang jelas, karya nyata menunjukkan kemampuan yang sama kuatnya dengan skripsi, terutama untuk jurusan teknis dan kreatif.',
  },
  {
    topic: 'seed-o08', side: 'pro', daysAgo: 2, hour: 20, minute: 5, yakin: 5,
    klaim: 'Bioskop memberi pengalaman yang tidak bisa ditiru di rumah.',
    alasan: 'Layar besar, suara menggelegar, dan suasana ramai membuat emosi film terasa lebih kuat, terutama untuk film aksi dan horor.',
  },
  {
    topic: 'seed-o07', side: 'kontra', daysAgo: 3, hour: 16, minute: 40, yakin: 4,
    klaim: 'Untuk membaca dan menulis, suasana hening lebih menolong.',
    alasan: 'Saat mengerjakan tugas yang butuh berpikir mendalam, musik terasa seperti pengganggu halus yang memecah konsentrasi.',
  },
  {
    topic: 'seed-o06', side: 'pro', daysAgo: 4, hour: 15, minute: 15, yakin: 3,
    klaim: 'Warung kopi cocok untuk belajar yang tidak terlalu berat.',
    alasan: 'Untuk mengerjakan tugas ringan atau berdiskusi, suasana santai warung kopi membantu otak tetap rileks dan ide lebih mudah mengalir.',
  },
];

// Sanggahan: dari akun demo ke argumen lawan (on = id argumen), dan dari pengguna contoh ke argumen akun demo.
const ME_REBUTTALS = [
  { topic: 'seed-o10', arg: 'a3', u: 'me', isi: 'Batas absensi justru sering memaksa mahasiswa hadir secara fisik tanpa benar-benar mengikuti kuliah.' },
  { topic: 'seed-o10', arg: 'a4', u: 'me', isi: 'Proses belajar tidak selalu terjadi di kelas. Catatan, rekaman, dan diskusi di luar kelas juga bagian dari proses itu.' },
  { topic: 'seed-u01', arg: 'a3', u: 'me', isi: 'Dasar berpikir kritis bisa dibangun bersamaan dengan belajar memakai AI, tidak harus berurutan.' },
  { topic: 'seed-u04', arg: 'a3', u: 'me', isi: 'Biaya dan kesulitan mencari tempat bisa diatasi kalau kampus menyediakan kerja sama resmi.' },
  { topic: 'seed-o10', arg: 'MY', u: 'rafi', isi: 'Kehadiran memang tidak menjamin paham, tetapi ketidakhadiran juga tidak menjamin. Aturan tetap dibutuhkan sebagai standar.' },
  { topic: 'seed-u01', arg: 'MY', u: 'rafi', isi: 'AI kadang memberi jawaban keliru dengan percaya diri, jadi mewajibkannya bisa menimbulkan ketergantungan.' },
];

function findDoc(path) {
  return docs.find((d) => d.path === path);
}

function localTime(daysAgo, hour, minute) {
  const d = new Date();
  d.setDate(d.getDate() - daysAgo);
  d.setHours(hour, minute, 0, 0);
  return d.getTime();
}

function addMeActivity(me) {
  ME = me;
  USERS.me = me;
  const fail = (msg) => {
    throw new Error(`akun demo: ${msg}`);
  };

  // 1. Dua topik buatan akun demo
  ME_TOPICS.forEach((def, i) => {
    buildTopic(
      {
        ...def,
        id: `seed-m${String(i + 1).padStart(2, '0')}`,
        pembuatId: me.id,
        pembuatNama: me.nama,
        tipe: 'pengguna',
        tanggalTampil: '',
        tanggalTutup: NOW + def.tutup * HOUR,
        dibuat: NOW - def.jam * HOUR,
      },
      i
    );
    summary.user += 1;
  });

  // 2. Argumen akun demo di topik yang sudah ada
  const myArgId = {};
  ME_ARGS.forEach((a) => {
    if (a.klaim.length < 10 || a.klaim.length > 150) fail(`klaim "${a.klaim}" harus 10-150 karakter`);
    if (a.alasan.length < 20 || a.alasan.length > 600) fail(`alasan "${a.klaim}" harus 20-600 karakter`);

    const topicDoc = findDoc(`topics/${a.topic}`);
    if (!topicDoc) fail(`topik ${a.topic} tidak ditemukan`);
    if (findDoc(`topics/${a.topic}/participants/${me.id}`)) fail(`sudah ada peserta di ${a.topic}`);

    const count = docs.filter(
      (d) => d.path.startsWith(`topics/${a.topic}/arguments/`) && d.path.split('/').length === 4
    ).length;
    const argId = `a${count + 1}`;
    myArgId[a.topic] = argId;

    const dibuat = a.daysAgo === 0
      ? NOW - a.minutesAgo * 60 * 1000
      : localTime(a.daysAgo, a.hour, a.minute);
    if (dibuat > NOW - 60 * 1000) fail(`waktu argumen di ${a.topic} ada di masa depan`);

    docs.push({
      path: `topics/${a.topic}/arguments/${argId}`,
      data: {
        penulisId: me.id,
        penulisNama: me.nama,
        sisi: a.side,
        klaim: a.klaim,
        alasan: a.alasan,
        sumber: a.sumber || '',
        jumlahMeyakinkan: a.yakin,
        dibuat,
      },
    });
    docs.push({
      path: `topics/${a.topic}/participants/${me.id}`,
      data: { sisi: a.side, jumlahArgumen: 1, jumlahSanggahan: 0, waktuGabung: dibuat },
    });
    // Suara akun demo sama dengan sisi argumennya, supaya kartu suara langsung menampilkan pilihannya
    docs.push({
      path: `topics/${a.topic}/votes/${me.id}`,
      data: { sisiAwal: a.side, sisiAkhir: a.side, waktu: dibuat - 5 * 60 * 1000 },
    });
    if (a.side === 'pro') topicDoc.data.jumlahPro += 1;
    else topicDoc.data.jumlahKontra += 1;

    topicDoc.data.jumlahPeserta += 1;
    const quota = topicDoc.data.batasPeserta;
    if (quota > 0 && topicDoc.data.jumlahPeserta > quota) fail(`kuota peserta ${a.topic} terlampaui`);
    if (topicDoc.data.batasArgumen < 1) fail(`jatah argumen ${a.topic} nol`);

    summary.args += 1;
    summary.participants += 1;
  });

  // 3. Sanggahan (dari dan ke akun demo)
  ME_REBUTTALS.forEach((r) => {
    const argId = r.arg === 'MY' ? myArgId[r.topic] : r.arg;
    const argDoc = findDoc(`topics/${r.topic}/arguments/${argId}`);
    if (!argDoc) fail(`argumen ${argId} di ${r.topic} tidak ditemukan`);
    if (r.isi.length < 10 || r.isi.length > 400) fail('sanggahan harus 10-400 karakter');

    const user = USERS[r.u];
    const part = findDoc(`topics/${r.topic}/participants/${user.id}`);
    if (!part) fail(`${r.u} belum menjadi peserta ${r.topic}`);
    if (part.data.sisi === argDoc.data.sisi) fail(`${r.u} menyanggah argumen dari sisinya sendiri di ${r.topic}`);

    const topicDoc = findDoc(`topics/${r.topic}`);
    part.data.jumlahSanggahan += 1;
    if (part.data.jumlahSanggahan > topicDoc.data.batasSanggahan) {
      fail(`${r.u} melebihi jatah sanggahan di ${r.topic}`);
    }

    const prefix = `topics/${r.topic}/arguments/${argId}/rebuttals/`;
    const n = docs.filter((d) => d.path.startsWith(prefix)).length;
    docs.push({
      path: `${prefix}r${n + 1}`,
      data: {
        penulisId: user.id,
        penulisNama: user.nama,
        sisi: part.data.sisi,
        isi: r.isi,
        dibuat: Math.min(NOW - 30 * 1000, argDoc.data.dibuat + 25 * 60 * 1000),
      },
    });
    summary.rebuttals += 1;
  });
}

function printMePreview() {
  if (!ME) return;
  const myArgs = docs.filter(
    (d) => d.path.split('/').length === 4 && d.path.includes('/arguments/') && d.data.penulisId === ME.id
  );
  const myTopics = docs.filter(
    (d) => d.path.split('/').length === 2 && d.data.tipe === 'pengguna' && d.data.pembuatId === ME.id
  );
  const convincing = myArgs.reduce((sum, d) => sum + d.data.jumlahMeyakinkan, 0);
  const days = new Set(
    myArgs.map((d) => {
      const x = new Date(d.data.dibuat);
      return new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
    })
  );
  let streak = 0;
  const cursor = new Date();
  cursor.setHours(0, 0, 0, 0);
  while (days.has(cursor.getTime())) {
    streak += 1;
    cursor.setDate(cursor.getDate() - 1);
  }
  const points = myTopics.length * 5 + myArgs.length * 10 + convincing * 3;
  console.log(`\nProfil akun demo (${ME.nama})`);
  console.log(`  Argumen ${myArgs.length} · Topik dibuat ${myTopics.length} · Meyakinkan diterima ${convincing}`);
  console.log(`  Poin ${points} · Level ${Math.floor(points / 100) + 1} · Streak ${streak} hari`);
}

function printLeaderboardPreview() {
  const since = NOW - 7 * DAY;
  const scores = new Map();
  const add = (id, name, pts) => {
    const cur = scores.get(id) || { name, pts: 0 };
    cur.pts += pts;
    scores.set(id, cur);
  };
  docs.forEach((d) => {
    const parts = d.path.split('/');
    if (parts.length === 4 && d.path.includes('/arguments/') && d.data.dibuat >= since) {
      add(d.data.penulisId, d.data.penulisNama, 10 + 3 * d.data.jumlahMeyakinkan);
    }
    if (parts.length === 2 && d.data.tipe === 'pengguna' && d.data.dibuat >= since) {
      add(d.data.pembuatId, d.data.pembuatNama, 5);
    }
  });
  const ranked = [...scores.entries()].sort((a, b) => b[1].pts - a[1].pts);
  console.log('\nPratinjau peringkat minggu ini');
  ranked.slice(0, 6).forEach(([id, s], i) => {
    const me = ME && id === ME.id ? '  <- akun demo' : '';
    console.log(`  ${i + 1}. @${s.name}  ${s.pts} poin${me}`);
  });
  if (ME) {
    const pos = ranked.findIndex(([id]) => id === ME.id);
    if (pos >= 6) console.log(`  ... akun demo di peringkat ${pos + 1}`);
  }
}

// ---------------------------------------------------------------- jalankan

function printSummary() {
  console.log('Ringkasan data contoh');
  console.log(`  Topik resmi        : ${summary.official}`);
  console.log(`  Topik pengguna     : ${summary.user}`);
  console.log(`  Argumen            : ${summary.args}`);
  console.log(`  Sanggahan          : ${summary.rebuttals}`);
  console.log(`  Dokumen peserta    : ${summary.participants}`);
  console.log(`  Total dokumen      : ${docs.length}`);
  const today = ymd(new Date());
  const todayTopic = docs.find((d) => d.data.tipe === 'resmi' && d.data.tanggalTampil === today);
  console.log(`  Topik hari ini (${today}): ${todayTopic ? todayTopic.data.judul : '(tidak ada)'}`);
  const visibleOfficial = docs.filter(
    (d) => d.data.tipe === 'resmi' && d.data.tanggalTampil <= today
  ).length;
  const activeUser = docs.filter(
    (d) => d.data.tipe === 'pengguna' && d.data.status === 'aktif'
  ).length;
  console.log(`  Tampil di app: ${visibleOfficial} topik resmi (sisanya menunggu tanggalnya), ${activeUser} topik pengguna aktif`);
  printMePreview();
  printLeaderboardPreview();
}

async function main() {
  if (DRY) {
    if (ME_ARG) addMeActivity({ id: 'seed_me_placeholder', nama: 'Nahwah Azimah' });
    printSummary();
    console.log('\nMode --dry: tidak ada data yang ditulis.');
    return;
  }

  const admin = require('firebase-admin');
  let serviceAccount;
  try {
    serviceAccount = require('./serviceAccountKey.json');
  } catch (e) {
    console.error('File serviceAccountKey.json tidak ditemukan di folder ini.');
    console.error('Unduh dari Firebase Console > Project settings > Service accounts > Generate new private key.');
    process.exit(1);
  }
  admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });
  const db = admin.firestore();
  console.log(`Proyek: ${serviceAccount.project_id}`);

  if (ME_ARG) {
    const email = ME_ARG.slice('--me='.length).trim();
    const record = await admin.auth().getUserByEmail(email);
    addMeActivity({ id: record.uid, nama: record.displayName || email.split('@')[0] });
    console.log(`Akun demo: ${email} (${record.displayName || 'tanpa nama tampil'})`);
  }

  if (RESET) {
    console.log('\nPERINGATAN: semua dokumen di koleksi "topics" (termasuk topik buatanmu sendiri)');
    console.log('akan dihapus dalam 5 detik. Tekan Ctrl+C untuk membatalkan.');
    await new Promise((resolve) => setTimeout(resolve, 5000));
    await db.recursiveDelete(db.collection('topics'));
    console.log('Koleksi topics dikosongkan.');
  }

  for (let i = 0; i < docs.length; i += 400) {
    const batch = db.batch();
    docs.slice(i, i + 400).forEach((d) => batch.set(db.doc(d.path), d.data));
    await batch.commit();
    console.log(`  Menulis dokumen ${Math.min(i + 400, docs.length)} dari ${docs.length}`);
  }

  console.log('\nSelesai.');
  printSummary();
}

main().catch((e) => {
  console.error('Gagal:', e.message || e);
  process.exit(1);
});
