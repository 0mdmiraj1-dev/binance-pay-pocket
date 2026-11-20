import { describe, it, expect } from "vitest";
import { parseTarget } from "./qr-parse";
describe("parseTarget", () => {
  it("reads a bare Pay ID", () => expect(parseTarget("123456789")).toEqual({ kind: "payid", payId: "123456789" }));
  it("detects merchant checkout links", () =>
    expect(parseTarget("https://pay.binance.com/en/checkout/abc?prepayId=29383").kind).toBe("merchant"));
});
