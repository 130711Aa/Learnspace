import { Box, Camera, FlaskConical, Mic, PenTool, Sparkles } from 'lucide-react';
import { MIMO_SIMULATIONS, WORKSPACE_CHIPS } from '../data/content';

export function BentoFeatures() {
  return (
    <section
      id="workspace"
      className="scroll-mt-20 border-b border-[#E4E4E7] bg-[#FAFAFA] py-16 sm:py-24 dark:border-[#27272A] dark:bg-black"
    >
      <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
        <div className="max-w-2xl">
          <p className="font-mono text-[11px] font-medium uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
            FOUR PILLARS OF LEARNSPACE
          </p>
          <h2 className="mt-2 font-display text-3xl font-bold tracking-tight text-[#09090B] sm:text-4xl dark:text-white">
            Dirancang serius untuk berpikir, menggambar, dan bereksperimen.
          </h2>
          <p className="mt-3 text-sm leading-relaxed text-[#71717A] sm:text-base dark:text-[#A1A1AA]">
            Bukan sekadar aplikasi catatan dengan tab tambahan. Setiap modul dibuat agar siswa bisa bergerak mulus dari teori di PDF menuju simulasi dan latihan nyata.
          </p>
        </div>

        {/* 12-Column Asymmetric Bento Grid */}
        <div className="mt-10 grid gap-5 lg:grid-cols-12">
          {/* Card 1: Stylus-First Workspace (7 cols) */}
          <article className="flex flex-col justify-between overflow-hidden rounded-2xl border border-[#E4E4E7] bg-white p-6 sm:p-7 lg:col-span-7 dark:border-[#27272A] dark:bg-[#121214]">
            <div>
              <div className="flex items-center justify-between">
                <span className="inline-flex items-center gap-1.5 rounded-full border border-[#E4E4E7] bg-[#F4F4F5] px-3 py-1 font-mono text-[11px] font-medium text-[#09090B] dark:border-[#27272A] dark:bg-[#18181B] dark:text-white">
                  <PenTool className="h-3.5 w-3.5" />
                  STYLUS-FIRST WORKSPACE
                </span>
                <span className="font-mono text-[11px] text-[#71717A] dark:text-[#A1A1AA]">
                  Canvas + PDF + LaTeX
                </span>
              </div>

              <h3 className="mt-5 font-display text-2xl font-bold tracking-tight text-[#09090B] dark:text-white">
                Kanvas catatan kelas tablet-pro dengan dukungan PDF &amp; LaTeX.
              </h3>
              <p className="mt-2.5 text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                Tulis dengan tinta halus, hapus coretan cukup dengan mencoretnya (<em>scribble-to-erase</em>), luruskan garis dengan penggaris interaktif, serta sinkronkan rekaman audio kelas di halaman yang sama.
              </p>

              <div className="mt-5 flex flex-wrap gap-2">
                {WORKSPACE_CHIPS.map((chip) => (
                  <span
                    key={chip}
                    className="rounded-full border border-[#E4E4E7] bg-[#FAFAFA] px-2.5 py-1 text-xs font-medium text-[#09090B] dark:border-[#27272A] dark:bg-black dark:text-white"
                  >
                    {chip}
                  </span>
                ))}
              </div>
            </div>

            {/* Mini Canvas Visual */}
            <div className="bg-dot-grid relative mt-6 overflow-hidden rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-black">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#E4E4E7] pb-2.5 dark:border-[#27272A]">
                <span className="font-mono text-[11px] text-[#71717A] dark:text-[#A1A1AA]">
                  Fisika_Optik_Bab3.note · Halaman 3
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-[#E11D48]/10 px-2.5 py-0.5 font-mono text-[10px] font-medium text-[#E11D48]">
                  <Mic className="h-3 w-3" />
                  Audio Kuliah 14:22
                </span>
              </div>
              <div className="mt-3 grid gap-3 sm:grid-cols-2">
                <div className="rounded-lg border border-[#E4E4E7] bg-white p-3 font-mono text-xs text-[#09090B] dark:border-[#27272A] dark:bg-[#121214] dark:text-white">
                  <p className="text-[10px] uppercase text-[#71717A] dark:text-[#A1A1AA]">KaTeX Block</p>
                  <p className="mt-1 font-semibold">n₁ · sin(θ₁) = n₂ · sin(θ₂)</p>
                </div>
                <div className="flex items-center justify-between rounded-lg border border-[#E4E4E7] bg-white p-3 text-xs dark:border-[#27272A] dark:bg-[#121214]">
                  <div>
                    <p className="font-medium text-[#09090B] dark:text-white">Auto-Shape &amp; Lasso</p>
                    <p className="text-[11px] text-[#71717A] dark:text-[#A1A1AA]">Tahan ujung stylus 0.4s</p>
                  </div>
                  <span className="h-8 w-8 rounded-lg border-2 border-dashed border-[#2563EB] bg-[#2563EB]/10" />
                </div>
              </div>
            </div>
          </article>

          {/* Card 2: Mimo AI Companion (5 cols) */}
          <article className="flex flex-col justify-between rounded-2xl border border-[#E4E4E7] bg-white p-6 sm:p-7 lg:col-span-5 dark:border-[#27272A] dark:bg-[#121214]">
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#8B5CF6]/10 px-3 py-1 font-mono text-[11px] font-medium text-[#8B5CF6]">
                <Sparkles className="h-3.5 w-3.5" />
                MIMO AI COMPANION
              </span>
              <h3 className="mt-5 font-display text-2xl font-bold tracking-tight text-[#09090B] dark:text-white">
                Tutor visual yang melihat langsung halaman catatan Anda.
              </h3>
              <p className="mt-2.5 text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                Tidak perlu menyalin ulang soal ke chat terpisah. Mimo membaca sketsa tulisan tangan, rumus, dan halaman buku Anda, lalu menjelaskannya dengan metode Feynman dan membuat flashcard dalam satu ketukan.
              </p>
            </div>

            <div className="mt-6 space-y-2.5 rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-black">
              <div className="flex items-center justify-between text-[11px]">
                <span className="font-mono text-[#8B5CF6]">● Konteks Aktif: Halaman 3</span>
                <span className="font-mono text-[#71717A] dark:text-[#A1A1AA]">Feynman Mode</span>
              </div>
              <div className="rounded-lg border border-[#E4E4E7] bg-white p-3 text-xs leading-relaxed text-[#09090B] dark:border-[#27272A] dark:bg-[#121214] dark:text-white">
                “Cahaya berbelok saat masuk dari udara ke air karena kecepatannya melambat—persis seperti roda mobil yang masuk ke jalan berpasir secara miring.”
              </div>
              <div className="flex items-center justify-between rounded-lg bg-[#09090B] px-3 py-2 text-[11px] text-white dark:bg-white dark:text-black">
                <span>Buka Simulasi Pembiasan Snellius →</span>
                <span className="font-mono opacity-75">Mimo Lab</span>
              </div>
            </div>
          </article>

          {/* Card 3: Mimo Lab STEM Simulations (5 cols) */}
          <article
            id="mimo-lab"
            className="scroll-mt-24 flex flex-col justify-between rounded-2xl border border-[#E4E4E7] bg-white p-6 sm:p-7 lg:col-span-5 dark:border-[#27272A] dark:bg-[#121214]"
          >
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#10B981]/10 px-3 py-1 font-mono text-[11px] font-medium text-[#10B981]">
                <FlaskConical className="h-3.5 w-3.5" />
                MIMO LAB · 10 SIMULASI STEM
              </span>
              <h3 className="mt-5 font-display text-2xl font-bold tracking-tight text-[#09090B] dark:text-white">
                Laboratorium fisika &amp; sains interaktif, termasuk jendela melayang.
              </h3>
              <p className="mt-2.5 text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                Buka simulasi secara fullscreen atau sebagai <em>floating window</em> di atas catatan agar Anda bisa mengubah parameter sambil menulis kesimpulan.
              </p>
            </div>

            <div className="mt-6 space-y-2">
              {MIMO_SIMULATIONS.map((sim) => (
                <div
                  key={sim.id}
                  className="flex items-center justify-between rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] px-3.5 py-2.5 dark:border-[#27272A] dark:bg-black"
                >
                  <div className="flex items-center gap-2.5">
                    <span
                      className="h-2 w-2 shrink-0 rounded-full"
                      style={{ backgroundColor: sim.color }}
                      aria-hidden="true"
                    />
                    <div>
                      <p className="text-xs font-semibold text-[#09090B] dark:text-white">{sim.title}</p>
                      <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">{sim.topic}</p>
                    </div>
                  </div>
                  <span className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">Built-in</span>
                </div>
              ))}
            </div>
          </article>

          {/* Card 4: GeoNix Math 3D Lab (7 cols) */}
          <article className="flex flex-col justify-between rounded-2xl border border-[#E4E4E7] bg-white p-6 sm:p-7 lg:col-span-7 dark:border-[#27272A] dark:bg-[#121214]">
            <div>
              <div className="flex items-center justify-between">
                <span className="inline-flex items-center gap-1.5 rounded-full bg-[#2563EB]/10 px-3 py-1 font-mono text-[11px] font-medium text-[#2563EB]">
                  <Box className="h-3.5 w-3.5" />
                  GEONIX MATH 3D LAB
                </span>
                <span className="font-mono text-[11px] text-[#10B981]">100% Offline WebGL</span>
              </div>

              <h3 className="mt-5 font-display text-2xl font-bold tracking-tight text-[#09090B] dark:text-white">
                Kalkulus benda putar, vektor ℝ³, dan integral numerik instan di tablet.
              </h3>
              <p className="mt-2.5 text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                Putar objek 3D 360° dengan sentuhan jari atau stylus, geser animasi pembentukan benda putar metode cakram/cincin, lihat irisan melintang, lalu tempel tangkapan layar resolusi tinggi langsung ke kanvas catatan.
              </p>
            </div>

            <div className="mt-6 grid gap-3 sm:grid-cols-3">
              <div className="rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-black">
                <p className="font-mono text-[10px] uppercase text-[#71717A] dark:text-[#A1A1AA]">
                  Solids of Revolution
                </p>
                <p className="mt-1.5 font-display text-sm font-semibold text-[#09090B] dark:text-white">
                  Disk, Washer &amp; Shell
                </p>
                <p className="mt-1 text-xs text-[#71717A] dark:text-[#A1A1AA]">
                  Slider rotasi 0° → 360° + langkah integral otomatis.
                </p>
              </div>

              <div className="rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-black">
                <p className="font-mono text-[10px] uppercase text-[#71717A] dark:text-[#A1A1AA]">
                  Vektor Ruang ℝ³
                </p>
                <p className="mt-1.5 font-display text-sm font-semibold text-[#09090B] dark:text-white">
                  Dot &amp; Cross Product
                </p>
                <p className="mt-1 text-xs text-[#71717A] dark:text-[#A1A1AA]">
                  Grid X/Y/Z berwarna + bidang jajar genjang geometris.
                </p>
              </div>

              <div className="rounded-xl border border-[#09090B] bg-[#09090B] p-4 text-white dark:border-white dark:bg-white dark:text-black">
                <div className="flex items-center gap-1.5 font-mono text-[10px] uppercase opacity-75">
                  <Camera className="h-3.5 w-3.5" />
                  <span>Export ke Catatan</span>
                </div>
                <p className="mt-1.5 font-display text-sm font-semibold">
                  1-Tap Snapshot
                </p>
                <p className="mt-1 text-xs opacity-80">
                  Hasil render WebGL langsung menempel di lembar catatan aktif.
                </p>
              </div>
            </div>
          </article>
        </div>
      </div>
    </section>
  );
}
