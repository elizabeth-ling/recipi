"use client";
// Copy to web/src/components/ListRow.tsx. Spec: spec/09-ui-ux.md §5 List row.
// Used by: Made list (M06), followers/following and search results (M07),
// SAVED posts (M07/M08), inbox (M10), likers/savers dialogs.
import { motion } from "motion/react";
import Link from "next/link";
import type { ReactNode } from "react";

import { activeIndicator, listItem, press } from "@/lib/motion";
import { cn } from "@/lib/utils";

export type ListRowProps = {
  href: string;
  title: ReactNode;
  /** Parts of the meta line, joined with " · " (e.g. domain, time, count). */
  meta?: ReactNode[];
  leading?: ReactNode; // avatar, thumbnail, rank number
  trailing?: ReactNode; // score badge, follow button, row actions
  /** Keyboard (j/k) or route selection. Shows the yellow left indicator. */
  selected?: boolean;
  /** Shared by all rows of one list so the indicator slides between them. */
  indicatorId?: string;
  /** Index in the list, for the enter stagger (capped at 8 in lib/motion). */
  index?: number;
  /** Inbox "unread" rows: title in medium weight, foreground meta. */
  emphasis?: boolean;
  className?: string;
};

export function ListRow({
  href,
  title,
  meta,
  leading,
  trailing,
  selected = false,
  indicatorId = "list-row-indicator",
  index = 0,
  emphasis = false,
  className,
}: ListRowProps) {
  const metaParts = meta?.filter((part) => part !== null && part !== undefined && part !== false);
  return (
    <motion.li
      variants={listItem}
      custom={index}
      whileTap={press}
      // j/k moves DOM focus to the row link, so assistive tech follows focus;
      // `selected` is the visual state only (no aria-selected on a plain list).
      data-selected={selected || undefined}
      className={cn(
        "group relative flex min-h-9 items-center gap-3 rounded-md px-3 py-1.5",
        "hover:bg-surface data-selected:bg-surface",
        className,
      )}
    >
      {selected && (
        <motion.span
          layoutId={indicatorId}
          {...activeIndicator}
          aria-hidden
          className="absolute inset-y-1.5 left-0 w-0.5 rounded-full bg-accent"
        />
      )}
      {leading}
      <div className="min-w-0 flex-1">
        {/* The link covers the whole row; trailing controls sit above it (z-10). */}
        <Link
          href={href}
          className={cn(
            "block truncate font-serif text-subtitle text-foreground after:absolute after:inset-0 after:content-['']",
            "focus-visible:outline-offset-0",
            (emphasis || selected) && "font-medium",
          )}
        >
          {title}
        </Link>
        {metaParts && metaParts.length > 0 && (
          <p
            className={cn(
              "truncate text-small tabular-nums",
              emphasis ? "text-fg-secondary" : "text-fg-tertiary",
            )}
          >
            {metaParts.map((part, i) => (
              <span key={i}>
                {i > 0 && <span aria-hidden> · </span>}
                {part}
              </span>
            ))}
          </p>
        )}
      </div>
      {trailing && <div className="relative z-10 flex shrink-0 items-center gap-1">{trailing}</div>}
    </motion.li>
  );
}

/** Wrap rows in this so they stagger in and share dividers. */
export function List({ children, className }: { children: ReactNode; className?: string }) {
  return (
    <motion.ul
      initial="hidden"
      animate="visible"
      className={cn("divide-y divide-border", className)}
    >
      {children}
    </motion.ul>
  );
}
