// The files of the running build, as the preflight found them (data/pools/site-files.<env>.json) and the flows compare against.

export interface SiteFile {
  /** File name; under assets/ it carries the content hash of the build. */
  name: string;
  contentType: string;
  /** Length of the decoded text: a shorter answer is a truncated file. */
  characters: number;
  /** Size of the file as sent without compression. */
  bytes: number;
  etag: string;
}

export interface SiteFiles {
  homePage: SiteFile;
  /** What index.html asks for: the entry script, its preloaded vendor chunks and the stylesheet. */
  pageAssets: SiteFile[];
  /** The animated background, which the page imports after it renders. */
  backgroundAssets: SiteFile[];
  visitorStats: SiteFile;
  serviceWorker: SiteFile;
  resume: SiteFile;
}

/** Chunks of the animated background, without their hash. The other lazy chunks are games, loaded only when one is opened. */
export const BACKGROUND_CHUNKS = ['StarfieldCanvas', 'vendor-three'];

/** Path of the pool file inside the load folder. */
export function siteFilesPath(envName: string): string {
  return `data/pools/site-files.${envName}.json`;
}
