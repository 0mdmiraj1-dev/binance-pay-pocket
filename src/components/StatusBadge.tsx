import { cn } from "@/lib/utils";
export function StatusBadge({ status }: { status: string }) {
  const tone = status === "PAID" || status === "SUCCESS" ? "bg-success/15 text-success" : ["INITIAL", "PENDING"].includes(status) ? "bg-primary/15 text-primary" : "bg-destructive/15 text-destructive";
  return <span className={cn("rounded-full px-2.5 py-0.5 font-mono text-xs", tone)}>{status}</span>;
}
