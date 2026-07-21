"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import {
  ChevronLeft,
  ChevronRight,
  Clock3,
  Database,
  FileJson,
  GitBranch,
  Home,
  LogOut,
  Search,
  SendToBack,
  UserCircle,
} from "lucide-react";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { clearAuth, readAuth } from "@/lib/auth-storage";
import { useWorkspaceStore } from "@/lib/workspace-store";
import { cn } from "@/lib/utils";

const navItems = [
  {
    label: "Workspace",
    items: [
      { href: "/app", label: "Overview", icon: Home },
      { href: "/incidents", label: "Incidents", icon: GitBranch },
      { href: "/ingestion", label: "Ingestion", icon: SendToBack },
    ],
  },
  {
    label: "Evidence",
    items: [
      { href: "/memory", label: "Memory", icon: Database },
      { href: "/replay", label: "Replay", icon: Clock3 },
      { href: "/audit", label: "Audit", icon: FileJson },
    ],
  },
];

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const [collapsed, setCollapsed] = useState(false);
  const [mounted, setMounted] = useState(false);
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const setCurrentUser = useWorkspaceStore((state) => state.setCurrentUser);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const ensureSessionId = useWorkspaceStore((state) => state.ensureSessionId);
  const activeItem = navItems.flatMap((group) => group.items).find((item) => item.href === pathname);

  useEffect(() => {
    Promise.resolve(useWorkspaceStore.persist.rehydrate()).then(() => {
      ensureSessionId();
      setCurrentUser(readAuth());
      setMounted(true);
    });
  }, [ensureSessionId, setCurrentUser]);

  return (
    <main className="gb-shell min-h-screen text-foreground">
      <div className={cn("grid min-h-screen transition-[grid-template-columns] duration-300", collapsed ? "lg:grid-cols-[76px_minmax(0,1fr)]" : "lg:grid-cols-[312px_minmax(0,1fr)]")}>
        <aside className="sticky top-0 hidden h-screen border-r border-white/[0.08] bg-black/25 lg:block">
          <div className="flex h-full flex-col">
            <div className={cn("flex h-[86px] items-center border-b border-white/[0.08] px-4", collapsed ? "justify-center" : "justify-between")}>
              <Link href="/app" className="flex min-w-0 items-center gap-3">
                <img
                  src="/glassbox-mark.png"
                  alt="Glassbox"
                  className="size-12 shrink-0 rounded-xl object-cover"
                />
                {!collapsed ? (
                    <div className="min-w-0">
                      <div className="truncate text-lg font-semibold">Glassbox</div>
                      <div className="mt-0.5 truncate text-[0.95rem] text-muted-foreground">Incident memory</div>
                  </div>
                ) : null}
              </Link>
              {!collapsed ? (
                <Button variant="ghost" size="icon-sm" onClick={() => setCollapsed(true)} aria-label="Collapse sidebar">
                  <ChevronLeft className="size-4" />
                </Button>
              ) : null}
            </div>

            {collapsed ? (
              <Button className="mx-auto mt-3" variant="ghost" size="icon-sm" onClick={() => setCollapsed(false)} aria-label="Expand sidebar">
                <ChevronRight className="size-4" />
              </Button>
            ) : (
              <div className="px-3 pt-3">
                <div className="flex h-13 items-center gap-3 rounded-lg border border-white/[0.1] bg-white/[0.035] px-4 text-muted-foreground">
                  <Search className="size-5" />
                  <span className="text-base">Find</span>
                  <span className="ml-auto rounded-md border border-white/[0.1] px-2 py-0.5 text-sm">F</span>
                </div>
              </div>
            )}

            <nav className="flex-1 overflow-y-auto px-3 py-4">
              {navItems.map((group) => (
                <div key={group.label} className="mb-5">
                  {!collapsed ? <p className="mb-2 px-3 text-[0.95rem] font-medium text-muted-foreground">{group.label}</p> : null}
                  <div className="grid gap-1">
                    {group.items.map((item) => {
                      const active = pathname === item.href;
                      const Icon = item.icon;
                      return (
                        <Link
                          key={item.href}
                          href={item.href}
                          title={collapsed ? item.label : undefined}
                          className={cn(
                            "flex h-13 items-center rounded-lg text-[1.05rem] font-medium text-muted-foreground transition-colors hover:bg-white/[0.055] hover:text-foreground",
                            collapsed ? "justify-center px-0" : "gap-3 px-3",
                            active && "bg-white/[0.09] text-foreground"
                          )}
                        >
                          <Icon className={cn("size-5 shrink-0", active && "text-foreground")} />
                          {!collapsed ? <span>{item.label}</span> : null}
                        </Link>
                      );
                    })}
                  </div>
                </div>
              ))}
            </nav>

            <div className="border-t border-white/[0.08] p-3">
              {!mounted ? (
                <div className={cn("flex items-center rounded-lg px-2 py-2", collapsed ? "justify-center" : "gap-3")}>
                  <UserCircle className="size-8 shrink-0 text-muted-foreground" />
                  {!collapsed ? (
                    <div className="min-w-0 flex-1">
                      <div className="h-4 w-24 rounded bg-white/[0.06]" />
                      <div className="mt-2 h-3 w-36 rounded bg-white/[0.04]" />
                    </div>
                  ) : null}
                </div>
              ) : currentUser ? (
                <div className={cn("flex items-center rounded-lg px-2 py-2", collapsed ? "justify-center" : "gap-3")}>
                  <UserCircle className="size-8 shrink-0 text-muted-foreground" />
                  {!collapsed ? (
                    <>
                      <div className="min-w-0 flex-1">
                        <div className="truncate text-base">{currentUser.displayName}</div>
                        <div className="truncate text-sm text-muted-foreground">{currentUser.email}</div>
                      </div>
                      <button
                        type="button"
                        className="rounded-md p-1 text-muted-foreground transition-colors hover:bg-white/[0.06] hover:text-foreground"
                        aria-label="Sign out"
                        onClick={() => {
                          clearAuth();
                          setCurrentUser(null);
                          setNotice("Signed out");
                        }}
                      >
                        <LogOut className="size-5" />
                      </button>
                    </>
                  ) : null}
                </div>
              ) : (
                <div className={cn("grid gap-2", collapsed && "place-items-center")}>
                  <Link
                    href="/login"
                    title={collapsed ? "Login" : undefined}
                    className={cn(
                      "flex h-10 items-center rounded-lg text-base font-medium text-muted-foreground transition-colors hover:bg-white/[0.055] hover:text-foreground",
                      collapsed ? "w-10 justify-center" : "gap-3 px-3"
                    )}
                  >
                    <UserCircle className="size-5 shrink-0" />
                    {!collapsed ? <span>Login</span> : null}
                  </Link>
                  {!collapsed ? (
                    <Button asChild className="h-10 rounded-lg bg-glassbox-live text-background hover:bg-glassbox-live/85">
                      <Link href="/register">Create account</Link>
                    </Button>
                  ) : null}
                </div>
              )}
            </div>
          </div>
        </aside>

        <section className="min-w-0">
          <header className="sticky top-0 z-20 flex h-[72px] items-center justify-between border-b border-white/[0.08] bg-background/88 px-6 backdrop-blur">
            <div className="min-w-0">
              <p className="text-base font-semibold">{activeItem?.label ?? "Glassbox"}</p>
              <p className="mt-0.5 hidden truncate text-sm text-muted-foreground md:block">Glassbox workspace</p>
            </div>
            <div className="flex items-center gap-2">
              <Button asChild variant="ghost" size="icon" aria-label="Back to home">
                <Link href="/">
                  <LogOut className="size-4" />
                </Link>
              </Button>
            </div>
          </header>
          <div className="mx-auto max-w-[1500px] px-6 py-8">{children}</div>
        </section>
      </div>
    </main>
  );
}
