import { createFileRoute } from "@tanstack/react-router";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import jsQR from "jsqr";
import { ImageUp } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { AppHeader, RiskFooter } from "@/components/AppHeader";
import { LimitBar } from "@/components/LimitBar";
import { previewQr, payQr, refreshPayment } from "@/lib/payments.functions";
import { summaryQuery } from "@/lib/payments.queries";
import { PER_TRANSACTION_LIMIT } from "@/lib/limits";

export const Route = createFileRoute("/_authenticated/send")({
  head: () => ({
    meta: [
      { title: "Send — PayLink" },
      { name: "description", content: "Pay any personal Binance Pay QR or link from your wallet." },
      { property: "og:title", content: "Send — PayLink" },
      { property: "og:description", content: "Pay any personal Binance Pay QR or link from your wallet." },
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

type Qr = { checkoutId: string; bizType: string; nickname: string; currency: string; amount: number | null; hasPresetAmount: boolean; description: string };

function SendPage() {
  const { data } = useSuspenseQuery(summaryQuery);
  const qc = useQueryClient();
  const preview = useServerFn(previewQr);
  const pay = useServerFn(payQr);
  const refresh = useServerFn(refreshPayment);
  const [raw, setRaw] = useState("");
  const [qr, setQr] = useState<Qr | null>(null);
  const [amount, setAmount] = useState("");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState<{ id: string; status: string } | null>(null);

  useEffect(() => {
    if (!result || result.status !== "PENDING") return;
    const t = setInterval(async () => {
      const r = await refresh({ data: { id: result.id } }).catch(() => null);
      if (r && r.status !== "PENDING") { setResult({ ...result, status: r.status }); qc.invalidateQueries({ queryKey: ["summary"] }); }
    }, 4000);
    return () => clearInterval(t);
  }, [result]);

  async function load(text: string) {
    const v = text.trim();
    setRaw(v); setQr(null); setResult(null);
    if (!v) return;
    setBusy(true);
    try {
      const r = await preview({ data: { rawQr: v } });
      if ("error" in r && r.error) toast.error(r.error);
      else if ("qr" in r && r.qr) { setQr(r.qr); setAmount(r.qr.amount != null ? String(r.qr.amount) : ""); }
    } catch (err) { toast.error((err as Error).message); }
    finally { setBusy(false); }
  }

  async function onFile(f?: File) {
    if (!f) return;
    const txt = await decodeImage(f).catch(() => null);
    if (!txt) { toast.error("Could not read the QR. Try a clearer image."); return; }
    load(txt);
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!qr) return;
    if (!confirm(`Send ${amount} ${qr.currency} to ${qr.nickname || "receiver"}? This cannot be reversed.`)) return;
    setBusy(true);
    try {
      const r = await pay({ data: { rawQr: raw, amount: Number(amount), currency: qr.currency, note } });
      if ("error" in r && r.error) toast.error(r.error);
      else if ("id" in r && r.id) { setResult({ id: r.id, status: r.status }); setQr(null); setRaw(""); setNote(""); }
      qc.invalidateQueries({ queryKey: ["summary"] });
    } catch (err) { toast.error((err as Error).message); }
    finally { setBusy(false); }
  }

  return (
    <main className="mx-auto max-w-md px-5 pb-28">
      <AppHeader title="Send" />
      <LimitBar used={data.sent} label="Sent today" />

      <section className="mt-6 grid gap-3 rounded-2xl bg-card p-5">
        <Label htmlFor="raw">Binance Pay QR or link</Label>
        <Input id="raw" value={raw} onChange={(e) => setRaw(e.target.value)} onBlur={(e) => e.target.value.trim() && !qr && load(e.target.value)} placeholder="Paste a payment link" />
        <Button variant="secondary" asChild>
          <label className="cursor-pointer"><ImageUp className="h-4 w-4" />Upload / scan QR image
            <input type="file" accept="image/*" className="hidden" onChange={(e) => onFile(e.target.files?.[0])} />
          </label>
        </Button>
        {busy && !qr && <p className="text-sm text-muted-foreground">Fetching details from Binance…</p>}
      </section>

      {result && (
        <section className="mt-4 rounded-2xl bg-card p-5 text-center">
          <p className="text-sm text-muted-foreground">Payment status</p>
          <p className="mt-1 text-2xl font-semibold">{result.status === "PAID" ? "Sent successfully ✓" : result.status === "FAILED" ? "Failed" : "Processing..."}</p>
        </section>
      )}

      {qr && (
        <form onSubmit={submit} className="mt-4 grid gap-4 rounded-2xl bg-card p-5">
          <div className="rounded-lg bg-accent p-3 text-sm">
            <p className="text-muted-foreground">Receiver</p>
            <p className="text-lg font-semibold">{qr.nickname || "Unknown"}</p>
            {qr.description && <p className="text-muted-foreground">{qr.description}</p>}
          </div>
          <div className="grid gap-2"><Label htmlFor="amt">Amount ({qr.currency})</Label>
            <Input id="amt" type="number" inputMode="decimal" step="0.01" min="0.01" max={PER_TRANSACTION_LIMIT} required readOnly={qr.hasPresetAmount} value={amount} onChange={(e) => setAmount(e.target.value)} className="h-14 font-mono text-2xl" placeholder="0.00" /></div>
          <div className="grid gap-2"><Label htmlFor="n">Note</Label><Input id="n" maxLength={60} value={note} onChange={(e) => setNote(e.target.value)} /></div>
          <Button type="submit" size="lg" className="h-12" disabled={busy}>{busy ? "Sending…" : "Confirm & Pay"}</Button>
        </form>
      )}
      <RiskFooter />
    </main>
  );
}
