import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { CheckCircle2, Pause, Play, RotateCcw } from 'lucide-react';
import { WORKFLOW_TABS, type WorkflowTabData } from '../data/content';

export function WorkflowDeepDive() {
  const [activeId, setActiveId] = useState<WorkflowTabData['id']>('plan');
  const activeTab = WORKFLOW_TABS.find((t) => t.id === activeId) ?? WORKFLOW_TABS[0];

  return (
    <section
      id="workflow"
      className="scroll-mt-20 border-b border-[#E4E4E7] bg-white py-16 sm:py-24 dark:border-[#27272A] dark:bg-[#09090B]"
    >
      <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-end">
          <div className="max-w-2xl">
            <p className="font-mono text-[11px] font-medium uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
              ALUR BELAJAR END-TO-END
            </p>
            <h2 className="mt-2 font-display text-3xl font-bold tracking-tight text-[#09090B] sm:text-4xl dark:text-white">
              Dari perencanaan harian hingga evaluasi pemahaman yang jujur.
            </h2>
          </div>

          {/* 3 Tab Switcher */}
          <div
            role="tablist"
            aria-label="Tahapan alur kerja Learnspace"
            className="inline-flex flex-wrap gap-1.5 rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-1.5 dark:border-[#27272A] dark:bg-black"
          >
            {WORKFLOW_TABS.map((tab) => {
              const active = tab.id === activeId;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setActiveId(tab.id)}
                  className={`rounded-lg px-3.5 py-2 text-xs font-medium transition-colors ${
                    active
                      ? 'bg-[#09090B] text-white dark:bg-white dark:text-black'
                      : 'text-[#71717A] hover:text-[#09090B] dark:text-[#A1A1AA] dark:hover:text-white'
                  }`}
                >
                  <span className="mr-1.5 font-mono opacity-65">{tab.step}</span>
                  {tab.label}
                </button>
              );
            })}
          </div>
        </div>

        <AnimatePresence mode="wait">
          <motion.div
            key={activeTab.id}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            transition={{ duration: 0.22 }}
            className="mt-10 grid items-center gap-8 rounded-2xl border border-[#E4E4E7] bg-[#FAFAFA] p-6 sm:p-8 lg:grid-cols-12 dark:border-[#27272A] dark:bg-[#121214]"
          >
            {/* Copy Column */}
            <div className="lg:col-span-6">
              <span className="font-mono text-xs font-medium text-[#71717A] dark:text-[#A1A1AA]">
                {activeTab.step} / {activeTab.label.toUpperCase()}
              </span>
              <h3 className="mt-2 font-display text-2xl font-bold tracking-tight text-[#09090B] sm:text-3xl dark:text-white">
                {activeTab.title}
              </h3>
              <p className="mt-3 text-sm leading-relaxed text-[#71717A] sm:text-base dark:text-[#A1A1AA]">
                {activeTab.description}
              </p>

              <ul className="mt-6 space-y-3">
                {activeTab.bullets.map((bullet) => (
                  <li key={bullet} className="flex items-start gap-2.5 text-sm text-[#09090B] dark:text-white">
                    <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#10B981]" />
                    <span>{bullet}</span>
                  </li>
                ))}
              </ul>
            </div>

            {/* Interactive Visual Column */}
            <div className="lg:col-span-6">
              {activeTab.id === 'plan' && <PlanFocusVisual />}
              {activeTab.id === 'practice' && <PracticeRadarVisual />}
              {activeTab.id === 'ergonomics' && <ErgonomicsVisual />}
            </div>
          </motion.div>
        </AnimatePresence>
      </div>
    </section>
  );
}

