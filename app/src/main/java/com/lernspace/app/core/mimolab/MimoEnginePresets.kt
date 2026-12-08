package com.lernspace.app.core.mimolab

import android.content.Context
import android.util.LruCache

/**
 * Curated, reverse-engineered STEM simulation engine presets for Mimo Lab.
 * Preset HTML payloads are stored in `assets/mimolab/<preset_id>.html` and loaded
 * lazily on demand to keep APK DEX size and RAM usage minimal.
 */
object MimoEnginePresets {

    private val htmlCache = object : LruCache<String, String>(3) {}
    private val cacheLock = Any()

    private val cachedPresetSimulations: List<MimoSimulation> by lazy {
        listOf(
            MimoSimulation(
                id = "starter_ohm_circuit",
                title = "Rangkaian Listrik & Hukum Ohm",
                subject = MimoSubject.ELEKTRO,
                conceptTopic = "Rangkaian Listrik & Hukum Ohm",
                description = "Simulasi sirkuit listrik interaktif dengan baterai, saklar, lampu berfilamen menyala, aliran partikel elektron riil, serta perhitungan I = V/R dan daya P = V·I.",
                authorName = "Mimo STEM Team",
                likesCount = 215,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_snell_refraction",
                title = "Pembiasan Cahaya & Hukum Snellius",
                subject = MimoSubject.FISIKA,
                conceptTopic = "Optika Geometri & Gelombang Cahaya",
                description = "Eksplorasi pembiasan sinar laser melintasi antarmuka dua medium (Udara, Air, Kaca, Intan), garis normal, busur derajat, dan pemantulan sempurna (TIR).",
                authorName = "Mimo STEM Team",
                likesCount = 194,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_friction_inclined_plane",
                title = "Gaya Gesek pada Bidang Miring",
                subject = MimoSubject.FISIKA,
                conceptTopic = "Mekanika Klasik & Gaya Normal/Gesek",
                description = "Eksplorasi interaktif gerak benda di atas bidang miring dengan variasi sudut elevasi, koefisien gesek statis/kinetis, dan visualisasi uraian vektor gaya real-time.",
                authorName = "Mimo STEM Team",
                likesCount = 184,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_hooke_spring",
                title = "Hukum Hooke & Elastisitas Pegas",
                subject = MimoSubject.FISIKA,
                conceptTopic = "Elastisitas & Gerak Harmonik Sederhana",
                description = "Eksperimen pegas gantung laboratorium dengan massa beban interaktif, penggaris ukur Δx, grafik linier F vs Δx, energi potensial regangan, dan getaran harmonik.",
                authorName = "Mimo STEM Team",
                likesCount = 178,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_projectile_motion",
                title = "Gerak Parabola & Lintasan Peluru",
                subject = MimoSubject.FISIKA,
                conceptTopic = "Kinematika 2D & Gravitasi",
                description = "Visualisasi dinamis gerak peluru dengan sudut tembak interaktif, variasi gravitasi planet, efek hambatan udara, serta jejak lintasan multi-shot.",
                authorName = "Mimo STEM Team",
                likesCount = 162,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_bohr_atom_shells",
                title = "Model Atom Bohr & Kulit Elektron",
                subject = MimoSubject.KIMIA,
                conceptTopic = "Struktur Atom & Konfigurasi Elektron",
                description = "Visualisasi struktur atom unsur periodik Z=1..36 dengan orbit kulit elektron konsentris K, L, M, N (2n²), konfigurasi elektron, dan penentuan elektron valensi.",
                authorName = "Mimo STEM Team",
                likesCount = 156,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_punnett_genetics",
                title = "Genetika Mendel & Kotak Punnett",
                subject = MimoSubject.BIOLOGI,
                conceptTopic = "Genetika & Pewarisan Sifat",
                description = "Kalkulator dan visualisator persilangan genetika monohibrid (3:1) dan dihibrid (9:3:3:1) dengan kartu fenotipe warna, rasio genotipe, dan diagram probabilitas.",
                authorName = "Mimo STEM Team",
                likesCount = 142,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_riemann_sum_integral",
                title = "Aproksimasi Luas Integral Riemann",
                subject = MimoSubject.KALKULUS,
                conceptTopic = "Kalkulus Integral",
                description = "Visualisasi dinamis partisi luas kurva f(x) dengan metode Jumlah Riemann Kiri, Kanan, Titik Tengah, dan Trapesium serta batas interval interaktif.",
                authorName = "Mimo STEM Team",
                likesCount = 138,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_carnot_cycle_thermo",
                title = "Siklus Mesin Kalor Carnot",
                subject = MimoSubject.TERMODINAMIKA,
                conceptTopic = "Termodinamika & Efisiensi Termal",
                description = "Diagram interaktif P-V 4 tahap Carnot (isotermal & adiabatik) disertai animasi silinder piston gerak gas dan perhitungan efisiensi teoritis.",
                authorName = "Mimo STEM Team",
                likesCount = 115,
                htmlContent = ""
            ),
            MimoSimulation(
                id = "starter_acid_base_titration",
                title = "Titrasi Asam-Basa & Kurva pH",
                subject = MimoSubject.KIMIA,
                conceptTopic = "Kimia Larutan & Titrimetri",
                description = "Simulasi buret laboratorium dan labu Erlenmeyer dengan perubahan warna indikator real-time, asam kuat vs lemah, serta kurva titrasi pH ekuivalen.",
                authorName = "Mimo STEM Team",
                likesCount = 97,
                htmlContent = ""
            )
        )
    }

    private val presetIds: Set<String> by lazy {
        cachedPresetSimulations.map { it.id }.toSet()
    }

    fun getPresetSimulations(): List<MimoSimulation> = cachedPresetSimulations

    fun isPresetId(id: String): Boolean = presetIds.contains(id)

    fun loadPresetHtml(context: Context, presetId: String): String {
        if (!isPresetId(presetId)) return ""
        synchronized(cacheLock) {
            htmlCache.get(presetId)?.let { return it }
        }
        return try {
            val html = context.assets.open("mimolab/$presetId.html")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            if (html.isNotBlank()) {
                synchronized(cacheLock) {
                    htmlCache.put(presetId, html)
                }
            }
            html
        } catch (_: Exception) {
            ""
        }
    }
}
