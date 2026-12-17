import { useEffect, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import {
  Box,
  CalendarDays,
  Download,
  HelpCircle,
  Maximize2,
  Pause,
  PenTool,
  Play,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { RELEASE_INFO } from '../data/content';

const VIDEO_CHAPTERS = [
  { id: 'planner', label: '01 Planner', time: 9.55, timeLabel: '0:09', icon: CalendarDays },
  { id: 'workspace', label: '02 Workspace', time: 19.55, timeLabel: '0:19', icon: PenTool },
  { id: 'geonix', label: '03 GeoNix 3D', time: 29.5, timeLabel: '0:29', icon: Box },
  { id: 'practice', label: '04 Practice', time: 40.3, timeLabel: '0:40', icon: HelpCircle },
] as const;

function formatClock(sec: number) {
  const s = Math.max(0, Math.floor(sec));
  const mins = Math.floor(s / 60);
  const rem = String(s % 60).padStart(2, '0');
  return `${mins}:${rem}`;
}

interface HeroTabletStageProps {
  onStartDownload?: () => void;
}

export function HeroTabletStage({ onStartDownload }: HeroTabletStageProps) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isMuted, setIsMuted] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(56);

  useEffect(() => {
    const v = videoRef.current;
    if (!v) return;

    const onTime = () => setCurrentTime(v.currentTime || 0);
    const onMeta = () => {
      if (v.duration && Number.isFinite(v.duration)) {
        setDuration(v.duration);
      }
    };
    const onPlay = () => setIsPlaying(true);
    const onPause = () => setIsPlaying(false);

    v.addEventListener('timeupdate', onTime);
    v.addEventListener('loadedmetadata', onMeta);
    v.addEventListener('play', onPlay);
    v.addEventListener('pause', onPause);

    return () => {
      v.removeEventListener('timeupdate', onTime);
      v.removeEventListener('loadedmetadata', onMeta);
      v.removeEventListener('play', onPlay);
      v.removeEventListener('pause', onPause);
    };
  }, []);

  const togglePlay = async () => {
    const v = videoRef.current;
    if (!v) return;
    if (v.paused) {
      try {
        await v.play();
      } catch {
        // Fallback to muted playback if browser autoplay policy blocks sound
        v.muted = true;
        setIsMuted(true);
        await v.play();
      }
    } else {
      v.pause();
    }
  };

  const toggleMute = () => {
    const v = videoRef.current;
    if (!v) return;
    v.muted = !v.muted;
    setIsMuted(v.muted);
  };

  const jumpToChapter = async (timeSec: number) => {
    const v = videoRef.current;
    if (!v) return;
    v.currentTime = timeSec;
    setCurrentTime(timeSec);
    if (v.paused) {
      try {
        await v.play();
      } catch {
        v.muted = true;
        setIsMuted(true);
        await v.play();
      }
    }
  };

  const handleFullscreen = () => {
    const v = videoRef.current;
    if (!v) return;
    if (v.requestFullscreen) {
      v.requestFullscreen();
    }
  };

  const activeChapter =
    [...VIDEO_CHAPTERS].reverse().find((ch) => currentTime >= ch.time) ?? VIDEO_CHAPTERS[0];

  const progressPct = Math.min(100, (currentTime / Math.max(1, duration)) * 100);

  return (
    <section className="relative overflow-hidden border-b border-[#E4E4E7] bg-[#FAFAFA] pb-16 pt-12 sm:pb-24 sm:pt-16 dark:border-[#27272A] dark:bg-black">
      {/* Subtle architectural dot backdrop */}
      <div className="bg-dot-grid pointer-events-none absolute inset-x-0 top-0 h-[520px] opacity-60 [mask-image:linear-gradient(to_bottom,black,transparent)]" />

      <div className="relative mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
        {/* Centered Editorial Copy */}
        <div className="mx-auto max-w-3xl text-center">
          <motion.h1
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.45, delay: 0.05 }}
            className="font-display text-4xl font-bold leading-[1.08] tracking-[-0.03em] text-[#09090B] sm:text-5xl lg:text-[56px] dark:text-white"
          >
            Satu ruang kerja untuk mencatat, memahami, dan menguasai materi.
          </motion.h1>

          <motion.p
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.45, delay: 0.1 }}
            className="mx-auto mt-5 max-w-2xl text-base leading-relaxed text-[#71717A] sm:text-lg dark:text-[#A1A1AA]"
          >
            Catatan stylus presisi, asisten AI{' '}
            <strong className="font-medium text-[#09090B] dark:text-white">Mimo</strong> yang membaca
            langsung halaman catatan Anda, 10 simulasi STEM, laboratorium kalkulus 3D, serta planner
            belajar—semuanya berjalan lokal di tablet Android.
          </motion.p>

          <motion.div
            initial={{ opacity: 0, y: 14 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.45, delay: 0.15 }}
            className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row"
          >
            <button
              type="button"
              onClick={() => {
                document.getElementById('product-demo')?.scrollIntoView({ behavior: 'smooth' });
                if (!isPlaying) {
                  void togglePlay();
                }
              }}
              className="inline-flex w-full items-center justify-center gap-2 rounded-lg bg-[#09090B] px-5 py-3 text-sm font-semibold text-white transition-all hover:bg-[#18181B] active:scale-[0.98] sm:w-auto dark:bg-white dark:text-black dark:hover:bg-[#E4E4E7]"
            >
              <Play className="h-4 w-4" />
              <span>Tonton Product Demo (0:56)</span>
            </button>

            <a
              href={RELEASE_INFO.apkDownloadUrl}
              download={RELEASE_INFO.apkFilename}
              onClick={() => onStartDownload?.()}
              className="inline-flex w-full items-center justify-center gap-2 rounded-lg border border-[#E4E4E7] bg-white px-5 py-3 text-sm font-semibold text-[#09090B] transition-all hover:bg-[#F4F4F5] active:scale-[0.98] sm:w-auto dark:border-[#27272A] dark:bg-[#121214] dark:text-white dark:hover:bg-[#18181B]"
            >
              <Download className="h-4 w-4" />
              <span>Unduh APK v{RELEASE_INFO.version} ({RELEASE_INFO.apkSize})</span>
            </a>
          </motion.div>

          <p className="mt-4 font-mono text-[11px] tracking-wide text-[#71717A] dark:text-[#A1A1AA]">
            Gratis · {RELEASE_INFO.minAndroid} · Tanpa Wajib Akun · Optimal untuk Active Stylus
          </p>
        </div>

        {/* Cinema Product Demo Video Stage */}
        <motion.div
          id="product-demo"
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.55, delay: 0.2 }}
          className="mt-12 scroll-mt-24 sm:mt-14"
        >
          {/* Interactive Chapter Jump Bar */}
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E4E4E7] bg-white px-3.5 py-2.5 dark:border-[#27272A] dark:bg-[#121214]">
            <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Chapter video demo">
              {VIDEO_CHAPTERS.map((ch) => {
                const Icon = ch.icon;
                const active = activeChapter.id === ch.id && currentTime >= 5;
                return (
                  <button
                    key={ch.id}
                    type="button"
                    onClick={() => void jumpToChapter(ch.time)}
                    className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
                      active
                        ? 'bg-[#09090B] text-white dark:bg-white dark:text-black'
                        : 'text-[#71717A] hover:bg-[#F4F4F5] hover:text-[#09090B] dark:text-[#A1A1AA] dark:hover:bg-[#18181B] dark:hover:text-white'
                    }`}
                  >
                    <Icon className="h-3.5 w-3.5" />
                    <span>{ch.label}</span>
                    <span className="hidden font-mono text-[10px] opacity-65 sm:inline">
                      {ch.timeLabel}
                    </span>
                  </button>
                );
              })}
            </div>

            <span className="hidden font-mono text-[11px] text-[#71717A] lg:inline dark:text-[#A1A1AA]">
              Klik chapter untuk lompat langsung ke fitur
            </span>
          </div>

          {/* Hardware Cinema Frame */}
          <div className="rounded-[26px] border border-[#27272A] bg-[#09090B] p-2.5 shadow-[0_24px_60px_-24px_rgba(9,9,11,0.28)] sm:p-4 dark:border-[#27272A] dark:bg-[#121214] dark:shadow-[0_24px_60px_-24px_rgba(255,255,255,0.06)]">
            <div className="relative overflow-hidden rounded-[18px] border border-[#E4E4E7] bg-[#F7F7F8] dark:border-[#27272A] dark:bg-black">
              <div className="relative aspect-video w-full">
                <video
                  ref={videoRef}
                  src={`${import.meta.env.BASE_URL}video/learnspace-demo.mp4?v=6`}
                  poster={`${import.meta.env.BASE_URL}video/learnspace-demo-poster.jpg`}
                  playsInline
                  preload="metadata"
                  onClick={() => void togglePlay()}
                  className="h-full w-full cursor-pointer object-cover"
                />

                {/* Center Play Overlay when Paused */}
                {!isPlaying && (
                  <button
                    type="button"
                    onClick={() => void togglePlay()}
                    aria-label="Putar video product demo"
                    className="group absolute inset-0 flex items-center justify-center bg-black/15 transition-colors hover:bg-black/25"
                  >
                    <span className="flex items-center gap-3 rounded-full border border-white/25 bg-[#09090B]/90 px-6 py-3.5 text-sm font-semibold text-white shadow-2xl backdrop-blur-md transition-transform group-hover:scale-105">
                      <Play className="h-4 w-4 fill-current" />
                      <span>Putar Product Demo · 0:56</span>
                    </span>
                  </button>
                )}
              </div>

              {/* Custom Sleek Monochrome Player Controls */}
              <div className="flex items-center gap-3 border-t border-[#E4E4E7] bg-white px-4 py-2.5 dark:border-[#27272A] dark:bg-[#09090B]">
                <button
                  type="button"
                  onClick={() => void togglePlay()}
                  aria-label={isPlaying ? 'Jeda video' : 'Putar video'}
                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#09090B] text-white hover:bg-[#18181B] dark:bg-white dark:text-black dark:hover:bg-[#E4E4E7]"
                >
                  {isPlaying ? <Pause className="h-3.5 w-3.5" /> : <Play className="h-3.5 w-3.5" />}
                </button>

                {/* Scrubbable Progress Bar */}
                <div className="relative flex flex-1 items-center">
                  <input
                    type="range"
                    min={0}
                    max={duration}
                    step={0.1}
                    value={currentTime}
                    onChange={(e) => {
                      const next = Number(e.target.value);
                      if (videoRef.current) videoRef.current.currentTime = next;
                      setCurrentTime(next);
                    }}
                    aria-label="Timeline video product demo"
                    className="mono-slider w-full"
                    style={{
                      background: `linear-gradient(to right, #2563EB ${progressPct}%, #E4E4E7 ${progressPct}%)`,
                    }}
                  />
                </div>

                <span className="font-mono text-[11px] text-[#71717A] dark:text-[#A1A1AA]">
                  {formatClock(currentTime)} / {formatClock(duration)}
                </span>

                <button
                  type="button"
                  onClick={toggleMute}
                  aria-label={isMuted ? 'Nyalakan suara' : 'Bisukan suara'}
                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-[#E4E4E7] text-[#09090B] hover:bg-[#F4F4F5] dark:border-[#27272A] dark:text-white dark:hover:bg-[#18181B]"
                >
                  {isMuted ? <VolumeX className="h-3.5 w-3.5" /> : <Volume2 className="h-3.5 w-3.5" />}
                </button>

                <button
                  type="button"
                  onClick={handleFullscreen}
                  aria-label="Layar penuh"
                  className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg border border-[#E4E4E7] text-[#09090B] hover:bg-[#F4F4F5] dark:border-[#27272A] dark:text-white dark:hover:bg-[#18181B]"
                >
                  <Maximize2 className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </div>
        </motion.div>
      </div>
    </section>
  );
}
