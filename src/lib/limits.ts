export const PER_TRANSACTION_LIMIT = 50;
export const DAILY_LIMIT = 100;

export function checkLimits(amount: number, usedToday: number): string | null {
  if (!(amount > 0)) return "Amount must be greater than 0";
  if (amount > PER_TRANSACTION_LIMIT)
    return `Per transaction limit $${PER_TRANSACTION_LIMIT}. This amount is not allowed.`;
  if (usedToday + amount > DAILY_LIMIT)
    return `Daily limit $${DAILY_LIMIT}. Remaining today: $${Math.max(0, DAILY_LIMIT - usedToday).toFixed(2)}.`;
  return null;
}

export function startOfUtcDay(d = new Date()): string {
  return new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate())).toISOString();
}

export const ACTIVE_STATUSES = ["INITIAL", "PENDING", "PAID"];
