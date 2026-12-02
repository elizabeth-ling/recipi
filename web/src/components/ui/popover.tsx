"use client";
// Copy to web/src/components/ui/popover.tsx. Spec: spec/09-ui-ux.md §5, §7.
import { Popover as PopoverPrimitive } from "radix-ui";
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

/**
 * Floating-layer surface shared by Popover, DropdownMenu, and the UserSearch
 * results. Enter: opacity + scale 0.98 → 1 from the trigger, 180ms. Exit:
 * opacity only, 120ms. Radix owns mount/unmount, so this is CSS
 * (tw-animate-css) rather than motion; values match lib/motion.ts.
 */
export const floatingSurface = [
  "z-50 rounded-lg border border-border bg-popover text-popover-foreground shadow-popover",
  "data-[state=open]:animate-in data-[state=open]:fade-in-0 data-[state=open]:zoom-in-98",
  "data-[state=open]:duration-180 data-[state=open]:ease-standard",
  "data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=closed]:duration-120",
].join(" ");

export const Popover = PopoverPrimitive.Root;
export const PopoverTrigger = PopoverPrimitive.Trigger;
export const PopoverAnchor = PopoverPrimitive.Anchor;

export function PopoverContent({
  className,
  align = "start",
  sideOffset = 6,
  ...props
}: ComponentProps<typeof PopoverPrimitive.Content>) {
  return (
    <PopoverPrimitive.Portal>
      <PopoverPrimitive.Content
        data-slot="popover-content"
        align={align}
        sideOffset={sideOffset}
        className={cn(
          floatingSurface,
          "w-72 origin-(--radix-popover-content-transform-origin) p-3 outline-hidden",
          className,
        )}
        {...props}
      />
    </PopoverPrimitive.Portal>
  );
}
