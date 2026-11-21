CREATE TABLE public.binance_settings (
  user_id uuid PRIMARY KEY,
  api_key_enc text,
  secret_enc text,
  binance_id text,
  usdt_address text,
  usdt_network text,
  personal_link text,
  updated_at timestamptz NOT NULL DEFAULT now()
);
GRANT ALL ON public.binance_settings TO service_role;
ALTER TABLE public.binance_settings ENABLE ROW LEVEL SECURITY;