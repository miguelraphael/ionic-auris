-- Tombstone migration for `library_entries` (run once in the Supabase SQL editor).
--
-- IMPORTANT deploy order: apply this BEFORE shipping an app build that includes
-- tombstone sync. That build sends a `deleted` column on every upsert; against a
-- server without the column PostgREST rejects the write (PGRST204) and every push
-- lands in the outbox as CONFLICT.
--
-- Fixes: hard DELETEs were invisible to other devices' pulls (the pull reads live rows
-- and advances its watermark past them), so a stale edit on a device that missed the
-- delete pushed a full upsert and silently resurrected the entry.
--
-- Client contract (already shipped with this migration):
--  - push of a delete upserts `deleted = true` instead of issuing DELETE;
--  - pull imports tombstoned rows like any other row and keeps them locally;
--  - merge drops/tombstones the local live row when a tombstone arrives;
--  - re-adding a deleted identity pushes a RECREATE op (hard DELETE of the tombstone,
--    then a plain insert) — an update cannot un-delete a tombstoned row.
--
-- Semantics: deletes win. A live upsert cannot flip a tombstone back (the trigger below
-- skips it silently — the client sees 2xx and cleans up on its next pull). Re-adding a
-- deleted title works by inserting a *new* row (fresh id): that is an INSERT, so the
-- trigger does not fire.

alter table public.library_entries
  add column if not exists deleted boolean not null default false;

-- Tombstones must be visible to pulls forever after their updated_at, but old live rows
-- of deleted titles must not keep colliding with re-adds: make the identity index partial.
-- NOTE: the production index was explicitly named `..._idx` (verified 2026-12-01 via
-- pg_indexes), not Postgres' auto-generated `..._key` — drop both spellings.
drop index if exists public.library_entries_user_id_media_type_source_id_source_key_idx;
drop index if exists public.library_entries_user_id_media_type_source_id_source_key_key;
create unique index if not exists library_entries_live_identity_key
  on public.library_entries (user_id, media_type, source_id, source_key)
  where not deleted;

-- A tombstoned row may not be un-deleted by an update (which is what a stale device's
-- full-row upsert is). Skipping the update keeps the client's HTTP status 2xx so the
-- outbox is not poisoned with a permanent conflict; the client's next pull delivers the
-- tombstone and it keeps its local copy.
--
-- Tombstone writes are also stamped with SERVER time: the tombstone's updated_at gates
-- the pull watermark, and a deleting device's wall clock may be behind another device's
-- watermark — a server stamp makes the tombstone always newer than any pull that
-- predates it.
create or replace function public.library_entries_block_undelete()
returns trigger
language plpgsql
set search_path = public
as $$
begin
  if tg_op = 'UPDATE' and old.deleted and not new.deleted then
    return null; -- skip the update: the row stays tombstoned
  end if;
  if new.deleted then
    new.updated_at := now();
  end if;
  return new;
end;
$$;

drop trigger if exists library_entries_block_undelete_trigger on public.library_entries;
create trigger library_entries_block_undelete_trigger
  before insert or update on public.library_entries
  for each row execute function public.library_entries_block_undelete();
