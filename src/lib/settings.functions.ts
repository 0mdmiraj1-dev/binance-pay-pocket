import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { requireSupabaseAuth } from "@/integrations/supabase/auth-middleware";

export const getSettings = createServerFn({ method: "GET" })
  .middleware([requireSupabaseAuth])
  .handler(async ({ context }) => {
    const { loadSettingsRow } = await import("./settings.server");
    const r = await loadSettingsRow(context.userId);
    return {
      hasOwnKeys: !!(r?.api_key_enc && r?.secret_enc),
      binanceId: r?.binance_id ?? "", usdtAddress: r?.usdt_address ?? "",
      usdtNetwork: r?.usdt_network ?? "TRC20", personalLink: r?.personal_link ?? "",
    };
  });

export const saveKeys = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) => z.object({ apiKey: z.string().trim().min(10).max(256), secretKey: z.string().trim().min(10).max(256) }).parse(d))
  .handler(async ({ data, context }) => {
    const { encrypt } = await import("./crypto.server");
    const { supabaseAdmin } = await import("@/integrations/supabase/client.server");
    const { error } = await supabaseAdmin.from("binance_settings").upsert({
      user_id: context.userId, api_key_enc: await encrypt(data.apiKey), secret_enc: await encrypt(data.secretKey), updated_at: new Date().toISOString(),
    });
    if (error) return { error: error.message };
    return { ok: true };
  });

export const saveProfile = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .inputValidator((d) => z.object({
    binanceId: z.string().trim().max(32), usdtAddress: z.string().trim().max(128),
    usdtNetwork: z.string().trim().max(16), personalLink: z.string().trim().max(500),
  }).parse(d))
  .handler(async ({ data, context }) => {
    if (data.personalLink && !/^https:\/\//.test(data.personalLink)) return { error: "Payment link must start with https://" };
    const { supabaseAdmin } = await import("@/integrations/supabase/client.server");
    const { error } = await supabaseAdmin.from("binance_settings").upsert({
      user_id: context.userId, binance_id: data.binanceId || null, usdt_address: data.usdtAddress || null,
      usdt_network: data.usdtNetwork || null, personal_link: data.personalLink || null, updated_at: new Date().toISOString(),
    });
    if (error) return { error: error.message };
    return { ok: true };
  });

export const getBalances = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .handler(async ({ context }) => {
    const { loadCreds } = await import("./settings.server");
    const { getWalletBalance } = await import("./binance.server");
    const creds = await loadCreds(context.userId);
    const out: { wallet: string; rows: { asset: string; free: number; locked: number }[]; error?: string }[] = [];
    for (const wallet of ["FUNDING_WALLET", "SPOT_WALLET"] as const) {
      try { out.push({ wallet, rows: await getWalletBalance(wallet, creds) }); }
      catch (e) { out.push({ wallet, rows: [], error: (e as Error).message }); }
    }
    return { wallets: out };
  });

export const testConnection = createServerFn({ method: "POST" })
  .middleware([requireSupabaseAuth])
  .handler(async ({ context }) => {
    const { loadCreds } = await import("./settings.server");
    const { getWalletBalance } = await import("./binance.server");
    try { await getWalletBalance("FUNDING_WALLET", await loadCreds(context.userId)); return { ok: true }; }
    catch (e) { return { error: (e as Error).message }; }
  });
