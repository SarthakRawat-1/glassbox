"use client";

import { useMutation } from "@tanstack/react-query";
import { Loader2, Lock, LogOut } from "lucide-react";
import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { clearAuth, persistAuth } from "@/lib/auth-storage";
import { api } from "@/lib/api";
import { useWorkspaceStore } from "@/lib/workspace-store";

export function AccountPanel() {
  const currentUser = useWorkspaceStore((state) => state.currentUser);
  const setCurrentUser = useWorkspaceStore((state) => state.setCurrentUser);
  const setNotice = useWorkspaceStore((state) => state.setNotice);
  const [authMode, setAuthMode] = useState<"login" | "register">("login");
  const [authEmail, setAuthEmail] = useState("engineer@example.com");
  const [authName, setAuthName] = useState("Demo Engineer");
  const [authPassword, setAuthPassword] = useState("password123");

  const authenticate = useMutation({
    mutationFn: () => authMode === "login"
      ? api.login(authEmail, authPassword)
      : api.register(authEmail, authName, authPassword),
    onSuccess: (auth) => {
      persistAuth(auth);
      setCurrentUser(auth);
      setNotice(`Signed in as ${auth.displayName}`);
    },
  });

  const logout = useMutation({
    mutationFn: api.logout,
    onSettled: () => {
      clearAuth();
      setCurrentUser(null);
      setNotice("Signed out");
    },
  });

  return (
    <Card className="gb-panel">
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-sm">
          <Lock className="size-4 text-glassbox-live" />
          Operator
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-3">
        {currentUser ? (
          <>
            <div className="rounded-lg bg-white/[0.035] p-3 text-xs">
              <p className="font-medium">{currentUser.displayName}</p>
              <p className="break-all text-muted-foreground">{currentUser.email}</p>
              <Badge className="mt-2 bg-glassbox-resolved text-background">{currentUser.role}</Badge>
            </div>
            <Button className="w-full" variant="outline" onClick={() => logout.mutate()} disabled={logout.isPending}>
              {logout.isPending ? <Loader2 className="size-4 animate-spin" /> : <LogOut className="size-4" />}
              Sign out
            </Button>
          </>
        ) : (
          <>
            <Select value={authMode} onValueChange={(value) => setAuthMode(value as "login" | "register")}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="login">Login</SelectItem>
                <SelectItem value="register">Register</SelectItem>
              </SelectContent>
            </Select>
            <Input value={authEmail} onChange={(event) => setAuthEmail(event.target.value)} placeholder="email" />
            {authMode === "register" ? (
              <Input value={authName} onChange={(event) => setAuthName(event.target.value)} placeholder="display name" />
            ) : null}
            <Input value={authPassword} onChange={(event) => setAuthPassword(event.target.value)} placeholder="password" type="password" />
            <Button className="w-full" onClick={() => authenticate.mutate()} disabled={authenticate.isPending}>
              {authenticate.isPending ? <Loader2 className="size-4 animate-spin" /> : <Lock className="size-4" />}
              {authMode === "login" ? "Login" : "Register"}
            </Button>
          </>
        )}
        {authenticate.error ? <p className="text-xs text-destructive">{authenticate.error.message}</p> : null}
      </CardContent>
    </Card>
  );
}
