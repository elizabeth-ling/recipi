// Copy to web/src/lib/utils.ts (M01). shadcn/ui's class-name helper.
import { clsx, type ClassValue } from "clsx";
import { extendTailwindMerge } from "tailwind-merge";

// Teach tailwind-merge the custom text-* scale so `text-small text-fg-tertiary`
// isn't collapsed as two conflicting colour classes.
const twMerge = extendTailwindMerge({
  extend: {
    classGroups: {
      "font-size": [
        { text: ["display", "title", "subtitle", "body", "small", "caption"] },
      ],
    },
  },
});

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}
