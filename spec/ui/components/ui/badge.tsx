// Copy to web/src/components/ui/badge.tsx (shadcn "badge", used as Tag/pill).
// Spec: spec/09-ui-ux.md §5 Tag / pill.
import { cva, type VariantProps } from "class-variance-authority";
import { Slot } from "radix-ui";
import type { ComponentProps } from "react";

import { cn } from "@/lib/utils";

export const badgeVariants = cva(
  "inline-flex h-5 shrink-0 items-center gap-1 rounded-full px-2 text-caption font-medium whitespace-nowrap tabular-nums [&_svg]:size-3",
  {
    variants: {
      variant: {
        // Secondary text, not tertiary: tertiary on --muted is 4.40:1 (fails AA).
        default: "bg-muted text-fg-secondary",
        active: "bg-accent text-accent-foreground",
        outline: "border border-border text-fg-secondary",
      },
    },
    defaultVariants: { variant: "default" },
  },
);

export type BadgeProps = ComponentProps<"span"> &
  VariantProps<typeof badgeVariants> & { asChild?: boolean };

export function Badge({ className, variant, asChild = false, ...props }: BadgeProps) {
  const Comp = asChild ? Slot.Root : "span";
  return <Comp data-slot="badge" className={cn(badgeVariants({ variant }), className)} {...props} />;
}
