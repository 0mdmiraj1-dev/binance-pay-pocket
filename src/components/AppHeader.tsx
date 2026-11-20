import { Link, useNavigate } from "@tanstack/react-router";
import { useQueryClient } from "@tanstack/react-query";
import { LogOut } from "lucide-react";
import { supabase } from "@/integrations/supabase/client";

export function AppHeader() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  async function signOut() {
    await qc.cancelQueries();
    qc.clear();
    await supabase.auth.signOut();
    navigate({ to: "/auth", replace: true });
  }
  return (
    <header className="flex items-center justify-between py-5">
      <Link to="/" className="font-bold">Pay<span className="text-primary">Link</span></Link>
      <nav className="flex items-center gap-4 text-sm">
        <Link to="/pay" className="text-muted-foreground" activeProps={{ className: "text-primary" }}>Receive</Link>
        <Link to="/send" className="text-muted-foreground" activeProps={{ className: "text-primary" }}>Send</Link>
        <Link to="/history" className="text-muted-foreground" activeProps={{ className: "text-primary" }}>History</Link>
        <button onClick={signOut} aria-label="Sign out" className="text-muted-foreground"><LogOut className="h-4 w-4" /></button>
      </nav>
    </header>
  );
}
