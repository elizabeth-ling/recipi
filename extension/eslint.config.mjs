import js from "@eslint/js";
import prettier from "eslint-config-prettier/flat";
import { defineConfig, globalIgnores } from "eslint/config";
import globals from "globals";
import tseslint from "typescript-eslint";

export default defineConfig([
  globalIgnores(["dist/**"]),
  js.configs.recommended,
  ...tseslint.configs.strict,
  prettier,
  {
    languageOptions: { globals: { ...globals.browser, ...globals.webextensions } },
    rules: { "@typescript-eslint/no-explicit-any": "error" },
  },
  {
    files: ["*.mjs"],
    languageOptions: { globals: globals.node },
  },
]);
