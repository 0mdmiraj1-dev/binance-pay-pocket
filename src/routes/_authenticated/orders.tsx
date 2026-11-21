import { createFileRoute } from "@tanstack/react-router";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { AppHeader, RiskFooter } from "@/components/AppHeader";
import { OrderRow } from "@/components/OrderRow";
import { StatusBadge } from "@/components/StatusBadge";
import { refreshPayment } from "@/lib/payments.functions";
import { summaryQuery } from "@/lib/payments.queries";

export const Route = createFileRoute("/_authenticated/orders")({
  head: () => ({
    meta: [
      { title: "Orders — PayLink" },
      { name: "description", content: "All your Binance Pay sent and received orders." },
      { property: "og:title", content: "Orders — PayLink" },
      { property: "og:description", content: "All your Binance Pay sent and received orders." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(summaryQuery),
  component: OrdersPage,
});

const DIRS = ["all", "receive", "send"] as const;
const STATUSES = ["all", "PAID", "PENDING", "FAILED"] as const;

function OrdersPage() {
  const { data } = useSuspenseQuery(summaryQuery);
  const qc = useQueryClient();
  const refresh = useServerFn(refreshPayment);
  const [dir, setDir] = useState<(typeof DIRS)[number]>("all");
  const [st, setSt] = useState<(typeof STATUSES)[number]>("all");
  const [sel, setSel] = useState<any>(null);
  const list = data.payments.filter((p: any) => (dir === "all" || (p.direction ?? "receive") === dir) && (st === "all" || (st === "PENDING" ? ["INITIAL", "PENDING"].includes(p.status) : st === "FAILED" ? !["PAID", "INITIAL", "PENDING"].includes(p.status) : p.status === st)));
  async function recheck() {
    const r = await refresh({ data: { id: sel.id } });
    setSel({ ...sel, status: r.status }); toast.success(`Status: ${r.status}`);
    qc.invalidateQueries({ queryKey: ["summary"] });
  }
  const chip = (on: boolean) => `rounded-full px-3 py-1 text-xs ${on ? "bg-primary text-primary-foreground" : "bg-card text-muted-foreground"}`;
  return (
    <main className="mx-auto max-w-md px-5 pb-28">
      <AppHeader title="Orders" />
      <div className="flex gap-2">{DIRS.map((d) => <button key={d} className={chip(dir === d)} onClick={() => setDir(d)}>{d === "all" ? "All" : d === "send" ? "Sent" : "Received"}</button>)}</div>
      <div className="mt-2 flex gap-2">{STATUSES.map((s) => <button key={s} className={chip(st === s)} onClick={() => setSt(s)}>{s === "all" ? "Any status" : s}</button>)}</div>
      <ul className="mt-4 grid gap-2">
        {list.length === 0 && <li className="rounded-xl bg-card p-4 text-center text-sm text-muted-foreground">No orders match</li>}
        {list.map((p: any) => <OrderRow key={p.id} p={p} onClick={() => setSel(p)} />)}
      </ul>
      <Sheet open={!!sel} onOpenChange={(o) => !o && setSel(null)}>
        <SheetContent side="bottom" className="rounded-t-2xl">
          {sel && (<>
            <SheetHeader><SheetTitle>Order details</SheetTitle></SheetHeader>
            <dl className="mt-4 grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 px-4 text-sm">
              <dt className="text-muted-foreground">Amount</dt><dd className="font-mono">{Number(sel.amount).toFixed(2)} {sel.currency ?? "USDT"}</dd>
              <dt className="text-muted-foreground">Type</dt><dd>{sel.direction === "send" ? "Sent" : "Received"}</dd>
              <dt className="text-muted-foreground">Status</dt><dd><StatusBadge status={sel.status} /></dd>
              {sel.receiver && <><dt className="text-muted-foreground">Receiver</dt><dd>{sel.receiver}</dd></>}
              <dt className="text-muted-foreground">Note</dt><dd>{sel.description}</dd>
              <dt className="text-muted-foreground">Reference</dt><dd className="break-all font-mono text-xs">{sel.merchant_trade_no}</dd>
              {sel.pay_order_id && <><dt className="text-muted-foreground">Pay order</dt><dd className="break-all font-mono text-xs">{sel.pay_order_id}</dd></>}
              <dt className="text-muted-foreground">Created</dt><dd>{new Date(sel.created_at).toLocaleString()}</dd>
            </dl>
            <div className="grid gap-2 p-4">
              {sel.checkout_url && <Button variant="secondary" asChild><a href={sel.checkout_url} target="_blank" rel="noreferrer">Open checkout</a></Button>}
              <Button onClick={recheck}>Refresh status</Button>
            </div>
          </>)}
        </SheetContent>
      </Sheet>
      <RiskFooter />
    </main>
  );
}
