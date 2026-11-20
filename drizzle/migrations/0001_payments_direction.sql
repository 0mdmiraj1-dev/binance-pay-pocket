ALTER TABLE public.payments ADD COLUMN direction text NOT NULL DEFAULT 'receive';
ALTER TABLE public.payments ADD COLUMN receiver text;