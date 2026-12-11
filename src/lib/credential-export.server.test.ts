import { describe, expect, it, vi } from "vitest";
import { exportCredentials } from "./credential-export.server";

const token = "a".repeat(40);
const users: Record<string, { apiKey: string; secret: string }> = {
  owner: { apiKey: "owner-key", secret: "owner-secret" },
  other: { apiKey: "other-key", secret: "other-secret" },
};
const load = vi.fn(async (id: string) => users[id]);

describe("exportCredentials", () => {
  it("refuses a request without a sign-in token and never loads keys", async () => {
    load.mockClear();
    const verify = vi.fn(async () => "owner");
    for (const header of [null, "", "Basic abc", "Bearer short", token]) {
      expect((await exportCredentials(header, verify, load)).status).toBe(401);
    }
    expect(verify).not.toHaveBeenCalled();
    expect(load).not.toHaveBeenCalled();
  });

  it("refuses a token that sign-in does not recognise", async () => {
    load.mockClear();
    const result = await exportCredentials(`Bearer ${token}`, async () => undefined, load);
    expect(result).toEqual({ status: 401, body: { error: "unauthorized" } });
    expect(load).not.toHaveBeenCalled();
  });

  it("returns only the verified user's own keys", async () => {
    const result = await exportCredentials(`Bearer ${token}`, async () => "owner", load);
    expect(result).toEqual({ status: 200, body: { apiKey: "owner-key", secret: "owner-secret" } });
  });

  it("reports when the account has no saved keys", async () => {
    const result = await exportCredentials(`Bearer ${token}`, async () => "nobody", load);
    expect(result).toEqual({ status: 404, body: { error: "no_credentials" } });
  });
});
