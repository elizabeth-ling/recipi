"use client";
// Copy to web/src/components/ui/tabs.tsx. Library (To make · Made) and
// profile (Ranked · To make · Posts) tabs. The active indicator is a shared
// layoutId element that slides between triggers. Spec: 09-ui-ux.md §5, §7.
import { motion } from "motion/react";
import { Tabs as TabsPrimitive } from "radix-ui";
import { useId, type ComponentProps, type ReactNode } from "react";

import { activeIndicator } from "@/lib/motion";
import { cn } from "@/lib/utils";

export const Tabs = TabsPrimitive.Root;
export const TabsContent = TabsPrimitive.Content;

export type TabItem = { value: string; label: ReactNode; count?: number };

/**
 * Controlled tab list: pass the same `value` the <Tabs> root has so the
 * indicator knows where to sit.
 */
export function TabsList({
  items,
  value,
  className,
  ...props
}: ComponentProps<typeof TabsPrimitive.List> & { items: TabItem[]; value: string }) {
  const layoutId = useId();
  return (
    <TabsPrimitive.List
      data-slot="tabs-list"
      className={cn("flex h-9 items-end gap-4 border-b border-border", className)}
      {...props}
    >
      {items.map((item) => (
        <TabsPrimitive.Trigger
          key={item.value}
          value={item.value}
          className={cn(
            "relative inline-flex h-9 items-center gap-1.5 text-small font-medium text-fg-tertiary",
            "hover:text-foreground data-[state=active]:text-foreground",
            "focus-visible:outline-offset-0",
          )}
        >
          {item.label}
          {item.count !== undefined && (
            <span className="text-caption tabular-nums text-fg-tertiary">{item.count}</span>
          )}
          {value === item.value && (
            <motion.span
              layoutId={layoutId}
              {...activeIndicator}
              aria-hidden
              className="absolute inset-x-0 -bottom-px h-0.5 rounded-full bg-accent"
            />
          )}
        </TabsPrimitive.Trigger>
      ))}
    </TabsPrimitive.List>
  );
}
