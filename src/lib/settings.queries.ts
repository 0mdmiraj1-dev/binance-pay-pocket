import { queryOptions } from "@tanstack/react-query";
import { getSettings, getBalances } from "./settings.functions";
export const settingsQuery = queryOptions({ queryKey: ["settings"], queryFn: () => getSettings() });
export const balancesQuery = queryOptions({ queryKey: ["balances"], queryFn: () => getBalances(), staleTime: 30_000 });
