// Copy to web/src/components/ui/input.tsx. Spec: spec/09-ui-ux.md §5 Input.
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

/** Shared by Input and Textarea. */
export const fieldClasses = [
  "w-full min-w-0 rounded-md border border-border bg-background text-small text-foreground",
  "placeholder:text-fg-tertiary",
  // Focus: border turns --ring plus a 2px ring at 40%, instead of the global
  // offset outline. outline-hidden keeps an outline in forced-colors mode.
  "focus-visible:outline-hidden focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/40",
  "aria-invalid:border-destructive aria-invalid:ring-destructive/20",
  "disabled:cursor-not-allowed disabled:bg-surface disabled:text-fg-disabled",
].join(" ");

export type InputProps = ComponentProps<"input"> & { inputSize?: "sm" | "default" };

export function Input({ className, type, inputSize = "default", ...props }: InputProps) {
  return (
    <input
      type={type}
      data-slot="input"
      className={cn(
        fieldClasses,
        inputSize === "sm" ? "h-7 px-2" : "h-8 px-2.5",
        "file:mr-2 file:border-0 file:bg-transparent file:text-small file:font-medium",
        className,
      )}
      {...props}
    />
  );
}
