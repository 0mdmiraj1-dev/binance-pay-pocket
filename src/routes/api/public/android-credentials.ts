import { createFileRoute } from "@tanstack/react-router";
import { createClient } from "@supabase/supabase-js";
import { exportCredentials } from "@/lib/credential-export.server";
import { loadCreds } from "@/lib/settings.server";

const headers = { "Cache-Control": "no-store" };

async function verifyToken(token: string): Promise<string | undefined> {
  const url = process.env["SUPABASE_URL"];
  const key = process.env["SUPABASE_PUBLISHABLE_KEY"];
  if (!url || !key) throw new Error("Auth configuration missing");
  const client = createClient(url, key, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data, error } = await client.auth.getUser(token);
  return error ? undefined : data.user?.id;
}

// Called by the Android app: the signed-in owner copies their saved keys onto their phone.
// No CORS headers on purpose, so other websites cannot read the response.
export const Route = createFileRoute("/api/public/android-credentials")({
  server: {
    handlers: {
      POST: async ({ request }) => {
        try {
          const result = await exportCredentials(request.headers.get("authorization"), verifyToken, loadCreds);
          return Response.json(result.body, { status: result.status, headers });
        } catch (e) {
          console.error("credential export failed", e instanceof Error ? e.message : "unknown");
          return Response.json({ error: "server_error" }, { status: 500, headers });
        }
      },
    },
  },
});
