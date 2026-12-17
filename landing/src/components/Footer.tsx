import { NAV_LINKS, RELEASE_INFO } from '../data/content';
import { LearnspaceLogo } from './LearnspaceLogo';

export function Footer() {
  return (
    <footer className="bg-[#FAFAFA] py-10 dark:bg-black">
      <div className="mx-auto flex max-w-6xl flex-col justify-between gap-6 px-4 sm:flex-row sm:items-center sm:px-6 lg:px-8">
        <div>
          <div className="flex items-center gap-2.5">
            <span className="flex h-7 w-7 items-center justify-center rounded-md bg-black text-white dark:bg-white dark:text-black">
              <LearnspaceLogo className="h-3.5 w-3.5" />
            </span>
            <span className="font-display text-base font-bold text-[#09090B] dark:text-white">
              Learnspace
            </span>
            <span className="font-mono text-xs text-[#71717A] dark:text-[#A1A1AA]">
              v{RELEASE_INFO.version}
            </span>
          </div>
          <p className="mt-2 text-xs text-[#71717A] dark:text-[#A1A1AA]">
            Your Personal Learning Operating System · Native Android Tablet App.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-5 text-xs text-[#71717A] dark:text-[#A1A1AA]">
          {NAV_LINKS.map((link) => (
            <a
              key={link.href}
              href={link.href}
              className="transition-colors hover:text-[#09090B] dark:hover:text-white"
            >
              {link.label}
            </a>
          ))}
          <a
            href="./privacy.html"
            className="transition-colors hover:text-[#09090B] dark:hover:text-white"
          >
            Privacy
          </a>
          <a
            href="./terms.html"
            className="transition-colors hover:text-[#09090B] dark:hover:text-white"
          >
            Terms
          </a>
          <a
            href={RELEASE_INFO.githubUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="transition-colors hover:text-[#09090B] dark:hover:text-white"
          >
            GitHub
          </a>
        </div>
      </div>
    </footer>
  );
}
