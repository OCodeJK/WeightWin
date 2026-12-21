-- ============================================================
-- WeightWin — Supabase Schema
-- Run this in your Supabase project: SQL Editor → New query
-- ============================================================

-- ── Tables ──────────────────────────────────────────────────

CREATE TABLE screens (
  id            uuid DEFAULT gen_random_uuid() PRIMARY KEY,
  name          text NOT NULL,
  screen_code   text UNIQUE NOT NULL,
  created_at    timestamptz DEFAULT now() NOT NULL
);

CREATE TABLE playlists (
  id               uuid DEFAULT gen_random_uuid() PRIMARY KEY,
  screen_id        uuid REFERENCES screens(id) ON DELETE CASCADE NOT NULL,
  label            text NOT NULL,
  duration_seconds int  DEFAULT 10 NOT NULL,
  "order"          int  DEFAULT 0  NOT NULL,
  image_url        text NOT NULL,
  media_type       text DEFAULT 'image' NOT NULL,
  created_at       timestamptz DEFAULT now() NOT NULL
);

-- Migration for existing deployments (run this if the table already exists):
-- ALTER TABLE playlists ADD COLUMN IF NOT EXISTS media_type text DEFAULT 'image' NOT NULL;

CREATE INDEX playlists_screen_id_idx ON playlists(screen_id);
CREATE INDEX playlists_order_idx     ON playlists(screen_id, "order");

CREATE TABLE winners (
  id              uuid DEFAULT gen_random_uuid() PRIMARY KEY,
  customer_name   text  NOT NULL,
  guessed_weight  float NOT NULL,
  actual_weight   float NOT NULL,
  created_at      timestamptz DEFAULT now() NOT NULL
);

CREATE INDEX winners_created_at_idx ON winners(created_at DESC);

CREATE TABLE settings (
  key        text PRIMARY KEY,
  value      text NOT NULL,
  updated_at timestamptz DEFAULT now() NOT NULL
);

-- Seed default settings
INSERT INTO settings (key, value) VALUES ('winner_duration', '12')
  ON CONFLICT (key) DO NOTHING;
INSERT INTO settings (key, value) VALUES ('total_bowls_given', '0')
  ON CONFLICT (key) DO NOTHING;


-- screens: public read (TV displays need this without auth), auth write
CREATE POLICY "Public read screens"
  ON screens FOR SELECT USING (true);

CREATE POLICY "Auth manage screens"
  ON screens FOR ALL
  USING (auth.role() = 'authenticated')
  WITH CHECK (auth.role() = 'authenticated');

-- playlists: public read, auth write
CREATE POLICY "Public read playlists"
  ON playlists FOR SELECT USING (true);

CREATE POLICY "Auth manage playlists"
  ON playlists FOR ALL
  USING (auth.role() = 'authenticated')
  WITH CHECK (auth.role() = 'authenticated');

-- winners: public read & insert (cashier app, no auth), auth delete
CREATE POLICY "Public read winners"
  ON winners FOR SELECT USING (true);

CREATE POLICY "Anyone insert winners"
  ON winners FOR INSERT WITH CHECK (true);

CREATE POLICY "Auth delete winners"
  ON winners FOR DELETE
  USING (auth.role() = 'authenticated');

-- settings: public read, public upsert for total_bowls_given counter, auth write
CREATE POLICY "Public read settings"
  ON settings FOR SELECT USING (true);

-- The TV APK (anon key) needs to increment the bowl counter
CREATE POLICY "Public upsert total_bowls_given"
  ON settings FOR INSERT WITH CHECK (key = 'total_bowls_given');

CREATE POLICY "Public update total_bowls_given"
  ON settings FOR UPDATE USING (key = 'total_bowls_given');

CREATE POLICY "Auth manage settings"
  ON settings FOR ALL
  USING (auth.role() = 'authenticated')
  WITH CHECK (auth.role() = 'authenticated');

-- ── Realtime ─────────────────────────────────────────────────
--
-- The win-events broadcast channel needs no SQL setup —
-- it runs over WebSocket and is available automatically.
--
-- If you also want Realtime postgres changes on any table,
-- add them via: Supabase Dashboard → Database → Replication
-- (not required for WeightWin — we use broadcast only)

-- ── Storage ──────────────────────────────────────────────────
--
-- Create the ad-images bucket manually in the Supabase dashboard:
--   Storage → New Bucket → name: "ad-images" → Public: ON
--
-- Then add these storage policies (Dashboard → Storage → ad-images → Policies):
--
--   Policy 1 — Public read (for TV displays):
--     Name: "Public read ad-images"
--     Allowed operation: SELECT
--     Target roles: (leave blank = everyone)
--     Policy definition: bucket_id = 'ad-images'
--
--   Policy 2 — Auth upload:
--     Name: "Auth upload ad-images"
--     Allowed operation: INSERT
--     Target roles: authenticated
--     Policy definition: bucket_id = 'ad-images'
--
--   Policy 3 — Auth delete:
--     Name: "Auth delete ad-images"
--     Allowed operation: DELETE
--     Target roles: authenticated
--     Policy definition: bucket_id = 'ad-images'

-- ── Migrations (run these on existing deployments) ───────────
--
-- Add updated_at to settings if it was created without it:
ALTER TABLE settings
  ADD COLUMN IF NOT EXISTS updated_at timestamptz DEFAULT now() NOT NULL;

-- Backfill missing seed rows (safe to re-run — ON CONFLICT is a no-op)
INSERT INTO settings (key, value) VALUES ('winner_duration', '12')
  ON CONFLICT (key) DO NOTHING;
INSERT INTO settings (key, value) VALUES ('total_bowls_given', '0')
  ON CONFLICT (key) DO NOTHING;
