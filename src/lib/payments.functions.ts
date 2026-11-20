import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { requireSupabaseAuth } from "@/integrations/supabase/auth-middleware";
import { ACTIVE_STATUSES, checkLimits, startOfUtcDay } from "./limits";
import { binanceRequest, queryOrderStatus } from "./binance.server";

async function usedToday(supabase: any, userId: string) {
  const { data, error } = await supabase
    .from("payments")
    .select("amount")
    .eq("user_id", userId)
    .in("status", ACTIVE_STATUSES)
    .gte("created_at", startOfUtcDay());
  if (error) throw new Error(error.message);
  return (data ?? []).reduce((s: number, r: any) => s + Number(r.amount), 0);
}

export const getSummary = createServerFn({ method: "GET" })
  .middleware([requireSupabaseAuth])
  .handler(async ({ context }) => {
    const used = await usedToday(context.supabase, context.userId);
    const { data } = await context.supabase
      .from("payments")
      .select("*")
      .order("created_at", { ascending: false })
      .limit(100);
    return { used, payments: data ?? [] };
  });

export const createPayment = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) =>
    z.object({ amount: z.number().positive().max(1000), description: z.string().trim().max(120) }).parse(d),
  )
  .handler(async ({ data, context }) => {
    const amount = Math.round(data.amount * 100) / 100;
    const used = await usedToday(context.supabase, context.userId);
    const err = checkLimits(amount, used);
    if (err) return { error: err };

    const merchantTradeNo = `P${Date.now()}${Math.floor(Math.random() * 1e6)}`;
    const desc = data.description || "Payment";
    let order: any;
    try {
      order = await binanceRequest("/binancepay/openapi/v3/order", {
        env: { terminalType: "WEB" },
        merchantTradeNo,
        orderAmount: amount,
        currency: "USDT",
        description: desc,
        goodsDetails: [{ goodsType: "02", goodsCategory: "Z000", referenceGoodsId: merchantTradeNo, goodsName: desc }],
      });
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
    if (!["INITIAL", "PENDING"].includes(row.status)) return { status: row.status };
    try {
      const status = await queryOrderStatus(row.merchant_trade_no);
      if (status !== row.status) {
        await context.supabase.from("payments").update({ status, updated_at: new Date().toISOString() }).eq("id", row.id);
      }
      return { status };
    } catch {
      return { status: row.status };
    }
  });
