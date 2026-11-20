import { queryOptions } from "@tanstack/react-query";
import { getSummary } from "./payments.functions";
export const summaryQuery = queryOptions({ queryKey: ["summary"], queryFn: () => getSummary() });
