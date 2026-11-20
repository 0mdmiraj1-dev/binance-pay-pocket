import { describe, it, expect } from "vitest";
import { checkLimits } from "./limits";

describe("payment limits", () => {
  it("blocks a single transaction above $50", () => {
    expect(checkLimits(50.01, 0)).not.toBeNull();
    expect(checkLimits(50, 0)).toBeNull();
  });
  it("blocks when the day total would exceed $100", () => {
    expect(checkLimits(30, 80)).not.toBeNull();
    expect(checkLimits(20, 80)).toBeNull();
  });
});
