// Copy to web/src/components/ui/textarea.tsx. Spec: spec/09-ui-ux.md §5 Input.
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

import { fieldClasses } from "./input";

/** Body-size (13px) text: comments, captions, messages, bios. */
export function Textarea({ className, ...props }: ComponentProps<"textarea">) {
  return (
    <textarea
      data-slot="textarea"
      className={cn(
        fieldClasses,
        "field-sizing-content min-h-16 px-2.5 py-1.5 text-body",
        className,
      )}
      {...props}
    />
  );
}
