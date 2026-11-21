import { Link } from "@tanstack/react-router";
import { Home, QrCode, Send, ListOrdered, Settings, ShieldCheck } from "lucide-react";

const tabs = [
  { to: "/dashboard", label: "Home", icon: Home },
  { to: "/pay", label: "Receive", icon: QrCode },
  { to: "/send", label: "Send", icon: Send },
  { to: "/orders", label: "Orders", icon: ListOrdered },
  { to: "/settings", label: "Settings", icon: Settings },
] as const;

export function AppHeader({ title }: { title?: string }) {
  return (
    <>
      <header className="flex items-center justify-between py-5">
        <Link to="/dashboard" className="flex items-center gap-2 font-bold">
          <span className="grid h-7 w-7 place-items-center rounded-md bg-primary text-primary-foreground">₿</span>
          Pay<span className="text-primary">Link</span>
        </Link>
        {title && <span className="text-sm font-medium text-muted-foreground">{title}</span>}
      </header>
      <nav className="fixed inset-x-0 bottom-0 z-40 border-t bg-card/95 backdrop-blur">
        <div className="mx-auto grid max-w-md grid-cols-5">
          {tabs.map(({ to, label, icon: Icon }) => (
            <Link key={to} to={to} className="flex flex-col items-center gap-1 py-2.5 text-[11px] text-muted-foreground" activeProps={{ className: "text-primary" }}>
              <Icon className="h-5 w-5" />{label}
            </Link>
          ))}
        </div>
      </nav>
    </>
  );
}

export function RiskFooter() {
  return (
    <p className="mt-10 flex items-center justify-center gap-1.5 text-xs text-muted-foreground">
      <ShieldCheck className="h-3.5 w-3.5 text-primary" /> Protected by Binance Risk
    </p>
  );
}

