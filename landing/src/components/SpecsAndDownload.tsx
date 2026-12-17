import { useState } from 'react';
import { ChevronDown, Download, ExternalLink, ShieldCheck } from 'lucide-react';
import { FAQ_ITEMS, HARDWARE_SPECS, INSTALL_STEPS, RELEASE_INFO } from '../data/content';

interface SpecsAndDownloadProps {
  onStartDownload?: () => void;
}

export function SpecsAndDownload({ onStartDownload }: SpecsAndDownloadProps) {
  const [showInstallGuide, setShowInstallGuide] = useState(true);
  const [openFaq, setOpenFaq] = useState<number | null>(0);

  return (
    <>
      {/* Hardware & Architecture Specs */}
      <section
        id="specs"
        className="scroll-mt-20 border-b border-[#E4E4E7] bg-[#FAFAFA] py-16 sm:py-20 dark:border-[#27272A] dark:bg-black"
      >
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
            <div>
              <p className="font-mono text-[11px] font-medium uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
                SPESIFIKASI TEKNIS &amp; KOMPATIBILITAS
              </p>
              <h2 className="mt-2 font-display text-2xl font-bold tracking-tight text-[#09090B] sm:text-3xl dark:text-white">
                Ringan, native, dan dibangun khusus untuk hardware tablet.
              </h2>
            </div>
            <span className="inline-flex items-center gap-1.5 font-mono text-xs text-[#71717A] dark:text-[#A1A1AA]">
              <ShieldCheck className="h-4 w-4 text-[#10B981]" />
              Optimal untuk Tablet Android &amp; Active Stylus
            </span>
          </div>

          <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            {HARDWARE_SPECS.map((spec) => (
              <div
                key={spec.label}
                className="flex flex-col justify-between rounded-xl border border-[#E4E4E7] bg-white p-5 dark:border-[#27272A] dark:bg-[#121214]"
              >
                <div>
                  <p className="font-mono text-[10px] uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
                    {spec.label}
                  </p>
                  <p className="mt-2 font-display text-base font-bold text-[#09090B] dark:text-white">
                    {spec.value}
                  </p>
                </div>
                <p className="mt-3 text-xs leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                  {spec.detail}
                </p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* High-Contrast Download CTA + Install Steps + FAQ */}
      <section
        id="download"
        className="scroll-mt-20 border-b border-[#E4E4E7] bg-white py-16 sm:py-24 dark:border-[#27272A] dark:bg-[#09090B]"
      >
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          {/* Inverted Monochrome CTA Banner */}
          <div className="rounded-2xl border border-[#09090B] bg-[#09090B] p-7 text-white sm:p-10 dark:border-white dark:bg-white dark:text-black">
            <div className="flex flex-col justify-between gap-8 lg:flex-row lg:items-center">
              <div className="max-w-2xl">
                <span className="inline-flex items-center gap-2 rounded-full border border-white/20 px-3 py-1 font-mono text-[11px] uppercase tracking-[0.06em] text-white/80 dark:border-black/20 dark:text-black/75">
                  Rilis Terbaru · v{RELEASE_INFO.version}
                </span>
                <h2 className="mt-4 font-display text-3xl font-bold tracking-tight sm:text-4xl">
                  Pasang Learnspace di tablet Android Anda hari ini.
                </h2>
                <p className="mt-3 text-sm leading-relaxed text-white/75 sm:text-base dark:text-black/75">
                  Semua modul inti—Workspace stylus, Planner, GeoNix 3D, dan Mimo Lab—siap dipakai secara offline segera setelah APK terpasang.
                </p>
              </div>

              <div className="flex flex-col gap-3 sm:flex-row lg:flex-col">
                <a
                  href={RELEASE_INFO.apkDownloadUrl}
                  download={RELEASE_INFO.apkFilename}
                  onClick={() => onStartDownload?.()}
                  className="inline-flex items-center justify-center gap-2 rounded-lg bg-white px-5 py-3.5 text-sm font-semibold text-[#09090B] transition-all hover:bg-[#E4E4E7] active:scale-[0.98] dark:bg-[#09090B] dark:text-white dark:hover:bg-[#18181B]"
                >
                  <Download className="h-4 w-4" />
                  <span>Unduh APK v{RELEASE_INFO.version} ({RELEASE_INFO.apkSize})</span>
                </a>

                <a
                  href={RELEASE_INFO.githubUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center justify-center gap-2 rounded-lg border border-white/25 px-5 py-3 text-sm font-medium text-white transition-colors hover:bg-white/10 dark:border-black/25 dark:text-black dark:hover:bg-black/5"
                >
                  <span>Source Code (GitHub)</span>
                  <ExternalLink className="h-3.5 w-3.5" />
                </a>
              </div>
            </div>

            {/* Collapsible 3-Step Installation Guide */}
            <div className="mt-8 border-t border-white/15 pt-6 dark:border-black/15">
              <button
                type="button"
                onClick={() => setShowInstallGuide((prev) => !prev)}
                aria-expanded={showInstallGuide}
                className="flex w-full items-center justify-between text-left text-xs font-semibold uppercase tracking-[0.06em] opacity-85"
              >
                <span className="font-mono">Panduan Instalasi APK (3 Langkah)</span>
                <ChevronDown
                  className={`h-4 w-4 transition-transform ${showInstallGuide ? 'rotate-180' : ''}`}
                />
              </button>

              {showInstallGuide && (
                <div className="mt-4 grid gap-4 md:grid-cols-3">
                  {INSTALL_STEPS.map((item) => (
                    <div
                      key={item.step}
                      className="rounded-xl border border-white/15 bg-white/5 p-4 dark:border-black/15 dark:bg-black/5"
                    >
                      <span className="font-mono text-[11px] opacity-65">{item.step}</span>
                      <h3 className="mt-1 font-display text-sm font-semibold">{item.title}</h3>
                      <p className="mt-1.5 text-xs leading-relaxed opacity-75">{item.detail}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* FAQ Accordion */}
          <div className="mt-16 grid gap-8 lg:grid-cols-12">
            <div className="lg:col-span-4">
              <p className="font-mono text-[11px] font-medium uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
                PERTANYAAN UMUM
              </p>
              <h3 className="mt-2 font-display text-2xl font-bold tracking-tight text-[#09090B] dark:text-white">
                Hal yang sering ditanyakan.
              </h3>
              <p className="mt-2 text-sm text-[#71717A] dark:text-[#A1A1AA]">
                Detail mengenai kompatibilitas perangkat, mode offline, dan privasi catatan lokal.
              </p>
            </div>

            <div className="divide-y divide-[#E4E4E7] rounded-2xl border border-[#E4E4E7] bg-[#FAFAFA] lg:col-span-8 dark:divide-[#27272A] dark:border-[#27272A] dark:bg-[#121214]">
              {FAQ_ITEMS.map((item, idx) => {
                const isOpen = openFaq === idx;
                return (
                  <div key={item.q} className="px-5 py-4 sm:px-6">
                    <button
                      type="button"
                      onClick={() => setOpenFaq(isOpen ? null : idx)}
                      aria-expanded={isOpen}
                      className="flex w-full items-center justify-between gap-4 text-left"
                    >
                      <span className="font-display text-sm font-semibold text-[#09090B] sm:text-base dark:text-white">
                        {item.q}
                      </span>
                      <ChevronDown
                        className={`h-4 w-4 shrink-0 text-[#71717A] transition-transform dark:text-[#A1A1AA] ${
                          isOpen ? 'rotate-180' : ''
                        }`}
                      />
                    </button>
                    {isOpen && (
                      <p className="mt-3 text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                        {item.a}
                      </p>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
