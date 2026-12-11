const TARGET_HOST = "bpay.binanceapi.com";

function relayDestination(path: string) {
  const configuredUrl = process.env["BINANCE_RELAY_URL"];
  const relaySecret = process.env["BINANCE_RELAY_SECRET"];
  if (!configuredUrl || !relaySecret) throw new Error("Binance relay is not configured. Configure its URL and secret.");
  let url: URL;
  try { url = new URL(configuredUrl); }
  catch { throw new Error("Binance relay URL is invalid. Configure a valid relay URL."); }
  if ((url.protocol !== "http:" && url.protocol !== "https:") || url.username || url.password || url.search || url.hash) {
    throw new Error("Binance relay requires an http(s) URL without credentials, query parameters or fragments. No request was sent.");
  }
  if (!path.startsWith("/binancepay/openapi/") || /[?#\\]/.test(path) || path.split("/").some((part) => part === "." || part === "..")) {
    throw new Error("Invalid Binance API path.");
  }
  url.pathname = url.pathname.replace(/\/+$/, "") + path;
  return { url: url.toString(), relaySecret };
}

function nonce(len = 32) {
  const chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  const bytes = crypto.getRandomValues(new Uint8Array(len));
  return Array.from(bytes, (b) => chars[b % chars.length]).join("");
}

async function hmacSha512Hex(secret: string, msg: string) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret), { name: "HMAC", hash: "SHA-512" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(msg));
  return Array.from(new Uint8Array(sig), (b) => b.toString(16).padStart(2, "0")).join("").toUpperCase();
}

export class RegionBlockedError extends Error {
  constructor() { super("Binance is temporarily blocking the server (451). Please try again in a minute."); }
}

export type Creds = { apiKey: string; secret: string };

export async function binanceRequest<T = any>(path: string, payload: unknown, creds?: Creds): Promise<T> {
  for (let i = 0; i < 3; i++) {
    try { return await binanceOnce<T>(path, payload, creds); }
    catch (e) {
      if (!(e instanceof RegionBlockedError) || i === 2) throw e;
      await new Promise((r) => setTimeout(r, 400 * (i + 1)));
    }
  }
  throw new RegionBlockedError();
}

async function binanceOnce<T>(path: string, payload: unknown, creds?: Creds): Promise<T> {
  const relay = relayDestination(path);
  const apiKey = creds?.apiKey ?? process.env["BINANCE_PAY_API_KEY"];
  const secret = creds?.secret ?? process.env["BINANCE_PAY_SECRET_KEY"];
  if (!apiKey || !secret) throw new Error("Binance Pay keys are not configured");
  const body = JSON.stringify(payload);
  const ts = Date.now().toString();
  const n = nonce();
  const signature = await hmacSha512Hex(secret, `${ts}\n${n}\n${body}\n`);
  const res = await fetch(relay.url, {
    method: "POST",
    redirect: "manual",
    signal: AbortSignal.timeout(30_000),
    headers: {
      "Content-Type": "application/json",
      "x-relay-secret": relay.relaySecret,
      "x-target-host": TARGET_HOST,
      "BinancePay-Timestamp": ts,
      "BinancePay-Nonce": n,
      "BinancePay-Certificate-SN": apiKey,
      "BinancePay-Signature": signature,
    },
    body,
  });
  if (res.status >= 300 && res.status < 400) throw new Error("Binance relay returned a redirect. Configure the final relay URL; no redirect was followed.");
  if (res.status === 451) throw new RegionBlockedError();
  const json: any = await res.json().catch(() => ({}));
  if (json.status !== "SUCCESS") {
    console.error("Binance Pay error", res.status, json);
    if (String(json.code) === "-7130") throw new Error("This is not a personal Binance Pay QR — it is a merchant/deposit link. The API cannot auto-pay it; open it in the Binance app instead.");
    throw new Error(`Binance Pay: ${json.errorMessage || json.code || res.status}`);
  }
  return json.data as T;
}

export async function queryOrderStatus(merchantTradeNo: string, creds?: Creds): Promise<string> {
  const data = await binanceRequest<{ status: string }>("/binancepay/openapi/v2/order/query", { merchantTradeNo }, creds);
  return data.status;
}

export type ParsedQr = {
  checkoutId: string; bizType: string; nickname: string; currency: string;
  currencyFixed: boolean; amount: number | null; hasPresetAmount: boolean; description: string;
};

export async function parseQr(rawQr: string, creds?: Creds): Promise<ParsedQr> {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/parseQr", { rawQr }, creds);
  return {
    checkoutId: String(d?.checkoutId ?? ""), bizType: String(d?.bizType || "C2C_QR_CODE"),
    nickname: String(d?.nickname ?? ""), currency: String(d?.currency || "USDT"),
    currencyFixed: !!d?.currencyFixed, amount: d?.amount != null ? Number(d.amount) : null,
    hasPresetAmount: !!d?.hasPresetAmount, description: String(d?.description ?? ""),
  };
}

export async function confirmQrPayment(p: { checkoutId: string; bizType: string; currency: string; amount: number }, creds?: Creds) {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/confirmPayment", p, creds);
  return { payOrderId: String(d?.payOrderId ?? ""), status: String(d?.status ?? "PROCESSING") };
}

export async function queryQrPayment(payOrderId: string, bizType?: string | null, creds?: Creds) {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/queryPaymentStatus", { payOrderId, ...(bizType ? { bizType } : {}) }, creds);
  return String(d?.status ?? "PROCESSING");
}

export type BalanceRow = { asset: string; free: number; locked: number };
export async function getWalletBalance(wallet: "FUNDING_WALLET" | "SPOT_WALLET", creds?: Creds): Promise<BalanceRow[]> {
  const d: any = await binanceRequest("/binancepay/openapi/v2/balance", { wallet }, creds);
  const list: any[] = Array.isArray(d) ? d : Array.isArray(d?.balance) ? d.balance : d ? [d] : [];
  return list.map((b) => ({ asset: String(b.asset ?? b.currency ?? "?"), free: Number(b.free ?? b.available ?? b.balance ?? 0), locked: Number(b.locked ?? b.freeze ?? 0) }))
    .filter((b) => b.free + b.locked > 0);
}
