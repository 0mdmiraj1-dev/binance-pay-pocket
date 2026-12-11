import { webcrypto } from "node:crypto";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { binanceRequest, confirmQrPayment, getWalletBalance, parseQr, queryOrderStatus, queryQrPayment } from "./binance.server";

const fetchMock = vi.fn<typeof fetch>();
const creds = { apiKey: "test-api-key", secret: "test-signing-key" };

beforeEach(() => {
  vi.stubGlobal("crypto", webcrypto);
  vi.stubGlobal("fetch", fetchMock);
  vi.stubEnv("BINANCE_RELAY_URL", "https://relay.example.test:10057");
  vi.stubEnv("BINANCE_RELAY_SECRET", "test-relay-token");
  fetchMock.mockReset();
  fetchMock.mockImplementation(async () => new Response(JSON.stringify({ status: "SUCCESS", data: { status: "PAID" } })));
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

describe("Binance direct HTTPS transport", () => {
  it.each([
    ["/binancepay/openapi/v3/order", () => binanceRequest("/binancepay/openapi/v3/order", { orderAmount: 10 }, creds)],
    ["/binancepay/openapi/v2/order/query", () => queryOrderStatus("test-order", creds)],
    ["/binancepay/openapi/user/c2c/parseQr", () => parseQr("test-qr", creds)],
    ["/binancepay/openapi/user/c2c/confirmPayment", () => confirmQrPayment({ checkoutId: "test-checkout", bizType: "C2C_QR_CODE", currency: "USDT", amount: 10 }, creds)],
    ["/binancepay/openapi/user/c2c/queryPaymentStatus", () => queryQrPayment("test-payment", "C2C_QR_CODE", creds)],
    ["/binancepay/openapi/v2/balance", () => getWalletBalance("FUNDING_WALLET", creds)],
  ] as const)("sends %s directly to Binance over HTTPS with signed headers", async (path, call) => {
    await call();
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const invocation = fetchMock.mock.calls[0];
    if (!invocation) throw new Error("Expected a relay request");
    const [url, options] = invocation;
    expect(url).toBe(`https://bpay.binanceapi.com${path}`);
    expect(options?.method).toBe("POST");
    expect(options?.redirect).toBe("manual");
    const headers = new Headers(options?.headers);
    expect(headers.has("x-target-host")).toBe(false);
    expect(headers.has("x-relay-secret")).toBe(false);
    expect(headers.get("BinancePay-Certificate-SN")).toBe(creds.apiKey);
    const message = `${headers.get("BinancePay-Timestamp")}\n${headers.get("BinancePay-Nonce")}\n${options?.body}\n`;
    const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(creds.secret), { name: "HMAC", hash: "SHA-512" }, false, ["sign"]);
    const signature = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(message));
    const expected = Array.from(new Uint8Array(signature), (b) => b.toString(16).padStart(2, "0")).join("").toUpperCase();
    expect(headers.get("BinancePay-Signature")).toBe(expected);
  });

  it("ignores configured relay URLs and preserves the signed JSON body", async () => {
    vi.stubEnv("BINANCE_RELAY_URL", "http://relay.example.test/proxy/");
    await binanceRequest("/binancepay/openapi/v3/order", { orderAmount: 50, currency: "USDT" }, creds);
    expect(fetchMock).toHaveBeenCalledWith("https://bpay.binanceapi.com/binancepay/openapi/v3/order", expect.objectContaining({ body: '{"orderAmount":50,"currency":"USDT"}' }));
  });

  it("works without relay configuration", async () => {
    vi.stubEnv("BINANCE_RELAY_URL", "");
    vi.stubEnv("BINANCE_RELAY_SECRET", "");
    await parseQr("test-qr", creds);
    expect(fetchMock).toHaveBeenCalledWith("https://bpay.binanceapi.com/binancepay/openapi/user/c2c/parseQr", expect.objectContaining({ redirect: "manual" }));
  });

  it.each([
    "https://other.example.test/binancepay/openapi/v2/balance",
    "/binancepay/openapi/../balance",
    "/binancepay/openapi/v2/balance?redirect=other",
  ])("rejects invalid API path %s before sending credentials", async (path) => {
    await expect(binanceRequest(path, {}, creds)).rejects.toThrow("Invalid Binance API path");
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("rejects redirects without sending credentials to a new destination", async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 302, headers: { Location: "https://other.example.test" } }));
    await expect(parseQr("test-qr", creds)).rejects.toThrow("no redirect was followed");
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it("does not fall back to a relay on Binance failure", async () => {
    fetchMock.mockRejectedValue(new Error("Binance unavailable"));
    await expect(parseQr("test-qr", creds)).rejects.toThrow("Binance unavailable");
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});