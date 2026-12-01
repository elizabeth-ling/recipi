// Copy to web/src/components/EmptyState.tsx (M04). Spec: 09-ui-ux.md §5.
// Serif 20px headline, one 13px secondary line, one action.
import type { ReactNode } from "react";

import { cn } from "@/lib/utils";

export function EmptyState({
  title,
  description,
  action,
  className,
}: {
  title: string;
  description: string;
  action?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("flex flex-col items-start gap-1 py-12", className)}>
      <h2 className="font-serif text-title font-normal">{title}</h2>
      <p className="max-w-prose text-body text-fg-secondary">{description}</p>
      {action && <div className="mt-3">{action}</div>}
    </div>
  );
}
