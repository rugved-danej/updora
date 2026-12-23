export interface SemVerParts {
  major: number;
  minor: number;
  patch: number;
  prerelease: string | null;
  buildMetadata: string | null;
}

export type SemVerBump = "none" | "patch" | "minor" | "major";

export interface UpdoraWebRelease {
  version: string;
  tag: string;
  url: string;
  pageUrl: string;
  changelogUrl?: string;
  notes: string;
  prerelease: boolean;
  publishedAt: string;
}

export interface UpdoraWebCheckResult {
  available: boolean;
  status: "available" | "up-to-date";
  release?: UpdoraWebRelease;
}

export function parseSemVer(raw: string): SemVerParts | null;
export function isPrerelease(raw: string): boolean;
export function normalizeVersion(raw: string): string;
export function compareSemVer(a: string, b: string): number;
export function isNewerVersion(candidate: string, current: string): boolean;
export function classifyCommit(message: string): SemVerBump;
export function nextVersionFromCommits(current: string, messages: string[]): string;
export function parseChangelog(markdown: string): Array<{
  version: string;
  date: string;
  isPrerelease: boolean;
  sections: Array<{ category: string; items: string[] }>;
  rawNotes: string;
}>;
export function checkForUpdate(options: {
  currentVersion: string;
  channel?: "stable" | "prerelease";
  owner?: string;
  repo?: string;
  manifestUrl?: string;
  fetchImpl?: typeof fetch;
}): Promise<UpdoraWebCheckResult>;
export function mountUpdateBanner(
  release: UpdoraWebRelease,
  options?: {
    theme?: {
      surface?: string;
      outline?: string;
      onBackground?: string;
      onSurfaceVariant?: string;
      accent?: string;
      onAccent?: string;
    };
    onUpdate?: (release: UpdoraWebRelease) => void;
    title?: string;
    actionLabel?: string;
  }
): HTMLDivElement | null;
export function registerServiceWorkerUpdates(
  swUrl?: string,
  onUpdateReady?: (reg: ServiceWorkerRegistration, worker: ServiceWorker) => void
): Promise<ServiceWorkerRegistration | null>;
