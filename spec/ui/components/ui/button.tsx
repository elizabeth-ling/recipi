// Copy to web/src/components/ui/button.tsx (replaces the `shadcn add button`
// output). Spec: spec/09-ui-ux.md §5 Button.
import { cva, type VariantProps } from "class-variance-authority";
import { Slot } from "radix-ui";
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

export const buttonVariants = cva(
  [
    "relative inline-flex shrink-0 items-center justify-center gap-1.5 whitespace-nowrap",
    "rounded-md text-small font-medium select-none",
    // Press: 0.98 for 120ms. No hover scale; hover fills change instantly.
    "transition-transform duration-120 ease-standard active:scale-98",
    "disabled:pointer-events-none disabled:text-fg-disabled aria-disabled:pointer-events-none aria-disabled:text-fg-disabled",
    // Icons: 14px, stroke 1.5 (set strokeWidth on the icon), tertiary unless the variant says otherwise.
    "[&_svg]:pointer-events-none [&_svg]:size-3.5 [&_svg]:shrink-0",
  ],
  {
    variants: {
      variant: {
        // At most one primary button per view.
        primary:
          "bg-accent text-accent-foreground hover:bg-accent-hover disabled:bg-muted aria-disabled:bg-muted [&_svg]:text-accent-foreground",
        secondary:
          "border border-border bg-background text-foreground hover:border-border-strong hover:bg-surface [&_svg]:text-fg-tertiary hover:[&_svg]:text-foreground",
        ghost:
          "text-fg-secondary hover:bg-muted hover:text-foreground [&_svg]:text-fg-tertiary hover:[&_svg]:text-foreground aria-pressed:text-foreground",
        // 18px line box; the pseudo-element pads the hit target to 28px.
        link: "link h-auto px-0 active:scale-100 after:absolute after:-inset-y-[5px] after:inset-x-0 after:content-['']",
        destructive:
          "text-destructive hover:bg-muted [&_svg]:text-destructive",
      },
      size: {
        sm: "h-7 px-2.5",
        default: "h-8 px-3",
        icon: "size-8",
        "icon-sm": "size-7",
      },
    },
    defaultVariants: { variant: "secondary", size: "default" },
  },
);

export type ButtonProps = ComponentProps<"button"> &
  VariantProps<typeof buttonVariants> & { asChild?: boolean };

/**
 * Icon-only buttons (size "icon" / "icon-sm") must have an aria-label and be
 * wrapped in <Tooltip> with the same text (see components/ui/tooltip.tsx).
 */
export function Button({ className, variant, size, asChild = false, ...props }: ButtonProps) {
  const Comp = asChild ? Slot.Root : "button";
  return (
    <Comp
      data-slot="button"
      className={cn(buttonVariants({ variant, size }), className)}
      {...props}
    />
  );
}
