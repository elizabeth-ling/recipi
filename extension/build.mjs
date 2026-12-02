// Builds the MV3 extension into dist/: bundles the TypeScript entries, writes
// dist/manifest.json from manifest.template.json, and copies static files.
// Usage: node build.mjs [--watch]
import { cp, mkdir, readFile, rm, writeFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

import * as esbuild from "esbuild";

const root = dirname(fileURLToPath(import.meta.url));
const dist = join(root, "dist");
const watch = process.argv.includes("--watch");

const apiBase = stripSlash(process.env.RECIPI_API_BASE_URL ?? "http://localhost:8080");
const webBase = stripSlash(process.env.RECIPI_WEB_BASE_URL ?? "http://localhost:3000");

function stripSlash(url) {
  return url.replace(/\/+$/, "");
}

async function writeStatic() {
  const template = await readFile(join(root, "manifest.template.json"), "utf8");
  const manifest = template
    .replaceAll("__API_ORIGIN__", new URL(apiBase).origin)
    .replaceAll("__WEB_ORIGIN__", new URL(webBase).origin);
  JSON.parse(manifest); // fail the build on an invalid manifest
  await writeFile(join(dist, "manifest.json"), manifest);
  await cp(join(root, "src", "popup.html"), join(dist, "popup.html"));
  await cp(join(root, "src", "popup.css"), join(dist, "popup.css"));
  await cp(join(root, "icons"), join(dist, "icons"), { recursive: true });
}

/** @type {import("esbuild").BuildOptions} */
const options = {
  absWorkingDir: root,
  entryPoints: { background: "src/background.ts", popup: "src/popup.ts" },
  outdir: dist,
  bundle: true,
  format: "esm",
  target: "chrome120",
  sourcemap: watch ? "inline" : false,
  minify: !watch,
  legalComments: "none",
  define: {
    __API_BASE__: JSON.stringify(apiBase),
    __WEB_BASE__: JSON.stringify(webBase),
  },
  logLevel: "info",
};

await rm(dist, { recursive: true, force: true });
await mkdir(dist, { recursive: true });
await writeStatic();

if (watch) {
  const ctx = await esbuild.context({
    ...options,
    plugins: [{ name: "static", setup: (b) => b.onEnd(() => writeStatic()) }],
  });
  await ctx.watch();
} else {
  await esbuild.build(options);
}
