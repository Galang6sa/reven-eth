-- =====================================================================
-- Sinau · persetujuan & masa langganan HP lain. Jalankan SEKALI di Supabase → SQL Editor → New query → Run.
-- WAJIB: ganti 'GANTI-SANDI-PEMILIK' di bagian paling bawah dengan sandi pemilikmu (minimal 12 karakter).
-- Sandi ini dipakai di app (Pengaturan → Akses & versi → Aku pemilik). Jangan tulis sandi di repo.
-- Sudah pernah menjalankan file ini sebelum v1.5? Jangan jalankan ulang (sandi pemilik akan tertimpa);
-- cukup jalankan supabase/sinau-online-v1.5.sql.
-- =====================================================================

create table if not exists public.perangkat (
  id uuid primary key,
  kunci_hash text not null,
  nama text not null default '',
  model text not null default '',
  versi text not null default '',
  status text not null default 'menunggu'
    check (status in ('menunggu', 'disetujui', 'ditolak', 'dicabut')),
  catatan text not null default '',
  dibuat timestamptz not null default now(),
  diubah timestamptz not null default now(),
  terakhir timestamptz,
  berlaku_sampai timestamptz -- null = tanpa batas
);

create table if not exists public.pemilik (
  id int primary key default 1 check (id = 1),
  sandi_hash text not null
);

alter table public.perangkat add column if not exists berlaku_sampai timestamptz;

-- Tabel dikunci: tidak ada policy, jadi app tidak bisa membaca/mengubah langsung.
-- Semua akses lewat fungsi di bawah (security definer).
alter table public.perangkat enable row level security;
alter table public.pemilik enable row level security;
revoke all on public.perangkat from anon, authenticated;
revoke all on public.pemilik from anon, authenticated;

create or replace function public.sinau_hash(t text) returns text
language sql immutable set search_path = public as $$
  select encode(sha256(convert_to(coalesce(t, ''), 'UTF8')), 'hex')
$$;

-- HP mendaftar / melapor. Mengembalikan {status, catatan, sampai, sekarang}.
-- Status 'habis' = disetujui tetapi masa langganan (berlaku_sampai) sudah lewat.
create or replace function public.sinau_daftar(p_id uuid, p_kunci text, p_nama text, p_model text, p_versi text)
returns json language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
begin
  if length(coalesce(p_kunci, '')) < 32 then
    raise exception 'kunci tidak valid';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    if (select count(*) from public.perangkat where status = 'menunggu') >= 50 then
      raise exception 'antrian penuh, coba lagi nanti';
    end if;
    insert into public.perangkat (id, kunci_hash, nama, model, versi, terakhir)
    values (p_id, sinau_hash(p_kunci), left(coalesce(p_nama, ''), 60), left(coalesce(p_model, ''), 60),
            left(coalesce(p_versi, ''), 20), now());
    return json_build_object('status', 'menunggu', 'catatan', '', 'sampai', null, 'sekarang', now());
  end if;
  if r.kunci_hash <> sinau_hash(p_kunci) then
    raise exception 'kunci perangkat salah';
  end if;
  update public.perangkat
     set terakhir = now(),
         versi = left(coalesce(p_versi, ''), 20),
         nama = case when coalesce(p_nama, '') <> '' then left(p_nama, 60) else nama end,
         model = case when coalesce(p_model, '') <> '' then left(p_model, 60) else model end
   where id = p_id;
  return json_build_object(
    'status', case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai <= now()
                   then 'habis' else r.status end,
    'catatan', r.catatan, 'sampai', r.berlaku_sampai, 'sekarang', now());
end $$;

create or replace function public.sinau_cek_pemilik(p_sandi text) returns boolean
language sql security definer set search_path = public as $$
  -- Sandi contoh dan sandi pendek selalu ditolak, jadi lupa mengganti sandi tidak membuka akses pemilik.
  select coalesce(p_sandi, '') <> 'GANTI-SANDI-PEMILIK' and length(coalesce(p_sandi, '')) >= 12
     and exists (select 1 from public.pemilik where sandi_hash = sinau_hash(p_sandi))
$$;

-- Daftar semua HP (khusus pemilik).
create or replace function public.sinau_daftar_perangkat(p_sandi text) returns json
language plpgsql security definer set search_path = public as $$
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  return coalesce((
    select json_agg(json_build_object(
      'id', id, 'nama', nama, 'model', model, 'versi', versi, 'status', status,
      'catatan', catatan, 'dibuat', dibuat, 'terakhir', terakhir, 'sampai', berlaku_sampai) order by dibuat desc)
    from public.perangkat), '[]'::json);
end $$;

-- Setujui / tolak / cabut / hapus (khusus pemilik). p_status: disetujui | ditolak | dicabut | menunggu | hapus
create or replace function public.sinau_atur(p_sandi text, p_id uuid, p_status text, p_catatan text) returns boolean
language plpgsql security definer set search_path = public as $$
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  if p_status = 'hapus' then
    delete from public.perangkat where id = p_id;
    return found;
  end if;
  update public.perangkat
     set status = p_status, catatan = coalesce(p_catatan, catatan), diubah = now()
   where id = p_id;
  return found;
end $$;

-- Atur masa langganan (khusus pemilik) dan sekaligus setujui HP-nya.
--   p_hari > 0       : tambah p_hari hari dari akhir masa yang masih berjalan (atau dari hari ini bila sudah habis/belum ada).
--   p_tanggal terisi : berlaku sampai akhir tanggal itu.
--   keduanya kosong  : tanpa batas.
-- Masa selalu berakhir pukul 23.59.59 WIB.
create or replace function public.sinau_masa(p_sandi text, p_id uuid, p_hari int, p_tanggal date) returns boolean
language plpgsql security definer set search_path = public as $$
declare
  r public.perangkat;
  dasar timestamptz;
  baru timestamptz;
begin
  if not sinau_cek_pemilik(p_sandi) then
    raise exception 'sandi pemilik salah';
  end if;
  select * into r from public.perangkat where id = p_id;
  if not found then
    return false;
  end if;
  if coalesce(p_hari, 0) > 0 then
    if p_hari > 400 then
      raise exception 'masa terlalu panjang';
    end if;
    dasar := case when r.status = 'disetujui' and r.berlaku_sampai is not null and r.berlaku_sampai > now()
                  then r.berlaku_sampai else now() end;
    baru := (((dasar at time zone 'Asia/Jakarta')::date + p_hari + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  elsif p_tanggal is not null then
    baru := ((p_tanggal + 1)::timestamp at time zone 'Asia/Jakarta') - interval '1 second';
  else
    baru := null;
  end if;
  update public.perangkat
     set status = 'disetujui', berlaku_sampai = baru, diubah = now()
   where id = p_id;
  return true;
end $$;

revoke all on function public.sinau_hash(text) from public, anon, authenticated;
grant execute on function public.sinau_daftar(uuid, text, text, text, text) to anon, authenticated;
grant execute on function public.sinau_cek_pemilik(text) to anon, authenticated;
grant execute on function public.sinau_daftar_perangkat(text) to anon, authenticated;
grant execute on function public.sinau_atur(text, uuid, text, text) to anon, authenticated;
grant execute on function public.sinau_masa(text, uuid, int, date) to anon, authenticated;

-- Sandi pemilik (GANTI dulu!). Menjalankan ulang baris ini = mengganti sandi.
insert into public.pemilik (id, sandi_hash)
values (1, public.sinau_hash('GANTI-SANDI-PEMILIK'))
on conflict (id) do update set sandi_hash = excluded.sandi_hash;
