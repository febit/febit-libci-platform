/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** The anchor must be in the document (Safari / Firefox ignore a detached `click()`), and the object URL revoked. */
export function downloadBlob(blob: Blob, fileName: string): void {
  const objectUrl = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = objectUrl;
  anchor.download = fileName;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  // Firefox / Safari start reading the blob asynchronously: revoking in the same task cancels the download.
  window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
}
