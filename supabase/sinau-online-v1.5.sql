-- =====================================================================
-- Sinau v1.5 · masa langganan per HP. Jalankan SEKALI di Supabase → SQL Editor → New query → Run.
-- Hanya untuk database yang sudah memakai sinau-online.sql sebelumnya. Aman dijalankan ulang;
-- sandi pemilik dan daftar HP tidak berubah. HP yang sudah disetujui menjadi "tanpa batas" sampai kamu atur masanya.
-- =====================================================================

alter table public.perangkat add column if not exists berlaku_sampai timestamptz;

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

grant execute on function public.sinau_masa(text, uuid, int, date) to anon, authenticated;

-- Minta Supabase memuat ulang daftar fungsi supaya sinau_masa langsung bisa dipanggil app.
notify pgrst, 'reload schema';
