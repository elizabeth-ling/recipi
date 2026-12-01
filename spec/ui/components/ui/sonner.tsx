"use client";
// Copy to web/src/components/ui/sonner.tsx. Spec: spec/09-ui-ux.md §5 Toasts.
// Small, bottom-center, neutral. Yellow only for an "Undo" action:
//   toast("Removed from To make", { action: { label: "Undo", onClick } })
import { Toaster as Sonner, type ToasterProps } from "sonner";

export function Toaster(props: ToasterProps) {
  return (
    <Sonner
      position="bottom-center"
      theme="system"
      gap={8}
      visibleToasts={3}
      toastOptions={{
        unstyled: true,
        classNames: {
          toast:
            "flex w-full items-center gap-3 rounded-lg border border-border bg-popover px-3 py-2 text-small text-foreground shadow-popover",
          title: "font-medium",
          description: "text-fg-secondary",
          actionButton:
            "ml-auto h-7 shrink-0 rounded-md bg-accent px-2.5 text-small font-medium text-accent-foreground hover:bg-accent-hover",
          cancelButton:
            "h-7 shrink-0 rounded-md px-2.5 text-small text-fg-secondary hover:bg-muted",
          error: "[&_[data-title]]:text-destructive",
          icon: "[&_svg]:size-3.5 text-fg-tertiary",
        },
      }}
      {...props}
    />
  );
}
