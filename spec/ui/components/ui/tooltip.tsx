"use client";
// Copy to web/src/components/ui/tooltip.tsx. Every icon-only button gets one.
import { Tooltip as TooltipPrimitive } from "radix-ui";
import type { ComponentProps, ReactNode } from "react";

import { cn } from "@/lib/utils";

export const TooltipProvider = TooltipPrimitive.Provider;

export function TooltipContent({
  className,
  sideOffset = 6,
  ...props
}: ComponentProps<typeof TooltipPrimitive.Content>) {
  return (
    <TooltipPrimitive.Portal>
      <TooltipPrimitive.Content
        data-slot="tooltip-content"
        sideOffset={sideOffset}
        className={cn(
          // Inverted chip: foreground fill, background text. 11px.
          "z-50 rounded-md bg-foreground px-2 py-1 text-caption text-background",
          "origin-(--radix-tooltip-content-transform-origin) animate-in fade-in-0 zoom-in-98 duration-120",
          "data-[state=closed]:animate-out data-[state=closed]:fade-out-0",
          className,
        )}
        {...props}
      />
    </TooltipPrimitive.Portal>
  );
}

/** <Tooltip label="Like"><Button size="icon" aria-label="Like">…</Button></Tooltip> */
export function Tooltip({ label, children }: { label: string; children: ReactNode }) {
  return (
    <TooltipPrimitive.Root>
      <TooltipPrimitive.Trigger asChild>{children}</TooltipPrimitive.Trigger>
      <TooltipContent>{label}</TooltipContent>
    </TooltipPrimitive.Root>
  );
}
