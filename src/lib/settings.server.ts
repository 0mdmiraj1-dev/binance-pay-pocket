import { decrypt } from "./crypto.server";
import type { Creds } from "./binance.server";

export async function loadSettingsRow(userId: string) {
  const { supabaseAdmin } = await import("@/integrations/supabase/client.server");
  const { data } = await supabaseAdmin.from("binance_settings").select("*").eq("user_id", userId).maybeSingle();
  return data;
}

export async function loadCreds(userId: string): Promise<Creds | undefined> {
  const row = await loadSettingsRow(userId);
  if (!row?.api_key_enc || !row?.secret_enc) return undefined;
  return { apiKey: await decrypt(row.api_key_enc), secret: await decrypt(row.secret_enc) };
}
