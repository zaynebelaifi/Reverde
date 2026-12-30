import { HttpErrorResponse } from '@angular/common/http';

/** A failed PDF call has its JSON error in a Blob: read it, so that the usual error messages work. */
export async function withJsonError(error: unknown): Promise<unknown> {
  if (!(error instanceof HttpErrorResponse) || !(error.error instanceof Blob)) return error;
  let body: unknown = null;
  try { body = JSON.parse(await error.error.text()); } catch { /* not JSON: keep the status only */ }
  return new HttpErrorResponse({ error: body, headers: error.headers, status: error.status, statusText: error.statusText, url: error.url ?? undefined });
}

/** Saves the file through the browser. The Android and iOS shells have no download manager for generated files. */
export function savePdf(file: Blob, name: string): void {
  const shell = (globalThis as { Capacitor?: { isNativePlatform?: () => boolean } }).Capacitor;
  if (shell?.isNativePlatform?.()) throw new Error('Open ReVerde in the browser to download the PDF.');
  const url = URL.createObjectURL(file);
  const link = document.createElement('a');
  link.href = url; link.download = name;
  document.body.append(link); link.click(); link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
}
