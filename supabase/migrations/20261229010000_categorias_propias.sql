-- Categorías propias: cada persona puede crear las suyas, con nombre, ícono y color.
-- Los movimientos, presupuestos y compromisos guardan su id en la columna "categoria".
-- No se borran: se archivan, para que los movimientos antiguos conserven su nombre.

create table public.categorias (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  nombre text not null check (char_length(btrim(nombre)) between 1 and 30),
  tipo text not null check (tipo in ('ingreso', 'gasto')),
  icono text not null check (char_length(icono) between 1 and 30),
  color text not null check (char_length(color) between 1 and 30),
  archivada boolean not null default false,
  creado_en timestamptz not null default now()
);

create index categorias_usuario on public.categorias (user_id);

alter table public.categorias enable row level security;

create policy "solo el dueño" on public.categorias for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

revoke all on public.categorias from anon;
grant select, insert, update on public.categorias to authenticated;
