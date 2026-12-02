import { cn } from "@/lib/utils";

const SIZES = { 20: "size-5", 24: "size-6", 32: "size-8", 56: "size-14" } as const;

export interface AvatarProps {
  name: string;
  src?: string | null;
  size?: keyof typeof SIZES;
  className?: string;
}

/** Round avatar; initials on --muted when there's no photo (09-ui-ux.md §5 Avatar). */
export function Avatar({ name, src, size = 32, className }: AvatarProps) {
  const classes = cn("inline-flex shrink-0 rounded-full", SIZES[size], className);
  if (src) {
    // eslint-disable-next-line @next/next/no-img-element -- media URLs are plain images (08-security.md)
    return <img src={src} alt="" className={cn(classes, "object-cover")} />;
  }
  return (
    <span
      aria-hidden="true"
      className={cn(
        classes,
        "items-center justify-center bg-muted text-caption font-medium text-fg-secondary select-none",
      )}
    >
      {initials(name)}
    </span>
  );
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  const first = parts[0]?.[0] ?? "?";
  const last = parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? "") : "";
  return (first + last).toUpperCase();
}
