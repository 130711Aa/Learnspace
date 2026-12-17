export const RELEASE_INFO = {
  version: '2.9.2',
  shortVersion: 'v2.9',
  minAndroid: 'Android 8.0+ (API 26)',
  apkSize: '88 MB',
  apkFilename: 'Learnspace-v2.9.2.apk',
  // Direct binary CDN redirect dari GitHub Releases: klik langsung unduh file .apk tanpa membuka halaman GitHub
  apkDownloadUrl: 'https://github.com/130711Aa/Learnspace/releases/latest/download/app-release.apk',
  githubUrl: 'https://github.com/130711Aa/Learnspace',
};

export const NAV_LINKS = [
  { label: 'Workspace', href: '#workspace' },
  { label: 'Mimo & Lab', href: '#mimo-lab' },
  { label: 'Alur Belajar', href: '#workflow' },
  { label: 'Spesifikasi', href: '#specs' },
] as const;

export interface ConsolidationItem {
  id: string;
  replaces: string;
  module: string;
  summary: string;
  accentHex: string;
}

export const CONSOLIDATION_ITEMS: ConsolidationItem[] = [
  {
    id: 'notes',
    replaces: 'App Catatan & PDF',
    module: 'Stylus Workspace',
    summary: 'Tulis tangan presisi, scribble-to-erase, markup PDF, rumus LaTeX, dan audio kuliah dalam satu kanvas.',
    accentHex: '#09090B',
  },
  {
    id: 'lab',
    replaces: 'Simulator & GeoGebra',
    module: 'Mimo Lab + GeoNix 3D',
    summary: 'Eksperimen fisika interaktif & visualisasi benda putar 3D offline yang bisa langsung ditempel ke catatan.',
    accentHex: '#2563EB',
  },
  {
    id: 'ai',
    replaces: 'Chatbot Terpisah',
    module: 'Mimo AI Companion',
    summary: 'Mimo membaca halaman aktif secara visual, menjelaskan konsep dengan teknik Feynman, dan membuat kartu hafalan.',
    accentHex: '#8B5CF6',
  },
  {
    id: 'planner',
    replaces: 'Kalender & Pomodoro',
    module: 'Planner & Focus',
    summary: 'Jadwal kuliah hasil scan OCR, blok belajar hibrida, Focus Immersion, serta Widget Kalender Mingguan di Home Screen.',
    accentHex: '#10B981',
  },
  {
    id: 'practice',
    replaces: 'Flashcard & Bank Soal',
    module: 'Practice & Insights',
    summary: 'Taksonomi soal Subjek → Topik → Konsep, Collection Bucket, Spaced Repetition, dan Radar Kompetensi.',
    accentHex: '#E11D48',
  },
];

export const MIMO_SIMULATIONS = [
  { id: 'starter_ohm_circuit', title: 'Rangkaian Listrik & Hukum Ohm', topic: 'Fisika · V = I·R', color: '#F59E0B' },
  { id: 'starter_snell_refraction', title: 'Pembiasan Cahaya & Snellius', topic: 'Optik · n₁ sin θ₁ = n₂ sin θ₂', color: '#2563EB' },
  { id: 'starter_friction_inclined_plane', title: 'Gaya Gesek Bidang Miring', topic: 'Mekanika · FBD & Newton', color: '#10B981' },
  { id: 'starter_hooke_spring', title: 'Hukum Hooke & Pegas Harmonik', topic: 'Elastisitas · F = -k Δx', color: '#8B5CF6' },
] as const;

export const WORKSPACE_CHIPS = [
  'Scribble-to-Erase',
  'Penggaris Interaktif',
  'PDF Annotation',
  'LaTeX & DOCX',
  'Audio Lecture Sync',
  'Shape Recognition',
] as const;

export interface WorkflowTabData {
  id: 'plan' | 'practice' | 'ergonomics';
  step: string;
  label: string;
  title: string;
  description: string;
  bullets: string[];
}

