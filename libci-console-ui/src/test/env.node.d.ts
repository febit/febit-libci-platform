// The environment gap for node-env tests (same domain as src/test/localStorage.ts: test-environment shims).
//
// Hand-written narrow declarations: only the 5 symbols actually used by the guardrail tests are declared.
//
// The declarations are ambient (the file must be a non-module): the same declare in a `.test.ts` with imports is
// module augmentation (TS2664). This file only centralizes them.
declare module "node:fs" {
  export function readFileSync(path: string, encoding: string): string;

  export function readdirSync(path: string): string[];

  export function statSync(path: string): { isDirectory: () => boolean };
}

declare module "node:path" {
  export function join(...paths: string[]): string;
}

interface ImportMeta {
  readonly dirname: string;
}
