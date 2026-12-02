import { defineConfig, globalIgnores } from "eslint/config";
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";
import prettier from "eslint-config-prettier/flat";

// 09-ui-ux.md §5: our --accent is yellow; shadcn's hover fill must be bg-muted.
// `(?![\w-])` rather than `\b` so the primary hover `hover:bg-accent-hover` is allowed.
const BG_ACCENT_HOVER = String.raw`/\b(hover|focus|data-\[highlighted\]|data-highlighted):bg-accent(?![\w-])/`;
const BG_ACCENT_MESSAGE = "bg-accent is yellow; use bg-muted for hover/focus fills";

export default defineConfig([
  ...nextVitals,
  ...nextTs,
  prettier,
  {
    rules: {
      "@typescript-eslint/no-explicit-any": "error",
      "no-restricted-syntax": [
        "error",
        { selector: `Literal[value=${BG_ACCENT_HOVER}]`, message: BG_ACCENT_MESSAGE },
        { selector: `TemplateElement[value.raw=${BG_ACCENT_HOVER}]`, message: BG_ACCENT_MESSAGE },
      ],
    },
  },
  globalIgnores([".next/**", "out/**", "build/**", "next-env.d.ts"]),
]);
