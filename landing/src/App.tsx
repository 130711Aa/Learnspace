import { useEffect, useState } from 'react';
import { CheckCircle2, X } from 'lucide-react';
import { Navbar } from './components/Navbar';
import { HeroTabletStage } from './components/HeroTabletStage';
import { ConsolidationStrip } from './components/ConsolidationStrip';
import { BentoFeatures } from './components/BentoFeatures';
import { WorkflowDeepDive } from './components/WorkflowDeepDive';
import { SpecsAndDownload } from './components/SpecsAndDownload';
import { Footer } from './components/Footer';
import { RELEASE_INFO } from './data/content';

export function App() {
  const [isDark, setIsDark] = useState<boolean>(() => {
    if (typeof document !== 'undefined') {
      return document.documentElement.classList.contains('dark');
    }
    return false;
  });
  const [showDownloadToast, setShowDownloadToast] = useState(false);

  const handleStartDownload = () => {
    setShowDownloadToast(true);
  };

  useEffect(() => {
    if (!showDownloadToast) return;
    const timer = window.setTimeout(() => setShowDownloadToast(false), 7500);
    return () => window.clearTimeout(timer);
  }, [showDownloadToast]);

  useEffect(() => {
    const root = document.documentElement;
    if (isDark) {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }

    try {
      localStorage.setItem('learnspace-theme', isDark ? 'dark' : 'light');
    } catch {
      // Ignore storage failures in restricted browsing modes
    }

    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) {
      meta.setAttribute('content', isDark ? '#000000' : '#FAFAFA');
    }
  }, [isDark]);

  return (
    <div className="min-h-screen overflow-x-clip bg-[#FAFAFA] text-[#09090B] transition-colors dark:bg-black dark:text-white">
      <Navbar
        isDark={isDark}
        onToggleTheme={() => setIsDark((prev) => !prev)}
        onStartDownload={handleStartDownload}
      />
      <main>
        <HeroTabletStage onStartDownload={handleStartDownload} />
        <ConsolidationStrip />
        <BentoFeatures />
        <WorkflowDeepDive />
        <SpecsAndDownload onStartDownload={handleStartDownload} />
      </main>
      <Footer />

      {showDownloadToast && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-5 right-5 z-50 flex max-w-sm items-start gap-3 rounded-xl border border-[#E4E4E7] bg-white p-3.5 shadow-xl dark:border-[#27272A] dark:bg-[#121214]"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#10B981]" />
          <div className="text-xs">
            <p className="font-semibold text-[#09090B] dark:text-white">
              Mengunduh Learnspace v{RELEASE_INFO.version} ({RELEASE_INFO.apkSize})
            </p>
            <p className="mt-0.5 text-[#71717A] dark:text-[#A1A1AA]">
              Cek bar unduhan browser Anda.{' '}
              <a
                href="#download"
                onClick={() => setShowDownloadToast(false)}
                className="font-medium text-[#09090B] underline underline-offset-2 dark:text-white"
              >
                Cara install APK →
              </a>
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowDownloadToast(false)}
            aria-label="Tutup notifikasi unduhan"
            className="rounded p-0.5 text-[#71717A] hover:text-[#09090B] dark:text-[#A1A1AA] dark:hover:text-white"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        </div>
      )}
    </div>
  );
}

export default App;
