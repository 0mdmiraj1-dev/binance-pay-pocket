import { createFileRoute } from "@tanstack/react-router";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { useEffect, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { toast } from "sonner";
import { Copy, ExternalLink, Share2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { AppHeader } from "@/components/AppHeader";
import { LimitBar } from "@/components/LimitBar";
import { StatusBadge } from "@/components/StatusBadge";
import { createPayment, refreshPayment } from "@/lib/payments.functions";
import { summaryQuery } from "@/lib/payments.queries";
import { PER_TRANSACTION_LIMIT } from "@/lib/limits";

export const Route = createFileRoute("/_authenticated/pay")({
  head: () => ({
    meta: [
      { title: "New payment — PayLink" },
      { name: "description", content: "Notun Binance Pay QR ba link toiri korun." },
      { property: "og:title", content: "New payment — PayLink" },
      { property: "og:description", content: "Notun Binance Pay QR ba link toiri korun." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(summaryQuery),
  component: PayPage,
});

type Payment = { id: string; amount: number; status: string; qr_content: string | null; checkout_url: string | null; description: string };

function PayPage() {
  const { data } = useSuspenseQuery(summaryQuery);
  const qc = useQueryClient();
  const create = useServerFn(createPayment);
  const refresh = useServerFn(refreshPayment);
  const [amount, setAmount] = useState("");
  const [desc, setDesc] = useState("");
  const [busy, setBusy] = useState(false);
  const [payment, setPayment] = useState<Payment | null>(null);

  useEffect(() => {
    if (!payment || !["INITIAL", "PENDING"].includes(payment.status)) return;
    const t = setInterval(async () => {
      const r = await refresh({ data: { id: payment.id } });
      if (r.status !== payment.status) {
        setPayment((p) => (p ? { ...p, status: r.status } : p));
        if (r.status === "PAID") toast.success("Payment received!");
        qc.invalidateQueries({ queryKey: ["summary"] });
      }
    }, 4000);
    return () => clearInterval(t);
  }, [payment, refresh, qc]);

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const r = await create({ data: { amount: Number(amount), description: desc } });
      if ("error" in r && r.error) { toast.error(r.error); return; }
      if ("payment" in r && r.payment) {
        setPayment(r.payment as Payment);
        qc.invalidateQueries({ queryKey: ["summary"] });
      }
    } catch (err) {
      toast.error((err as Error).message);
    } finally {
      setBusy(false);
    }
  }

  const link = payment?.checkout_url ?? "";

  return (
    <main className="mx-auto max-w-md px-5 pb-16">
      <AppHeader />
      <LimitBar used={data.used} />

      {!payment ? (
        <form onSubmit={submit} className="mt-6 grid gap-4 rounded-xl border bg-card p-5">
          <div className="grid gap-2">
            <Label htmlFor="amt">Amount (USDT)</Label>
            <Input id="amt" inputMode="decimal" type="number" step="0.01" min="0.01" max={PER_TRANSACTION_LIMIT} required value={amount} onChange={(e) => setAmount(e.target.value)} className="h-14 font-mono text-2xl" placeholder="0.00" />
            <p className="text-xs text-muted-foreground">Max ${PER_TRANSACTION_LIMIT} per transaction</p>
          </div>
          <div className="grid gap-2">
            <Label htmlFor="d">Description</Label>
            <Input id="d" maxLength={120} value={desc} onChange={(e) => setDesc(e.target.value)} placeholder="Order #123" />
          </div>
          <Button type="submit" size="lg" className="h-12" disabled={busy}>{busy ? "Toiri hocche..." : "Create payment"}</Button>
        </form>
      ) : (
        <section className="mt-6 rounded-xl border bg-card p-5 text-center">
          <div className="flex items-center justify-between">
            <span className="font-mono text-2xl font-bold">${Number(payment.amount).toFixed(2)}</span>
            <StatusBadge status={payment.status} />
          </div>
          {payment.qr_content && (
            <div className="mx-auto mt-5 w-fit rounded-xl bg-foreground p-4">
              <QRCodeSVG value={payment.qr_content} size={220} />
            </div>
          )}
          <p className="mt-3 text-sm text-muted-foreground">Binance app diye scan korun ba link share korun</p>
          {link && (
            <div className="mt-4 grid grid-cols-3 gap-2">
              <Button variant="secondary" onClick={() => { navigator.clipboard.writeText(link); toast.success("Link copied"); }}><Copy className="h-4 w-4" />Copy</Button>
              <Button variant="secondary" onClick={() => navigator.share ? navigator.share({ url: link, title: "Payment" }) : navigator.clipboard.writeText(link)}><Share2 className="h-4 w-4" />Share</Button>
              <Button variant="secondary" asChild><a href={link} target="_blank" rel="noreferrer"><ExternalLink className="h-4 w-4" />Open</a></Button>
            </div>
          )}
          <Button variant="outline" className="mt-4 w-full" onClick={() => { setPayment(null); setAmount(""); setDesc(""); }}>Notun payment</Button>
        </section>
      )}
    </main>
  );
}