export const WORKFLOW_TABS: WorkflowTabData[] = [
  {
    id: 'plan',
    step: '01',
    label: 'Plan & Focus',
    title: 'Dari jadwal berantakan menjadi sesi belajar yang terarah.',
    description:
      'Command Center menjawab satu pertanyaan penting setiap kali membuka tablet: apa yang harus dikerjakan sekarang? Jadwal bisa dipindai lewat OCR, lalu dijadwalkan ke blok fokus tanpa memaksa.',
    bullets: [
      'Home Command Center menampilkan tugas jatuh tempo, sesi berikutnya, dan target harian.',
      'OCR Jadwal Mapel/Kuliah mingguan langsung masuk ke Planner dan sistem pengingat persisten.',
      'Focus Fullscreen Immersion menjaga sesi belajar tetap bersih dengan timer & ambient focus pill.',
    ],
  },
  {
    id: 'practice',
    step: '02',
    label: 'Practice & Insights',
    title: 'Latihan soal terstruktur, hafalan terjadwal, dan radar penguasaan.',
    description:
      'Setiap soal dan flashcard terhubung dengan subjek dan topik yang sama di catatan. Waktu belajar dicatat sebagai konteks—bukan klaim penguasaan palsu.',
    bullets: [
      'Taksonomi Bank Soal berlapis: Subjek → Topik → Konsep dengan Collection Bucket untuk soal yang pernah dicoba.',
      'Flashcards Spaced Repetition yang dapat dibuat manual maupun otomatis dari catatan oleh Mimo AI.',
      'Competency Radar Cockpit memetakan keseimbangan pemahaman antar topik secara jujur dan tenang.',
    ],
  },
  {
    id: 'ergonomics',
    step: '03',
    label: 'Tablet Ergonomics',
    title: 'Dirancang native untuk tangan kanan, tangan kidal, dan offline penuh.',
    description:
      'Dibangun dengan Kotlin, Jetpack Compose, dan Room database lokal. Semua fitur inti bekerja cepat di ruang kuliah atau perjalanan tanpa mewajibkan login maupun koneksi internet.',
    bullets: [
      'Nav Rail adaptif dapat dipindah ke kiri atau kanan (mode Left-Handed / Right-Handed) dalam satu ketukan.',
      'Local-first storage berbasis Room + sinkronisasi inkremental Google Drive pribadi antar Tablet dan HP Android.',
      'Widget Weekly Calendar & Study Hub untuk layar utama agar agenda mingguan dan due flashcards langsung terlihat.',
    ],
  },
];

export const HARDWARE_SPECS = [
  { label: 'Arsitektur Inti', value: 'Kotlin + Jetpack Compose', detail: 'Native Android UI 60–120Hz tanpa lag web wrapper' },
  { label: 'Strategi Data', value: 'Local-First (Room DB)', detail: 'Bekerja penuh offline tanpa wajib akun cloud' },
  { label: 'Target Perangkat', value: 'Tablet & HP Android', detail: 'Optimal untuk tablet stylus 10–13" dan responsif di layar ponsel' },
  { label: 'Minimum OS', value: 'Android 8.0 (API 26)', detail: 'Target SDK 35 · Ukuran APK 88 MB' },
  { label: 'Engine 3D & Math', value: 'WebGL Three.js Offline', detail: 'Akselerasi hardware lokal + jembatan Base64 ke catatan' },
] as const;

export const INSTALL_STEPS = [
  {
    step: '01',
    title: 'Unduh berkas APK v2.9.2',
    detail: 'Klik tombol Unduh APK di pojok kanan atas—file installer langsung terunduh ke perangkat Anda tanpa perlu akun atau halaman tambahan.',
  },
  {
    step: '02',
    title: 'Izinkan instalasi sumber eksternal',
    detail: 'Buka berkas .apk yang selesai diunduh, lalu aktifkan izin "Install unknown apps" untuk browser Anda.',
  },
  {
    step: '03',
    title: 'Buka & langsung pakai offline',
    detail: 'Tidak perlu membuat akun. Pilih preferensi tangan kiri/kanan, buat subjek pertama, dan mulai mencatat.',
  },
] as const;

export const FAQ_ITEMS = [
  {
    q: 'Apakah Learnspace bisa dipakai di HP maupun Tablet Android, dan apakah datanya sinkron?',
    a: 'Ya. Workspace catatan didesain optimal untuk tablet Android dengan active stylus, sedangkan seluruh modul Planner, Flashcard, Quiz, Bank Soal, dan Widget Kalender sudah responsif di HP Android (minimal Android 8.0). Anda juga bisa mengaktifkan Google Drive Sync opsional untuk menyinkronkan catatan antar HP dan Tablet secara langsung ke Drive pribadi Anda.',
  },
  {
    q: 'Apakah semua fitur butuh koneksi internet atau akun?',
    a: 'Tidak. Seluruh fungsi inti—Home Planner, Catatan Stylus, PDF Annotation, GeoNix 3D Lab, dan 10 simulasi bawaan Mimo Lab—berjalan 100% offline dengan database Room lokal tanpa wajib login. Internet hanya dibutuhkan saat menggunakan asisten AI Mimo atau sinkronisasi katalog cloud.',
  },
  {
    q: 'Apakah wajib punya active stylus untuk memakai Learnspace?',
    a: 'Tidak wajib. Input sentuhan jari, pengetikan teks, LaTeX, planner, bank soal, dan simulasi interaktif tetap berjalan penuh tanpa stylus. Namun pengalaman menggambar dan coretan cepat akan jauh lebih presisi dengan active stylus.',
  },
  {
    q: 'Bagaimana data catatan dan dokumen saya disimpan?',
    a: 'Semua catatan, jadwal, dan referensi file disimpan langsung di penyimpanan lokal perangkat Anda menggunakan Room Database dan DataStore, sehingga cepat diakses dan tetap pribadi.',
  },
  {
    q: 'Bagaimana cara memperbarui Learnspace ke versi terbaru nanti?',
    a: 'Cukup klik tombol Unduh APK di halaman ini kapan saja—tautan selalu mengarah langsung ke versi terbaru dan dapat diinstal menimpa aplikasi lama tanpa menghapus catatan Anda.',
  },
] as const;
