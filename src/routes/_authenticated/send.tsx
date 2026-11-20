import { createFileRoute } from "@tanstack/react-router";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { useState } from "react";
import { toast } from "sonner";
import jsQR from "jsqr";
import { ImageUp, ExternalLink } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { AppHeader } from "@/components/AppHeader";
import { LimitBar } from "@/components/LimitBar";
import { sendPayout } from "@/lib/payments.functions";
import { summaryQuery } from "@/lib/payments.queries";
import { parseTarget, type ParsedTarget } from "@/lib/qr-parse";
import { PER_TRANSACTION_LIMIT } from "@/lib/limits";

export const Route = createFileRoute("/_authenticated/send")({
  head: () => ({
    meta: [
      { title: "Send — PayLink" },
      { name: "description", content: "QR ba link diye apnar Binance theke payment pathan." },
      { property: "og:title", content: "Send — PayLink" },
      { property: "og:description", content: "QR ba link diye apnar Binance theke payment pathan." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(summaryQuery),
  component: SendPage,
});

async function decodeImage(file: File): Promise<string | null> {
  const bmp = await createImageBitmap(file);
  const c = document.createElement("canvas");
  c.width = bmp.width; c.height = bmp.height;
  const ctx = c.getContext("2d")!;
  ctx.drawImage(bmp, 0, 0);
  const img = ctx.getImageData(0, 0, c.width, c.height);
  return jsQR(img.data, img.width, img.height)?.data ?? null;
}

function SendPage() {
  const { data } = useSuspenseQuery(summaryQuery);
  const qc = useQueryClient();
  const send = useServerFn(sendPayout);
  const [raw, setRaw] = useState("");
  const [target, setTarget] = useState<ParsedTarget | null>(null);
  const [payId, setPayId] = useState("");
  const [amount, setAmount] = useState("");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);

  function analyze(v: string) {
    setRaw(v);
    const t = v.trim() ? parseTarget(v) : null;
    setTarget(t);
    if (t?.kind === "payid") setPayId(t.payId);
  }

  async function onFile(f?: File) {
    if (!f) return;
    const txt = await decodeImage(f).catch(() => null);
    if (!txt) { toast.error("QR porte parlam na. Clear chhobi din."); return; }
    analyze(txt);
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!confirm(`${payId} ke $${amount} USDT pathaben? Eta ferot ana jabe na.`)) return;
    setBusy(true);
    try {
      const r = await send({ data: { payId, amount: Number(amount), note } });
      if ("error" in r && r.error) toast.error(r.error);
      else { toast.success("Taka pathano hoyeche!"); setAmount(""); setNote(""); }
      qc.invalidateQueries({ queryKey: ["summary"] });
    } catch (err) { toast.error((err as Error).message); }
    finally { setBusy(false); }
  }

  return (
    <main className="mx-auto max-w-md px-5 pb-16">
      <AppHeader />
      <LimitBar used={data.sent} label="Aaj pathano" />

      <section className="mt-6 grid gap-3 rounded-xl border bg-card p-5">
        <Label htmlFor="raw">QR ba payment link</Label>
        <Input id="raw" value={raw} onChange={(e) => analyze(e.target.value)} placeholder="Link paste korun ba Pay ID likhun" />
        <Button variant="secondary" asChild>
          <label className="cursor-pointer"><ImageUp className="h-4 w-4" />QR chhobi upload / scan
            <input type="file" accept="image/*" capture="environment" className="hidden" onChange={(e) => onFile(e.target.files?.[0])} />
          </label>
        </Button>

        {target?.kind === "merchant" && (
          <div className="rounded-lg bg-accent p-3 text-sm">
            Eta dokaner checkout link. Binance eta API diye auto pay korte dey na — Binance app-e khule confirm korun.
            <Button asChild className="mt-3 w-full"><a href={target.url} target="_blank" rel="noreferrer"><ExternalLink className="h-4 w-4" />Binance-e khulun</a></Button>
          </div>
        )}
        {target?.kind === "personal_link" && (
          <p className="rounded-lg bg-accent p-3 text-sm">Link theke Pay ID paoa gelo na. Nicher box-e receiver-er Binance Pay ID likhun.</p>
        )}
        {target?.kind === "unknown" && <p className="text-sm text-destructive">Ei link chinte parlam na.</p>}
      </section>

      {target && target.kind !== "merchant" && target.kind !== "unknown" && (
        <form onSubmit={submit} className="mt-4 grid gap-4 rounded-xl border bg-card p-5">
          <div className="grid gap-2"><Label htmlFor="pid">Receiver Pay ID</Label>
            <Input id="pid" inputMode="numeric" pattern="\d{6,12}" required value={payId} onChange={(e) => setPayId(e.target.value)} className="font-mono" /></div>
          <div className="grid gap-2"><Label htmlFor="amt">Amount (USDT)</Label>
            <Input id="amt" type="number" inputMode="decimal" step="0.01" min="0.01" max={PER_TRANSACTION_LIMIT} required value={amount} onChange={(e) => setAmount(e.target.value)} className="h-14 font-mono text-2xl" placeholder="0.00" /></div>
          <div className="grid gap-2"><Label htmlFor="n">Note</Label><Input id="n" maxLength={60} value={note} onChange={(e) => setNote(e.target.value)} /></div>
          <Button type="submit" size="lg" className="h-12" disabled={busy}>{busy ? "Pathacchi..." : "Send"}</Button>
        </form>
      )}
    </main>
  );
}
