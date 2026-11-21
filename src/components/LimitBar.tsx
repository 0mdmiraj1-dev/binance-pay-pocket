import { DAILY_LIMIT } from "@/lib/limits";
export function LimitBar({ used, label = "Today's limit" }: { used: number; label?: string }) {
  const pct = Math.min(100, (used / DAILY_LIMIT) * 100);
  return (
    <div className="rounded-xl bg-card p-4">
      <div className="flex justify-between text-sm"><span className="text-muted-foreground">{label}</span><span className="font-mono">${used.toFixed(2)} / ${DAILY_LIMIT}</span></div>
      <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-muted"><div className="h-full bg-primary transition-all" style={{ width: `${pct}%` }} /></div>
      <p className="mt-2 text-xs text-muted-foreground">${Math.max(0, DAILY_LIMIT - used).toFixed(2)} remaining</p>
    </div>
  );
}
