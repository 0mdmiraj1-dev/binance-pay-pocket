import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { requireSupabaseAuth } from "@/integrations/supabase/auth-middleware";
import { ACTIVE_STATUSES, checkLimits, startOfUtcDay } from "./limits";
import { binanceRequest, queryOrderStatus, parseQr, confirmQrPayment, queryQrPayment, RegionBlockedError } from "./binance.server";
import { loadCreds } from "./settings.server";

const USD_CURRENCIES = ["USDT", "USDC", "FDUSD", "USD"];
const DONE_OK = ["SUCCESS", "PAID", "COMPLETED"];
const DONE_FAIL = ["FAILED", "FAIL", "CLOSED", "CANCELED", "CANCELLED", "EXPIRED"];
function normStatus(s: string) { const u = s.toUpperCase(); return DONE_OK.includes(u) ? "PAID" : DONE_FAIL.includes(u) ? "FAILED" : "PENDING"; }

async function usedToday(supabase: any, userId: string, direction: "receive" | "send") {
  const { data, error } = await supabase
    .from("payments")
    .select("amount")
    .eq("user_id", userId)
    .eq("direction", direction)
    .in("status", ACTIVE_STATUSES)
    .gte("created_at", startOfUtcDay());
  if (error) throw new Error(error.message);
  return (data ?? []).reduce((s: number, r: any) => s + Number(r.amount), 0);
}

export const getSummary = createServerFn({ method: "GET" })
  .middleware([requireSupabaseAuth])
  .handler(async ({ context }) => {
    const used = await usedToday(context.supabase, context.userId, "receive");
    const sent = await usedToday(context.supabase, context.userId, "send");
    const { data } = await context.supabase
      .from("payments")
      .select("*")
      .order("created_at", { ascending: false })
      .limit(100);
    return { used, sent, payments: data ?? [] };
  });

export const createPayment = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) =>
    z.object({ amount: z.number().positive().max(1000), description: z.string().trim().max(120) }).parse(d),
  )
  .handler(async ({ data, context }) => {
    const amount = Math.round(data.amount * 100) / 100;
    const used = await usedToday(context.supabase, context.userId, "receive");
    const err = checkLimits(amount, used);
    if (err) return { error: err };

    const merchantTradeNo = `P${Date.now()}${Math.floor(Math.random() * 1e6)}`;
    const desc = data.description || "Payment";
    let order: any;
    const creds = await loadCreds(context.userId);
    try {
      order = await binanceRequest("/binancepay/openapi/v3/order", {
        env: { terminalType: "WEB" },
        merchantTradeNo,
        orderAmount: amount,
        currency: "USDT",
        description: desc,
        goodsDetails: [{ goodsType: "02", goodsCategory: "Z000", referenceGoodsId: merchantTradeNo, goodsName: desc }],
      }, creds);
    } catch (e) {
      return { error: (e as Error).message };
    }
    const { data: row, error } = await context.supabase
      .from("payments")
      .insert({
        user_id: context.userId,
        merchant_trade_no: merchantTradeNo,
        amount,
        description: desc,
        status: "PENDING",
        prepay_id: order.prepayId,
        qr_content: order.qrContent,
        checkout_url: order.universalUrl || order.checkoutUrl,
        expire_time: order.expireTime,
      })
      .select()
      .single();
    if (error) return { error: error.message };
    return { payment: row };
  });

export const refreshPayment = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) => z.object({ id: z.string().uuid() }).parse(d))
  .handler(async ({ data, context }) => {
    const { data: row } = await context.supabase.from("payments").select("*").eq("id", data.id).single();
    if (!row) return { status: "UNKNOWN" };
    const creds = await loadCreds(context.userId);
    if (row.direction === "send") {
      if (row.status !== "PENDING" || !row.pay_order_id) return { status: row.status };
      try {
        const status = normStatus(await queryQrPayment(row.pay_order_id, row.biz_type, creds));
        if (status !== row.status) await context.supabase.from("payments").update({ status, updated_at: new Date().toISOString() }).eq("id", row.id);
        return { status };
      } catch { return { status: row.status }; }
    }
    if (!["INITIAL", "PENDING"].includes(row.status)) return { status: row.status };
    try {
      const status = await queryOrderStatus(row.merchant_trade_no, creds);
      if (status !== row.status) {
        await context.supabase.from("payments").update({ status, updated_at: new Date().toISOString() }).eq("id", row.id);
      }
      return { status };
    } catch {
      return { status: row.status };
    }
  });

export const previewQr = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) => z.object({ rawQr: z.string().trim().min(4).max(2000) }).parse(d))
  .handler(async ({ data, context }) => {
    try { return { qr: await parseQr(data.rawQr, await loadCreds(context.userId)) }; }
    catch (e) { return { error: (e as Error).message }; }
  });

export const payQr = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) =>
    z.object({ rawQr: z.string().trim().min(4).max(2000), amount: z.number().positive().max(1000), currency: z.string().trim().min(2).max(10), note: z.string().trim().max(60) }).parse(d),
  )
  .handler(async ({ data, context }) => {
    const amount = Math.round(data.amount * 100) / 100;
    const currency = data.currency.toUpperCase();
    if (!USD_CURRENCIES.includes(currency)) return { error: `Only USD stablecoins (USDT/USDC) are supported so limits stay accurate. This QR requests ${currency}.` };
    const sent = await usedToday(context.supabase, context.userId, "send");
    const err = checkLimits(amount, sent);
    if (err) return { error: err };
    // Re-parse on server so checkoutId/bizType come from Binance, not the client.
    const creds = await loadCreds(context.userId);
    let qr;
    try { qr = await parseQr(data.rawQr, creds); } catch (e) { return { error: (e as Error).message }; }
    if (qr.hasPresetAmount && qr.amount != null && Math.abs(qr.amount - amount) > 0.001) return { error: "Amount does not match the QR preset amount." };
    const ref = `Q${Date.now()}${Math.floor(Math.random() * 1e6)}`;
    const { data: row, error } = await context.supabase
      .from("payments")
      .insert({ user_id: context.userId, merchant_trade_no: ref, amount, currency, description: data.note || qr.description || "Send", status: "PENDING", direction: "send", receiver: qr.nickname || null, biz_type: qr.bizType })
      .select().single();
    if (error) return { error: error.message };
    try {
      const r = await confirmQrPayment({ checkoutId: qr.checkoutId, bizType: qr.bizType, currency, amount }, creds);
      const status = normStatus(r.status);
      await context.supabase.from("payments").update({ pay_order_id: r.payOrderId, status, updated_at: new Date().toISOString() }).eq("id", row.id);
      return { ok: true, id: row.id, status };
    } catch (e) {
      if (e instanceof RegionBlockedError) {
        await context.supabase.from("payments").delete().eq("id", row.id);
        return { error: e.message };
      }
      await context.supabase.from("payments").update({ status: "FAILED", updated_at: new Date().toISOString() }).eq("id", row.id);
      return { error: (e as Error).message };
    }
  });
