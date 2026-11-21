import { createFileRoute, Link } from "@tanstack/react-router";
import { useQuery, useSuspenseQuery } from "@tanstack/react-query";
import { QrCode, Send, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { AppHeader, RiskFooter } from "@/components/AppHeader";
import { LimitBar } from "@/components/LimitBar";
import { OrderRow } from "@/components/OrderRow";
import { summaryQuery } from "@/lib/payments.queries";
import { balancesQuery } from "@/lib/settings.queries";

export const Route = createFileRoute("/_authenticated/dashboard")({
  head: () => ({
    meta: [
      { title: "Dashboard — PayLink" },
      { name: "description", content: "Your Binance Pay balance, limits and latest orders." },
      { property: "og:title", content: "Dashboard — PayLink" },
      { property: "og:description", content: "Your Binance Pay balance, limits and latest orders." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(summaryQuery),
  component: Dashboard,
});

function Dashboard() {
  const { data } = useSuspenseQuery(summaryQuery);
  const bal = useQuery(balancesQuery);
  const rows = bal.data?.wallets.flatMap((w) => w.rows) ?? [];
  const usd = rows.filter((r) => ["USDT", "USDC", "FDUSD"].includes(r.asset)).reduce((s, r) => s + r.free, 0);
  const errs = bal.data?.wallets.filter((w) => w.error) ?? [];
  return (
    <main className="mx-auto max-w-md px-5 pb-28">
      <AppHeader />
      <section className="rounded-2xl bg-card p-5">
        <div className="flex items-center justify-between text-sm text-muted-foreground">
          <span>Estimated balance</span>
          <button aria-label="Refresh balance" onClick={() => bal.refetch()}><RefreshCw className={`h-4 w-4 ${bal.isFetching ? "animate-spin" : ""}`} /></button>
        </div>
        <p className="mt-2 font-mono text-3xl font-semibold">{bal.isLoading ? "…" : usd.toFixed(2)} <span className="text-base text-muted-foreground">USDT</span></p>
        {rows.length > 0 && (
          <ul className="mt-4 grid gap-1.5 text-sm">
            {rows.map((r, i) => (
              <li key={i} className="flex justify-between"><span>{r.asset}</span><span className="font-mono">{r.free.toFixed(4)}{r.locked > 0 && <span className="text-muted-foreground"> (+{r.locked} locked)</span>}</span></li>
            ))}
          </ul>
        )}
        {!bal.isLoading && rows.length === 0 && errs.length === 2 && <p className="mt-3 text-xs text-destructive">Balance unavailable: {errs[0]?.error}</p>}
        <div className="mt-5 grid grid-cols-2 gap-2">
          <Button asChild><Link to="/pay"><QrCode className="h-4 w-4" />Receive</Link></Button>
          <Button asChild variant="secondary"><Link to="/send"><Send className="h-4 w-4" />Send</Link></Button>
        </div>
      </section>
      <div className="mt-3 grid grid-cols-2 gap-3"><LimitBar used={data.used} label="Received today" /><LimitBar used={data.sent} label="Sent today" /></div>
      <div className="mt-6 flex items-center justify-between"><h2 className="font-semibold">Recent orders</h2><Link to="/orders" className="text-sm text-primary">View all</Link></div>
      <ul className="mt-3 grid gap-2">
        {data.payments.length === 0 && <li className="rounded-xl bg-card p-4 text-center text-sm text-muted-foreground">No orders yet</li>}
        {data.payments.slice(0, 5).map((p: any) => <OrderRow key={p.id} p={p} />)}
      </ul>
      <RiskFooter />
    </main>
  );
}
