import { ArrowDownLeft, ArrowUpRight } from "lucide-react";
import { StatusBadge } from "./StatusBadge";
export function OrderRow({ p, onClick }: { p: any; onClick?: () => void }) {
  const out = p.direction === "send";
  const Icon = out ? ArrowUpRight : ArrowDownLeft;
  return (
    <li onClick={onClick} className={`flex items-center gap-3 rounded-xl bg-card px-4 py-3 ${onClick ? "cursor-pointer" : ""}`}>
      <span className={`grid h-9 w-9 place-items-center rounded-full ${out ? "bg-destructive/15 text-destructive" : "bg-success/15 text-success"}`}><Icon className="h-4 w-4" /></span>
      <div className="min-w-0 flex-1">
        <p className="truncate text-sm font-medium">{out ? `Sent${p.receiver ? ` to ${p.receiver}` : ""}` : "Received"} · {p.description}</p>
        <p className="text-xs text-muted-foreground">{new Date(p.created_at).toLocaleString()}</p>
      </div>
      <div className="text-right">
        <p className="font-mono text-sm font-semibold">{out ? "-" : "+"}{Number(p.amount).toFixed(2)} {p.currency ?? "USDT"}</p>
        <StatusBadge status={p.status} />
      </div>
    </li>
  );
}
