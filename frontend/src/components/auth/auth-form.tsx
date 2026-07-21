"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useMutation } from "@tanstack/react-query";
import { Loader2, Lock } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { clearAuth, persistAuth } from "@/lib/auth-storage";
import { api } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function AuthForm({ mode }: { mode: "login" | "register" }) {
  const router = useRouter();
  const setCurrentUser = useWorkspaceStore((state) => state.setCurrentUser);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const [email, setEmail] = useState("engineer@example.com");
  const [displayName, setDisplayName] = useState("Demo Engineer");
  const [password, setPassword] = useState("password123");

  const authenticate = useMutation({
    mutationFn: () => mode === "login"
      ? api.login(email, password)
      : api.register(email, displayName, password),
    onSuccess: (auth) => {
      persistAuth(auth);
      setCurrentUser(auth);
      setNotice(`Signed in as ${auth.displayName}`);
      router.push("/app");
    },
  });

  return (
    <main className="gb-shell min-h-screen text-foreground">
      <div className="mx-auto flex min-h-screen w-full max-w-[1120px] flex-col px-6">
        <header className="flex h-20 items-center justify-between border-b border-white/[0.07]">
          <Link href="/" className="flex items-center gap-3">
            <img
              src="/glassbox-mark.png"
              alt="Glassbox"
              className="size-10 rounded-xl object-cover"
            />
            <span className="text-lg font-semibold">Glassbox</span>
          </Link>
          <Button asChild variant="outline">
            <Link href={mode === "login" ? "/register" : "/login"}>
              {mode === "login" ? "Create account" : "Login"}
            </Link>
          </Button>
        </header>

        <section className="grid flex-1 items-center gap-10 py-12 lg:grid-cols-[minmax(0,1fr)_420px]">
          <div>
            <p className="text-sm text-muted-foreground">Operator access</p>
            <h1 className="mt-3 max-w-2xl text-4xl font-semibold leading-tight md:text-5xl">
              {mode === "login" ? "Sign in to your incident memory workspace." : "Create your Glassbox operator account."}
            </h1>
            <p className="mt-4 max-w-xl text-sm leading-6 text-muted-foreground">
              Authenticate before opening incidents, ingesting evidence, replaying decisions, or exporting audit trails.
            </p>
          </div>

          <form
            className="overflow-hidden rounded-xl border border-white/[0.07] bg-[#101318]"
            onSubmit={(event) => {
              event.preventDefault();
              authenticate.mutate();
            }}
          >
            <div className="border-b border-white/[0.07] bg-white/[0.018] px-5 py-4">
              <div className="flex items-center gap-2 text-sm text-muted-foreground">
                <Lock className="size-4 text-glassbox-live" />
                <span>{mode === "login" ? "Login" : "Register"}</span>
              </div>
            </div>
            <div className="space-y-4 p-5">
              <Input className="h-11 border-white/[0.08] bg-[#151920]" value={email} onChange={(event) => setEmail(event.target.value)} placeholder="email" type="email" />
              {mode === "register" ? (
                <Input className="h-11 border-white/[0.08] bg-[#151920]" value={displayName} onChange={(event) => setDisplayName(event.target.value)} placeholder="display name" />
              ) : null}
              <Input className="h-11 border-white/[0.08] bg-[#151920]" value={password} onChange={(event) => setPassword(event.target.value)} placeholder="password" type="password" />
              <Button className="h-11 w-full bg-glassbox-live text-background hover:bg-glassbox-live/85" disabled={authenticate.isPending}>
                {authenticate.isPending ? <Loader2 className="size-4 animate-spin" /> : <Lock className="size-4" />}
                {mode === "login" ? "Login" : "Create account"}
              </Button>
              {authenticate.error ? <p className="text-sm text-destructive">{authenticate.error.message}</p> : null}
              <button
                type="button"
                className="text-sm text-muted-foreground underline-offset-4 hover:text-foreground hover:underline"
                onClick={() => {
                  clearAuth();
                  setCurrentUser(null);
                  setNotice("Signed out");
                }}
              >
                Clear saved session
              </button>
            </div>
          </form>
        </section>
      </div>
    </main>
  );
}
