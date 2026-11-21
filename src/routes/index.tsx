import { createFileRoute, Link } from "@tanstack/react-router";
import { QrCode, ShieldCheck, Gauge } from "lucide-react";
import { Button } from "@/components/ui/button";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "PayLink — Binance Pay QR & Link payments" },
      { name: "description", content: "Receive and send Binance Pay payments by QR or link. $50 per transaction, $100 per day." },
      { property: "og:title", content: "PayLink — Binance Pay QR & Link payments" },
      { property: "og:description", content: "Receive and send Binance Pay payments by QR or link with safe limits." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary_large_image" },
    ],
  }),
  component: Index,
});

function Index() {
  return (
    <main className="mx-auto flex min-h-screen max-w-xl flex-col justify-center px-6 py-16">
      <p className="font-mono text-xs uppercase tracking-[0.3em] text-primary">Binance Pay</p>
      <h1 className="mt-4 text-5xl font-bold leading-tight">Pay and get paid<br />with Binance Pay.</h1>
      <p className="mt-4 text-muted-foreground">Generate QR codes and links, pay personal QRs, and track every order in real time.</p>
      <div className="mt-8 grid gap-3">
        {[
          [QrCode, "Instant QR & checkout link"],
          [Gauge, "$50 per transaction · $100 per day"],
          [ShieldCheck, "Keys encrypted on the server, only you can sign in"],
        ].map(([Icon, t], i) => {
          const I = Icon as typeof QrCode;
          return (
            <div key={i} className="flex items-center gap-3 rounded-lg border bg-card px-4 py-3">
              <I className="h-5 w-5 text-primary" />
              <span>{t as string}</span>
            </div>
          );
        })}
      </div>
      <Button asChild size="lg" className="mt-10 h-12 text-base">
        <Link to="/dashboard">Get started</Link>
      </Button>
    </main>
  );
}
