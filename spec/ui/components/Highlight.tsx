// Copy to web/src/components/Highlight.tsx. Spec: spec/09-ui-ux.md §5, §7.
// Inline yellow highlighter. `sweep` plays the signature 220ms left-to-right
// sweep once on mount (a no-op under prefers-reduced-motion).
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

export function Highlight({
  sweep = false,
  selected = false,
  className,
  ...props
}: ComponentProps<"mark"> & { sweep?: boolean; selected?: boolean }) {
  return (
    <mark
      data-selected={selected || undefined}
      className={cn("highlight", sweep && "highlight-sweep", className)}
      {...props}
    />
  );
}

/** Serif 16px excerpt with the highlight: cook captions, shared-recipe notes. */
export function Quote({ className, children, ...props }: ComponentProps<"blockquote">) {
  return (
    <blockquote
      className={cn("max-w-prose font-serif text-subtitle text-foreground", className)}
      {...props}
    >
      <Highlight>{children}</Highlight>
    </blockquote>
  );
}
