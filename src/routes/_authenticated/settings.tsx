import { createFileRoute, useNavigate } from "@tanstack/react-router";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { useState } from "react";
import { toast } from "sonner";
import { KeyRound, LogOut, PlugZap } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { AppHeader, RiskFooter } from "@/components/AppHeader";
import { supabase } from "@/integrations/supabase/client";
import { saveKeys, testConnection } from "@/lib/settings.functions";
import { settingsQuery } from "@/lib/settings.queries";
import { DAILY_LIMIT, PER_TRANSACTION_LIMIT } from "@/lib/limits";

export const Route = createFileRoute("/_authenticated/settings")({
  head: () => ({
    meta: [
      { title: "Settings — PayLink" },
      { name: "description", content: "Manage your Binance Pay API keys and account." },
      { property: "og:title", content: "Settings — PayLink" },
      { property: "og:description", content: "Manage your Binance Pay API keys and account." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(settingsQuery),
  component: SettingsPage,
});

function SettingsPage() {
  const { data } = useSuspenseQuery(settingsQuery);
  const qc = useQueryClient();
  const navigate = useNavigate();
  const save = useServerFn(saveKeys);
  const test = useServerFn(testConnection);
  const [apiKey, setApiKey] = useState("");
  const [secret, setSecret] = useState("");
  const [busy, setBusy] = useState(false);

  async function onSave(e: React.FormEvent) {
    e.preventDefault(); setBusy(true);
    try {
      const r = await save({ data: { apiKey, secretKey: secret } });
      if ("error" in r && r.error) toast.error(r.error);
      else { toast.success("API keys saved securely"); setApiKey(""); setSecret(""); qc.invalidateQueries(); }
    } catch (err) { toast.error((err as Error).message); } finally { setBusy(false); }
  }
  async function onTest() {
    setBusy(true);
    const r = await test().catch((e) => ({ error: (e as Error).message }));
    setBusy(false);
    if ("error" in r && r.error) toast.error(r.error); else toast.success("Connected to Binance Pay");
  }
  async function signOut() {
    await qc.cancelQueries(); qc.clear(); await supabase.auth.signOut(); navigate({ to: "/auth", replace: true });
  }
  return (
    <main className="mx-auto max-w-md px-5 pb-28">
      <AppHeader title="Settings" />
      <form onSubmit={onSave} className="grid gap-4 rounded-2xl bg-card p-5">
        <div className="flex items-center gap-2"><KeyRound className="h-4 w-4 text-primary" /><h2 className="font-semibold">Binance Pay API</h2></div>
        <p className="text-xs text-muted-foreground">{data.hasOwnKeys ? "Your own keys are saved (hidden). Enter new ones to replace them." : "Using the app's default keys. Enter yours to override."}</p>
        <div className="grid gap-2"><Label htmlFor="ak">API Key</Label><Input id="ak" autoComplete="off" value={apiKey} onChange={(e) => setApiKey(e.target.value)} placeholder={data.hasOwnKeys ? "••••••••••••" : "Paste API key"} required /></div>
        <div className="grid gap-2"><Label htmlFor="sk">Secret Key</Label><Input id="sk" type="password" autoComplete="off" value={secret} onChange={(e) => setSecret(e.target.value)} placeholder={data.hasOwnKeys ? "••••••••••••" : "Paste secret key"} required /></div>
        <Button type="submit" disabled={busy}>Save keys</Button>
        <Button type="button" variant="secondary" onClick={onTest} disabled={busy}><PlugZap className="h-4 w-4" />Test connection</Button>
      </form>
      <section className="mt-3 rounded-2xl bg-card p-5 text-sm">
        <h2 className="font-semibold">Limits</h2>
        <div className="mt-3 flex justify-between"><span className="text-muted-foreground">Per transaction</span><span className="font-mono">${PER_TRANSACTION_LIMIT}</span></div>
        <div className="mt-1 flex justify-between"><span className="text-muted-foreground">Per day (each direction)</span><span className="font-mono">${DAILY_LIMIT}</span></div>
      </section>
      <Button variant="outline" className="mt-3 w-full" onClick={signOut}><LogOut className="h-4 w-4" />Sign out</Button>
      <RiskFooter />
    </main>
  );
}
