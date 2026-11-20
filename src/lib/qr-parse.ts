export type ParsedTarget =
  | { kind: "payid"; payId: string }
  | { kind: "merchant"; url: string }
  | { kind: "personal_link"; url: string }
  | { kind: "unknown" };

// Binance Pay checkout links (merchant orders) vs personal receive QR / Pay ID.
export function parseTarget(raw: string): ParsedTarget {
  const s = raw.trim();
  if (/^\d{6,12}$/.test(s)) return { kind: "payid", payId: s };
  let url: URL | null = null;
  try { url = new URL(s); } catch { /* not a url */ }
  if (!url) return { kind: "unknown" };
  const full = url.href.toLowerCase();
  if (/checkout|prepayid|\/order\//.test(full) || url.searchParams.has("prepayId")) return { kind: "merchant", url: url.href };
  for (const key of ["payId", "payid", "uid", "binanceId"]) {
    const v = url.searchParams.get(key);
    if (v && /^\d{6,12}$/.test(v)) return { kind: "payid", payId: v };
  }
  if (/binance\.(com|me|info)|bnc\.lt/.test(url.hostname)) return { kind: "personal_link", url: url.href };
  return { kind: "unknown" };
}
