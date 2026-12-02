"use client";
import {
  BookOpenIcon,
  HouseIcon,
  LogOutIcon,
  MenuIcon,
  MessageCircleIcon,
  SettingsIcon,
  UserIcon,
  type LucideIcon,
} from "lucide-react";
import { LayoutGroup, motion } from "motion/react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Dialog as DialogPrimitive } from "radix-ui";
import { useState, type ReactNode } from "react";

import { Avatar } from "@/components/Avatar";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Tooltip } from "@/components/ui/tooltip";
import { useSession } from "@/lib/auth/useSession";
import { activeIndicator } from "@/lib/motion";
import { cn } from "@/lib/utils";

interface NavItem {
  href: string;
  label: string;
  icon: LucideIcon;
}

// Library (M04) and Messages (M10) are placeholders until their milestones.
const NAV: NavItem[] = [
  { href: "/", label: "Feed", icon: HouseIcon },
  { href: "/library", label: "Library", icon: BookOpenIcon },
  { href: "/messages", label: "Messages", icon: MessageCircleIcon },
];

function isActive(pathname: string, href: string): boolean {
  return href === "/" ? pathname === "/" : pathname === href || pathname.startsWith(`${href}/`);
}

/** App shell (09-ui-ux.md §4): 220px sidebar ≥ 768px, top bar + left sheet below. */
export function AppShell({ children }: { children: ReactNode }) {
  const [sheetOpen, setSheetOpen] = useState(false);

  return (
    <div className="min-h-dvh">
      <aside className="fixed inset-y-0 left-0 hidden w-sidebar flex-col border-r border-border bg-background md:flex">
        <SidebarContent idPrefix="sidebar" />
      </aside>

      <header className="sticky top-0 z-40 flex h-11 items-center justify-between border-b border-border bg-background px-3 md:hidden">
        <Wordmark />
        <DialogPrimitive.Root open={sheetOpen} onOpenChange={setSheetOpen}>
          <Tooltip label="Open navigation">
            <DialogPrimitive.Trigger asChild>
              <Button variant="ghost" size="icon-sm" aria-label="Open navigation">
                <MenuIcon strokeWidth={1.5} aria-hidden="true" />
              </Button>
            </DialogPrimitive.Trigger>
          </Tooltip>
          <DialogPrimitive.Portal>
            <DialogPrimitive.Overlay className="fixed inset-0 z-50 bg-foreground/10 data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=closed]:duration-120 data-[state=open]:animate-in data-[state=open]:fade-in-0 data-[state=open]:duration-180" />
            <DialogPrimitive.Content
              className={cn(
                "fixed inset-y-0 left-0 z-50 flex w-[260px] flex-col border-r border-border bg-popover shadow-popover outline-hidden",
                "data-[state=open]:animate-in data-[state=open]:fade-in-0 data-[state=open]:slide-in-from-left-2 data-[state=open]:duration-180 data-[state=open]:ease-standard",
                "data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=closed]:duration-120",
              )}
            >
              <DialogPrimitive.Title className="sr-only">Navigation</DialogPrimitive.Title>
              <DialogPrimitive.Description className="sr-only">
                Main navigation and account menu
              </DialogPrimitive.Description>
              <SidebarContent idPrefix="sheet" onNavigate={() => setSheetOpen(false)} />
            </DialogPrimitive.Content>
          </DialogPrimitive.Portal>
        </DialogPrimitive.Root>
      </header>

      <div className="md:pl-(--container-sidebar)">{children}</div>
    </div>
  );
}

function Wordmark() {
  return (
    <Link href="/" className="font-serif text-subtitle text-foreground">
      Recipi
    </Link>
  );
}

function SidebarContent({ idPrefix, onNavigate }: { idPrefix: string; onNavigate?: () => void }) {
  const pathname = usePathname();
  return (
    <div className="flex h-full flex-col px-3 py-4">
      <div className="px-2 pb-4">
        <Wordmark />
      </div>
      {/* TODO(M07): user search goes here. */}
      <nav aria-label="Main">
        <LayoutGroup id={idPrefix}>
          <ul className="grid gap-px">
            {NAV.map((item) => (
              <li key={item.href}>
                <NavLink
                  item={item}
                  active={isActive(pathname, item.href)}
                  onNavigate={onNavigate}
                />
              </li>
            ))}
          </ul>
        </LayoutGroup>
      </nav>
      <div className="mt-auto">
        <AccountMenu onNavigate={onNavigate} />
      </div>
    </div>
  );
}

function NavLink({
  item,
  active,
  onNavigate,
}: {
  item: NavItem;
  active: boolean;
  onNavigate?: (() => void) | undefined;
}) {
  const Icon = item.icon;
  return (
    <Link
      href={item.href}
      onClick={onNavigate}
      aria-current={active ? "page" : undefined}
      className={cn(
        "relative flex h-8 items-center gap-2 rounded-md px-2 text-small",
        active
          ? "font-medium text-foreground"
          : "text-fg-secondary hover:bg-muted hover:text-foreground",
      )}
    >
      {active ? (
        <motion.span
          layoutId="nav-active"
          {...activeIndicator}
          aria-hidden="true"
          className="absolute inset-y-1.5 -left-1 w-0.5 rounded-full bg-accent"
        />
      ) : null}
      <Icon
        aria-hidden="true"
        strokeWidth={1.5}
        className={cn("size-4", active ? "text-foreground" : "text-fg-tertiary")}
      />
      {item.label}
    </Link>
  );
}

function AccountMenu({ onNavigate }: { onNavigate?: (() => void) | undefined }) {
  const { user, logout } = useSession();
  const router = useRouter();
  if (!user) return null;

  const go = (href: string) => {
    onNavigate?.();
    router.push(href);
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <button
          type="button"
          className="flex h-9 w-full items-center gap-2 rounded-md px-2 text-left text-small hover:bg-muted"
        >
          <Avatar name={user.displayName} src={user.avatar?.thumbUrl} size={24} />
          <span className="truncate font-medium">{user.displayName}</span>
        </button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start" side="top" className="w-48">
        <DropdownMenuItem onSelect={() => go(`/u/${user.username}`)}>
          <UserIcon strokeWidth={1.5} aria-hidden="true" />
          Profile
        </DropdownMenuItem>
        <DropdownMenuItem onSelect={() => go("/settings")}>
          <SettingsIcon strokeWidth={1.5} aria-hidden="true" />
          Settings
        </DropdownMenuItem>
        <DropdownMenuSeparator />
        <DropdownMenuItem
          onSelect={() => {
            onNavigate?.();
            void logout();
          }}
        >
          <LogOutIcon strokeWidth={1.5} aria-hidden="true" />
          Log out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
