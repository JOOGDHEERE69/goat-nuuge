-- Goat nuuge: one account, one phone (2026-12-12, owner's decision).
--
-- The first phone that signs in to Goat nuuge with an account locks it. Any other
-- phone is refused until an admin releases the lock by deleting the account's row
-- (Supabase table editor or the admin dashboard, both with the service role).
-- Xawile system's tables are not touched: Xawile's own one-phone rule
-- (license_keys.device_id) stays separate, so a customer keeps Xawile on one phone
-- and Goat nuuge on another.

CREATE TABLE IF NOT EXISTS public.goat_devices (
  user_id       UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  device_id     TEXT NOT NULL CHECK (char_length(device_id) BETWEEN 8 AND 128),
  device_name   TEXT CHECK (device_name IS NULL OR char_length(device_name) <= 120),
  bound_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_seen_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE public.goat_devices IS
  'Goat nuuge: the one phone each account is locked to. Delete a row to let the customer move to a new phone.';

-- Customers may read their own row. No insert/update/delete policies: the only
-- way in is claim_goat_device(), so a phone can never take over another's lock.
ALTER TABLE public.goat_devices ENABLE ROW LEVEL SECURITY;
CREATE POLICY "Users read own goat device"
  ON public.goat_devices FOR SELECT TO authenticated
  USING ((SELECT auth.uid()) = user_id);

-- Locks the account to this phone if it has none yet, then says whether this
-- phone is the locked one: 'ok' or 'other_device'.
CREATE OR REPLACE FUNCTION public.claim_goat_device(p_device_id TEXT, p_device_name TEXT DEFAULT NULL)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  uid UUID := auth.uid();
  locked TEXT;
BEGIN
  IF uid IS NULL THEN
    RAISE EXCEPTION 'not signed in' USING ERRCODE = '28000';
  END IF;
  IF p_device_id IS NULL OR char_length(p_device_id) NOT BETWEEN 8 AND 128 THEN
    RAISE EXCEPTION 'bad device id' USING ERRCODE = '22023';
  END IF;

  INSERT INTO public.goat_devices (user_id, device_id, device_name)
  VALUES (uid, p_device_id, left(p_device_name, 120))
  ON CONFLICT (user_id) DO NOTHING;

  SELECT device_id INTO locked FROM public.goat_devices WHERE user_id = uid;

  IF locked = p_device_id THEN
    UPDATE public.goat_devices
       SET last_seen_at = now(),
           device_name = COALESCE(left(p_device_name, 120), device_name)
     WHERE user_id = uid;
    RETURN 'ok';
  END IF;
  RETURN 'other_device';
END;
$$;

REVOKE ALL ON FUNCTION public.claim_goat_device(TEXT, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.claim_goat_device(TEXT, TEXT) TO authenticated;
