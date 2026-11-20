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

export async function binanceRequest<T = any>(path: string, payload: unknown): Promise<T> {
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
  const json: any = await res.json().catch(() => ({}));
  if (json.status !== "SUCCESS") {
    console.error("Binance Pay error", res.status, json);
    throw new Error(`Binance Pay: ${json.errorMessage || json.code || res.status}`);
  }
  return json.data as T;
}

export async function queryOrderStatus(merchantTradeNo: string): Promise<string> {
  const data = await binanceRequest<{ status: string }>("/binancepay/openapi/v2/order/query", { merchantTradeNo });
  return data.status;
}