function PlanFocusVisual() {
  const [secondsLeft, setSecondsLeft] = useState(25 * 60);
  const [running, setRunning] = useState(false);

  useEffect(() => {
    if (!running) return;
    const timer = window.setInterval(() => {
      setSecondsLeft((s) => (s > 0 ? s - 1 : 0));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [running]);

  const mins = String(Math.floor(secondsLeft / 60)).padStart(2, '0');
  const secs = String(secondsLeft % 60).padStart(2, '0');

  return (
    <div className="rounded-xl border border-[#E4E4E7] bg-white p-5 dark:border-[#27272A] dark:bg-black">
      <div className="flex items-center justify-between border-b border-[#E4E4E7] pb-3 dark:border-[#27272A]">
        <span className="font-mono text-[11px] uppercase text-[#71717A] dark:text-[#A1A1AA]">
          FOCUS IMMERSION MODE
        </span>
        <span className="rounded-full bg-[#10B981]/10 px-2.5 py-0.5 font-mono text-[10px] font-medium text-[#10B981]">
          Sesi Aktif
        </span>
      </div>

      <div className="my-6 text-center">
        <p className="text-xs text-[#71717A] dark:text-[#A1A1AA]">Kalkulus II · Latihan Integral</p>
        <p className="mt-2 font-mono text-5xl font-semibold tracking-tight text-[#09090B] dark:text-white">
          {mins}:{secs}
        </p>
      </div>

      <div className="flex items-center justify-center gap-2.5">
        <button
          type="button"
          onClick={() => setRunning((r) => !r)}
          className="inline-flex items-center gap-1.5 rounded-lg bg-[#09090B] px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-[#18181B] dark:bg-white dark:text-black dark:hover:bg-[#E4E4E7]"
        >
          {running ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />}
          <span>{running ? 'Jeda Timer' : 'Mulai Simulasi Timer'}</span>
        </button>
        <button
          type="button"
          onClick={() => {
            setRunning(false);
            setSecondsLeft(25 * 60);
          }}
          aria-label="Reset timer fokus"
          className="inline-flex h-8 w-8 items-center justify-center rounded-lg border border-[#E4E4E7] text-[#71717A] hover:bg-[#F4F4F5] hover:text-[#09090B] dark:border-[#27272A] dark:text-[#A1A1AA] dark:hover:bg-[#18181B] dark:hover:text-white"
        >
          <RotateCcw className="h-3.5 w-3.5" />
        </button>
      </div>

      <div className="mt-5 grid grid-cols-3 gap-2 border-t border-[#E4E4E7] pt-4 text-center dark:border-[#27272A]">
        <div>
          <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">OCR Jadwal</p>
          <p className="mt-0.5 text-xs font-semibold text-[#09090B] dark:text-white">Auto-Parse</p>
        </div>
        <div>
          <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">Pengingat</p>
          <p className="mt-0.5 text-xs font-semibold text-[#09090B] dark:text-white">WorkManager</p>
        </div>
        <div>
          <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">Kontrol</p>
          <p className="mt-0.5 text-xs font-semibold text-[#09090B] dark:text-white">User-Approved</p>
        </div>
      </div>
    </div>
  );
}

function PracticeRadarVisual() {
  return (
    <div className="rounded-xl border border-[#E4E4E7] bg-white p-5 dark:border-[#27272A] dark:bg-black">
      <div className="flex items-center justify-between border-b border-[#E4E4E7] pb-3 dark:border-[#27272A]">
        <span className="font-mono text-[11px] uppercase text-[#71717A] dark:text-[#A1A1AA]">
          COMPETENCY RADAR &amp; BANK SOAL
        </span>
        <span className="rounded-full bg-[#E11D48]/10 px-2.5 py-0.5 font-mono text-[10px] font-medium text-[#E11D48]">
          Collection Bucket
        </span>
      </div>

      <div className="mt-4 grid items-center gap-4 sm:grid-cols-2">
        {/* Minimal SVG Competency Radar */}
        <svg viewBox="0 0 200 180" className="mx-auto h-44 w-44 text-[#09090B] dark:text-white" aria-label="Diagram Radar Kompetensi">
          {/* Concentric Pentagons */}
          {[70, 48, 26].map((r) => {
            const pts = [0, 1, 2, 3, 4]
              .map((i) => {
                const a = (Math.PI * 2 * i) / 5 - Math.PI / 2;
                return `${100 + Math.cos(a) * r},${95 + Math.sin(a) * r}`;
              })
              .join(' ');
            return (
              <polygon
                key={r}
                points={pts}
                fill="none"
                stroke="currentColor"
                strokeOpacity="0.15"
                strokeWidth="1"
              />
            );
          })}
          {/* Data Polygon */}
          <polygon
            points="100,32 158,76 136,144 68,136 46,72"
            fill="#2563EB"
            fillOpacity="0.18"
            stroke="#2563EB"
            strokeWidth="2"
          />
          <text x="100" y="16" textAnchor="middle" fill="currentColor" fontSize="9" fontFamily="JetBrains Mono, monospace">Kalkulus</text>
          <text x="176" y="76" textAnchor="middle" fill="currentColor" fontSize="9" fontFamily="JetBrains Mono, monospace">Optik</text>
          <text x="148" y="166" textAnchor="middle" fill="currentColor" fontSize="9" fontFamily="JetBrains Mono, monospace">Listrik</text>
          <text x="52" y="166" textAnchor="middle" fill="currentColor" fontSize="9" fontFamily="JetBrains Mono, monospace">Kimia</text>
          <text x="24" y="76" textAnchor="middle" fill="currentColor" fontSize="9" fontFamily="JetBrains Mono, monospace">Aljabar</text>
        </svg>

        <div className="space-y-2.5">
          <div className="rounded-lg border border-[#E4E4E7] bg-[#FAFAFA] p-3 dark:border-[#27272A] dark:bg-[#121214]">
            <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">TAKSONOMI SOAL</p>
            <p className="mt-1 text-xs font-semibold text-[#09090B] dark:text-white">
              Fisika → Listrik → Hukum Ohm
            </p>
          </div>
          <div className="rounded-lg border border-[#E4E4E7] bg-[#FAFAFA] p-3 dark:border-[#27272A] dark:bg-[#121214]">
            <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">SPACED REPETITION</p>
            <p className="mt-1 text-xs font-semibold text-[#10B981]">
              14 kartu siap diulang hari ini
            </p>
          </div>
          <div className="rounded-lg border border-[#E4E4E7] bg-[#FAFAFA] p-3 dark:border-[#27272A] dark:bg-[#121214]">
            <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">PRINSIP INSIGHTS</p>
            <p className="mt-1 text-xs text-[#71717A] dark:text-[#A1A1AA]">
              Menampilkan progres objektif tanpa gamifikasi manipulatif.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}

function ErgonomicsVisual() {
  return (
    <div className="rounded-xl border border-[#E4E4E7] bg-white p-5 dark:border-[#27272A] dark:bg-black">
      <div className="flex items-center justify-between border-b border-[#E4E4E7] pb-3 dark:border-[#27272A]">
        <span className="font-mono text-[11px] uppercase text-[#71717A] dark:text-[#A1A1AA]">
          LOCAL-FIRST &amp; TABLET ERGONOMICS
        </span>
        <span className="rounded-full bg-[#09090B] px-2.5 py-0.5 font-mono text-[10px] font-medium text-white dark:bg-white dark:text-black">
          Zero Login
        </span>
      </div>

      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <div className="rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-[#121214]">
          <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">HANDEDNESS</p>
          <p className="mt-1 font-display text-sm font-semibold text-[#09090B] dark:text-white">
            Left &amp; Right-Handed Shell
          </p>
          <p className="mt-1.5 text-xs text-[#71717A] dark:text-[#A1A1AA]">
            Nav Rail berpindah ke sisi berlawanan dari tangan dominan agar telapak tidak salah menyentuh menu.
          </p>
        </div>

        <div className="rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-[#121214]">
          <p className="font-mono text-[10px] text-[#71717A] dark:text-[#A1A1AA]">HOME WIDGET</p>
          <p className="mt-1 font-display text-sm font-semibold text-[#09090B] dark:text-white">
            Learnspace Study Hub
          </p>
          <p className="mt-1.5 text-xs text-[#71717A] dark:text-[#A1A1AA]">
            Lihat agenda hari ini, jumlah flashcard jatuh tempo, dan tugas prioritas langsung di home screen tablet.
          </p>
        </div>
      </div>

      <div className="mt-3 rounded-xl border border-[#E4E4E7] bg-[#FAFAFA] p-4 dark:border-[#27272A] dark:bg-[#121214]">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-[#09090B] dark:text-white">Penyimpanan Room DB Lokal</span>
          <span className="font-mono text-[#10B981]">Offline Ready</span>
        </div>
        <p className="mt-1 text-xs text-[#71717A] dark:text-[#A1A1AA]">
          Catatan, anotasi PDF, jadwal, dan histori latihan tersimpan langsung di perangkat Anda tanpa bergantung pada server.
        </p>
      </div>
    </div>
  );
}
