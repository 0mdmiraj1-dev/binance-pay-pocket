import { createFileRoute } from "@tanstack/react-router";
import { useSuspenseQuery } from "@tanstack/react-query";
import { AppHeader } from "@/components/AppHeader";
import { LimitBar } from "@/components/LimitBar";
import { StatusBadge } from "@/components/StatusBadge";
import { summaryQuery } from "@/lib/payments.queries";

export const Route = createFileRoute("/_authenticated/history")({
  head: () => ({
    meta: [
      { title: "History — PayLink" },
      { name: "description", content: "Apnar shob Binance Pay payment-er list." },
      { property: "og:title", content: "History — PayLink" },
      { property: "og:description", content: "Apnar shob Binance Pay payment-er list." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  loader: ({ context }) => context.queryClient.ensureQueryData(summaryQuery),
  component: HistoryPage,
});

function HistoryPage() {
  const { data } = useSuspenseQuery(summaryQuery);
  return (
    <main className="mx-auto max-w-md px-5 pb-16">
      <AppHeader />
      <div className="grid gap-2"><LimitBar used={data.used} label="Aaj receive" /><LimitBar used={data.sent} label="Aaj send" /></div>
      <ul className="mt-6 grid gap-2">
        {data.payments.length === 0 && <li className="text-center text-sm text-muted-foreground">Ekhono kono payment nai</li>}
        {data.payments.map((p: any) => (
          <li key={p.id} className="flex items-center justify-between rounded-lg border bg-card px-4 py-3">
            <div>
              <p className="font-mono font-bold">{p.direction === "send" ? "↑ -" : "↓ +"}${Number(p.amount).toFixed(2)}</p>
              <p className="text-xs text-muted-foreground">{p.description}{p.receiver ? ` → ${p.receiver}` : ""} · {new Date(p.created_at).toLocaleString()}</p>
            </div>
            <StatusBadge status={p.status} />
          </li>
        ))}
      </ul>
    </main>
  );
}
