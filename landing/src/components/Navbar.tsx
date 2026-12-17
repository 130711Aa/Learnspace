import { useState } from 'react';
import { Download, Menu, Moon, Sun, X } from 'lucide-react';
import { NAV_LINKS, RELEASE_INFO } from '../data/content';
import { LearnspaceLogo } from './LearnspaceLogo';

interface NavbarProps {
  isDark: boolean;
  onToggleTheme: () => void;
  onStartDownload?: () => void;
}

export function Navbar({ isDark, onToggleTheme, onStartDownload }: NavbarProps) {
  const [mobileOpen, setMobileOpen] = useState(false);

  return (
    <header className="sticky top-0 z-50 border-b border-[#E4E4E7] bg-[#FAFAFA]/85 backdrop-blur-md transition-colors dark:border-[#27272A] dark:bg-black/85">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6 lg:px-8">
        {/* Brand Lockup */}
        <a
          href="#"
          className="group flex items-center gap-2.5 focus:outline-none"
          aria-label="Learnspace Beranda"
        >
          <span className="flex h-9 w-9 items-center justify-center rounded-[10px] bg-black text-white transition-transform group-hover:scale-[0.97] dark:bg-white dark:text-black">
            <LearnspaceLogo className="h-[18px] w-[18px]" />
          </span>
          <span className="font-display text-lg font-bold tracking-tight text-[#09090B] dark:text-white">
            Learnspace
          </span>
          <span className="hidden rounded-full border border-[#E4E4E7] bg-[#F4F4F5] px-2 py-0.5 font-mono text-[11px] font-medium text-[#71717A] sm:inline-block dark:border-[#27272A] dark:bg-[#18181B] dark:text-[#A1A1AA]">
            {RELEASE_INFO.shortVersion}
          </span>
        </a>

        {/* Desktop Links */}
        <nav className="hidden items-center gap-7 md:flex" aria-label="Navigasi utama">
          {NAV_LINKS.map((link) => (
            <a
              key={link.href}
              href={link.href}
              className="text-sm font-medium text-[#71717A] transition-colors hover:text-[#09090B] dark:text-[#A1A1AA] dark:hover:text-white"
            >
              {link.label}
            </a>
          ))}
        </nav>

        {/* Actions */}
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={onToggleTheme}
            aria-label={isDark ? 'Aktifkan mode terang' : 'Aktifkan mode gelap'}
            title={isDark ? 'Mode Terang' : 'Mode Gelap'}
            className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#E4E4E7] bg-white text-[#09090B] transition-colors hover:bg-[#F4F4F5] dark:border-[#27272A] dark:bg-[#121214] dark:text-white dark:hover:bg-[#18181B]"
          >
            {isDark ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </button>

          <a
            href={RELEASE_INFO.apkDownloadUrl}
            download={RELEASE_INFO.apkFilename}
            onClick={() => onStartDownload?.()}
            className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg bg-[#09090B] px-3 py-2 text-xs font-semibold text-white transition-all hover:bg-[#18181B] active:scale-[0.98] sm:gap-2 sm:px-3.5 dark:bg-white dark:text-black dark:hover:bg-[#E4E4E7]"
          >
            <Download className="h-3.5 w-3.5 shrink-0" />
            <span>Unduh APK</span>
            <span className="hidden rounded bg-white/15 px-1.5 py-0.5 font-mono text-[10px] font-medium sm:inline dark:bg-black/10">
              {RELEASE_INFO.shortVersion}
            </span>
          </a>

          <button
            type="button"
            onClick={() => setMobileOpen((prev) => !prev)}
            aria-label={mobileOpen ? 'Tutup menu navigasi' : 'Buka menu navigasi'}
            aria-expanded={mobileOpen}
            className="flex h-9 w-9 items-center justify-center rounded-lg border border-[#E4E4E7] bg-white text-[#09090B] md:hidden dark:border-[#27272A] dark:bg-[#121214] dark:text-white"
          >
            {mobileOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
          </button>
        </div>
      </div>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="border-t border-[#E4E4E7] bg-[#FAFAFA] px-4 py-4 md:hidden dark:border-[#27272A] dark:bg-black">
          <nav className="flex flex-col gap-3" aria-label="Navigasi seluler">
            {NAV_LINKS.map((link) => (
              <a
                key={link.href}
                href={link.href}
                onClick={() => setMobileOpen(false)}
                className="rounded-lg px-2 py-1.5 text-sm font-medium text-[#09090B] hover:bg-[#F4F4F5] dark:text-white dark:hover:bg-[#18181B]"
              >
                {link.label}
              </a>
            ))}
            <a
              href={RELEASE_INFO.apkDownloadUrl}
              download={RELEASE_INFO.apkFilename}
              onClick={() => {
                setMobileOpen(false);
                onStartDownload?.();
              }}
              className="mt-1 inline-flex items-center justify-center gap-2 rounded-lg bg-[#09090B] px-4 py-2.5 text-sm font-semibold text-white dark:bg-white dark:text-black"
            >
              <Download className="h-4 w-4" />
              <span>Unduh APK {RELEASE_INFO.shortVersion} ({RELEASE_INFO.apkSize})</span>
            </a>
          </nav>
        </div>
      )}
    </header>
  );
}
