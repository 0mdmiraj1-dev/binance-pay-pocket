import { createFileRoute } from "@tanstack/react-router";
import { queryOrderStatus } from "@/lib/binance.server";

// Payload is not trusted: we re-query Binance with our own signed request for the real status.
export const Route = createFileRoute("/api/public/binance-webhook")({
  server: {
    handlers: {
      POST: async ({ request }) => {
        try {
          const body: any = await request.json();
          const inner = typeof body?.data === "string" ? JSON.parse(body.data) : body?.data;
          const tradeNo = String(inner?.merchantTradeNo ?? "");
          if (!/^P\d{10,30}$/.test(tradeNo)) return Response.json({ returnCode: "FAIL", returnMessage: "bad" }, { status: 400 });
          const status = await queryOrderStatus(tradeNo);
          const { supabaseAdmin } = await import("@/integrations/supabase/client.server");
          await supabaseAdmin.from("payments").update({ status, updated_at: new Date().toISOString() }).eq("merchant_trade_no", tradeNo);
          return Response.json({ returnCode: "SUCCESS", returnMessage: null });
        } catch (e) {
          console.error("webhook error", e);
          return Response.json({ returnCode: "FAIL", returnMessage: "error" }, { status: 500 });
        }
      },
    },
  },
});
