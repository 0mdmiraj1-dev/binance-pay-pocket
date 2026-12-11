import type { Creds } from "./binance.server";

export type ExportResult =
  | { status: 200; body: Creds }
  | { status: 401 | 404; body: { error: string } };

/** Hands the saved Binance keys only to the signed-in owner whose token was verified. */
export async function exportCredentials(
  authorization: string | null,
  verify: (token: string) => Promise<string | undefined>,
  load: (userId: string) => Promise<Creds | undefined>,
): Promise<ExportResult> {
  const match = /^Bearer ([A-Za-z0-9._-]{20,4096})$/.exec(authorization ?? "");
  const token = match?.[1];
  if (!token) return { status: 401, body: { error: "unauthorized" } };
  const userId = await verify(token);
  if (!userId) return { status: 401, body: { error: "unauthorized" } };
  const creds = await load(userId);
  if (!creds) return { status: 404, body: { error: "no_credentials" } };
  return { status: 200, body: { apiKey: creds.apiKey, secret: creds.secret } };
}
