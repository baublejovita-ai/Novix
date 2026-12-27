create table if not exists public.wevix_sites (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  slug text not null unique check (slug ~ '^[a-z0-9][a-z0-9-]{1,48}[a-z0-9]$'),
  title text not null,
  description text not null default '',
  object_path text not null,
  published boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists wevix_sites_published_created_idx
  on public.wevix_sites (published, created_at desc);

alter table public.wevix_sites enable row level security;

drop policy if exists "Public can read published Wevix sites" on public.wevix_sites;
create policy "Public can read published Wevix sites"
  on public.wevix_sites for select to anon, authenticated
  using (published = true);

drop policy if exists "Owners can read their Wevix sites" on public.wevix_sites;
create policy "Owners can read their Wevix sites"
  on public.wevix_sites for select to authenticated
  using ((select auth.uid()) = owner_id);

drop policy if exists "Owners can create Wevix sites" on public.wevix_sites;
create policy "Owners can create Wevix sites"
  on public.wevix_sites for insert to authenticated
  with check ((select auth.uid()) = owner_id);

drop policy if exists "Owners can update Wevix sites" on public.wevix_sites;
create policy "Owners can update Wevix sites"
  on public.wevix_sites for update to authenticated
  using ((select auth.uid()) = owner_id)
  with check ((select auth.uid()) = owner_id);

drop policy if exists "Owners can delete Wevix sites" on public.wevix_sites;
create policy "Owners can delete Wevix sites"
  on public.wevix_sites for delete to authenticated
  using ((select auth.uid()) = owner_id);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('wevix-sites', 'wevix-sites', false, 20971520,
  array['text/html','text/css','application/javascript','image/png','image/jpeg','image/webp','image/svg+xml','font/woff2'])
on conflict (id) do update set public = false, file_size_limit = 20971520,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Wevix owners can read their files" on storage.objects;
create policy "Wevix owners can read their files"
  on storage.objects for select to authenticated
  using (bucket_id = 'wevix-sites' and (storage.foldername(name))[1] = (select auth.uid()::text));

drop policy if exists "Wevix owners can upload their files" on storage.objects;
create policy "Wevix owners can upload their files"
  on storage.objects for insert to authenticated
  with check (bucket_id = 'wevix-sites' and (storage.foldername(name))[1] = (select auth.uid()::text));

drop policy if exists "Wevix owners can update their files" on storage.objects;
create policy "Wevix owners can update their files"
  on storage.objects for update to authenticated
  using (bucket_id = 'wevix-sites' and (storage.foldername(name))[1] = (select auth.uid()::text))
  with check (bucket_id = 'wevix-sites' and (storage.foldername(name))[1] = (select auth.uid()::text));

drop policy if exists "Wevix owners can delete their files" on storage.objects;
create policy "Wevix owners can delete their files"
  on storage.objects for delete to authenticated
  using (bucket_id = 'wevix-sites' and (storage.foldername(name))[1] = (select auth.uid()::text));
