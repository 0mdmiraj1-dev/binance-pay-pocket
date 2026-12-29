GRANT DELETE ON public.payments TO authenticated;
CREATE POLICY "own delete unpaid" ON public.payments FOR DELETE TO authenticated
USING ((select auth.uid()) = user_id AND status IN ('PENDING','FAILED','EXPIRED','CANCELED'));