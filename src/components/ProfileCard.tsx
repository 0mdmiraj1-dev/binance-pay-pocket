import { useState } from "react";
import { useSuspenseQuery, useQueryClient } from "@tanstack/react-query";
import { useServerFn } from "@tanstack/react-start";
import { QRCodeCanvas } from "qrcode.react";
import { toast } from "sonner";
import { Copy, Download, Pencil, Share2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { saveProfile } from "@/lib/settings.functions";
import { settingsQuery } from "@/lib/settings.queries";

const NETWORKS = ["TRC20", "BEP20", "ERC20", "SOL", "TON", "ARBITRUM", "POLYGON"];

function copy(v: string, what: string) { navigator.clipboard.writeText(v); toast.success(`${what} copied`); }

function QrBlock({ value, name }: { value: string; name: string }) {
  const id = `qr-${name}`;
  function download() {
    const c = document.getElementById(id) as HTMLCanvasElement | null;
    if (!c) return;
    const a = document.createElement("a"); a.href = c.toDataURL("image/png"); a.download = `${name}.png`; a.click();
  }
  return (
    <div className="grid justify-items-center gap-3">
      <div className="rounded-xl bg-foreground p-3"><QRCodeCanvas id={id} value={value} size={190} includeMargin={false} /></div>
      <Button variant="secondary" size="sm" onClick={download}><Download className="h-4 w-4" />Download QR</Button>
    </div>
  );
}

function Field({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-3 rounded-lg bg-muted px-3 py-2.5">
      <div className="min-w-0"><p className="text-xs text-muted-foreground">{label}</p><p className="truncate font-mono text-sm">{value}</p></div>
      <button aria-label={`Copy ${label}`} onClick={() => copy(value, label)} className="text-muted-foreground"><Copy className="h-4 w-4" /></button>
    </div>
  );
}

export function ProfileCard() {
  const { data } = useSuspenseQuery(settingsQuery);
  const qc = useQueryClient();
  const save = useServerFn(saveProfile);
  const empty = !data.binanceId && !data.usdtAddress && !data.personalLink;
  const [edit, setEdit] = useState(empty);
  const [f, setF] = useState({ binanceId: data.binanceId, usdtAddress: data.usdtAddress, usdtNetwork: data.usdtNetwork, personalLink: data.personalLink });

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    const r = await save({ data: f });
    if ("error" in r && r.error) { toast.error(r.error); return; }
    toast.success("Profile saved"); setEdit(false); qc.invalidateQueries({ queryKey: ["settings"] });
  }

  if (edit) return (
    <form onSubmit={submit} className="grid gap-4 rounded-2xl bg-card p-5">
      <p className="text-xs text-muted-foreground">Binance Pay API does not expose your profile, so copy these from the Binance app (Pay → Receive, and Wallet → Deposit → USDT).</p>
      <div className="grid gap-2"><Label htmlFor="bid">Binance ID (Pay ID)</Label><Input id="bid" inputMode="numeric" value={f.binanceId} onChange={(e) => setF({ ...f, binanceId: e.target.value })} placeholder="123456789" /></div>
      <div className="grid gap-2"><Label>USDT network</Label>
        <Select value={f.usdtNetwork} onValueChange={(v) => setF({ ...f, usdtNetwork: v })}><SelectTrigger><SelectValue /></SelectTrigger><SelectContent>{NETWORKS.map((n) => <SelectItem key={n} value={n}>{n}</SelectItem>)}</SelectContent></Select></div>
      <div className="grid gap-2"><Label htmlFor="addr">USDT deposit address</Label><Input id="addr" value={f.usdtAddress} onChange={(e) => setF({ ...f, usdtAddress: e.target.value })} placeholder="T..." /></div>
      <div className="grid gap-2"><Label htmlFor="pl">Personal payment link</Label><Input id="pl" value={f.personalLink} onChange={(e) => setF({ ...f, personalLink: e.target.value })} placeholder="https://app.binance.com/qr/..." /></div>
      <div className="grid grid-cols-2 gap-2">{!empty && <Button type="button" variant="outline" onClick={() => setEdit(false)}>Cancel</Button>}<Button type="submit" className={empty ? "col-span-2" : ""}>Save</Button></div>
    </form>
  );

  return (
    <div className="grid gap-3">
      {data.personalLink && (
        <section className="grid gap-3 rounded-2xl bg-card p-5 text-center">
          <h3 className="font-semibold">Binance Pay personal QR</h3>
          <QrBlock value={data.personalLink} name="binance-pay-qr" />
          <Field label="Payment link" value={data.personalLink} />
          <Button variant="secondary" onClick={() => navigator.share ? navigator.share({ url: data.personalLink, title: "Pay me on Binance" }) : copy(data.personalLink, "Link")}><Share2 className="h-4 w-4" />Share link</Button>
        </section>
      )}
      {data.binanceId && <section className="rounded-2xl bg-card p-5"><Field label="Binance ID" value={data.binanceId} /></section>}
      {data.usdtAddress && (
        <section className="grid gap-3 rounded-2xl bg-card p-5 text-center">
          <h3 className="font-semibold">USDT deposit · {data.usdtNetwork}</h3>
          <QrBlock value={data.usdtAddress} name={`usdt-${data.usdtNetwork}`} />
          <Field label={`Address (${data.usdtNetwork})`} value={data.usdtAddress} />
          <p className="text-xs text-destructive">Only send USDT on the {data.usdtNetwork} network to this address.</p>
        </section>
      )}
      <Button variant="outline" onClick={() => setEdit(true)}><Pencil className="h-4 w-4" />Edit profile</Button>
    </div>
  );
}
