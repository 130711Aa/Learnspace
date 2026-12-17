import { CONSOLIDATION_ITEMS } from '../data/content';

export function ConsolidationStrip() {
  return (
    <section className="border-b border-[#E4E4E7] bg-white py-14 sm:py-16 dark:border-[#27272A] dark:bg-[#09090B]">
      <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
          <div>
            <p className="font-mono text-[11px] font-medium uppercase tracking-[0.06em] text-[#71717A] dark:text-[#A1A1AA]">
              EKOSISTEM TERHUBUNG KONTEKS
            </p>
            <h2 className="mt-2 font-display text-2xl font-bold tracking-tight text-[#09090B] sm:text-3xl dark:text-white">
              Ganti 5 aplikasi terpisah menjadi satu sistem belajar.
            </h2>
          </div>
          <p className="max-w-md text-sm leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
            Tugas, catatan stylus, simulasi fisika, AI tutor, dan latihan soal saling terhubung ke subjek dan topik yang sama.
          </p>
        </div>

        <div className="mt-8 grid gap-px overflow-hidden rounded-xl border border-[#E4E4E7] bg-[#E4E4E7] sm:grid-cols-2 lg:grid-cols-5 dark:border-[#27272A] dark:bg-[#27272A]">
          {CONSOLIDATION_ITEMS.map((item, idx) => (
            <div
              key={item.id}
              className="flex flex-col justify-between bg-[#FAFAFA] p-5 dark:bg-[#121214]"
            >
              <div>
                <div className="flex items-center justify-between">
                  <span className="font-mono text-[11px] text-[#71717A] dark:text-[#A1A1AA]">
                    0{idx + 1}
                  </span>
                  <span
                    className="h-2 w-2 rounded-full"
                    style={{ backgroundColor: item.accentHex }}
                    aria-hidden="true"
                  />
                </div>
                <p className="mt-3 font-mono text-[11px] text-[#71717A] line-through dark:text-[#A1A1AA]">
                  {item.replaces}
                </p>
                <h3 className="mt-1 font-display text-base font-semibold text-[#09090B] dark:text-white">
                  {item.module}
                </h3>
              </div>
              <p className="mt-3 text-xs leading-relaxed text-[#71717A] dark:text-[#A1A1AA]">
                {item.summary}
              </p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
