const BASE = "https://bpay.binanceapi.com";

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
  constructor() { super("Binance ekhon server-ke block korche. 1 minute por abar try korun."); }
}

export async function binanceRequest<T = any>(path: string, payload: unknown): Promise<T> {
  for (let i = 0; i < 3; i++) {
    try { return await binanceOnce<T>(path, payload); }
    catch (e) {
      if (!(e instanceof RegionBlockedError) || i === 2) throw e;
      await new Promise((r) => setTimeout(r, 400 * (i + 1)));
    }
  }
  throw new RegionBlockedError();
}

async function binanceOnce<T>(path: string, payload: unknown): Promise<T> {
  const apiKey = process.env["BINANCE_PAY_API_KEY"];
  const secret = process.env["BINANCE_PAY_SECRET_KEY"];
  if (!apiKey || !secret) throw new Error("Binance Pay keys are not configured");
  const body = JSON.stringify(payload);
  const ts = Date.now().toString();
  const n = nonce();
  const signature = await hmacSha512Hex(secret, `${ts}\n${n}\n${body}\n`);
  const res = await fetch(BASE + path, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "BinancePay-Timestamp": ts,
      "BinancePay-Nonce": n,
      "BinancePay-Certificate-SN": apiKey,
      "BinancePay-Signature": signature,
    },
    body,
  });
  if (res.status === 451) throw new RegionBlockedError();
  const json: any = await res.json().catch(() => ({}));
  if (json.status !== "SUCCESS") {
    console.error("Binance Pay error", res.status, json);
    if (String(json.code) === "-7130") throw new Error("Ei QR/link Binance-er personal (C2C) QR na — eta dokan ba site-er deposit link. Binance API eta auto pay korte dey na; Binance app-e khule pay korun.");
    throw new Error(`Binance Pay: ${json.errorMessage || json.code || res.status}`);
  }
  return json.data as T;
}

export async function queryOrderStatus(merchantTradeNo: string): Promise<string> {
  const data = await binanceRequest<{ status: string }>("/binancepay/openapi/v2/order/query", { merchantTradeNo });
  return data.status;
}

export type ParsedQr = {
  checkoutId: string; bizType: string; nickname: string; currency: string;
  currencyFixed: boolean; amount: number | null; hasPresetAmount: boolean; description: string;
};

export async function parseQr(rawQr: string): Promise<ParsedQr> {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/parseQr", { rawQr });
  return {
    checkoutId: String(d?.checkoutId ?? ""), bizType: String(d?.bizType || "C2C_QR_CODE"),
    nickname: String(d?.nickname ?? ""), currency: String(d?.currency || "USDT"),
    currencyFixed: !!d?.currencyFixed, amount: d?.amount != null ? Number(d.amount) : null,
    hasPresetAmount: !!d?.hasPresetAmount, description: String(d?.description ?? ""),
  };
}

export async function confirmQrPayment(p: { checkoutId: string; bizType: string; currency: string; amount: number }) {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/confirmPayment", p);
  return { payOrderId: String(d?.payOrderId ?? ""), status: String(d?.status ?? "PROCESSING") };
}

export async function queryQrPayment(payOrderId: string, bizType?: string | null) {
  const d: any = await binanceRequest("/binancepay/openapi/user/c2c/queryPaymentStatus", { payOrderId, ...(bizType ? { bizType } : {}) });
  return String(d?.status ?? "PROCESSING");
}
