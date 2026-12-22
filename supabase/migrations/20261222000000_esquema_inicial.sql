-- Esquema inicial de la app de finanzas.
-- Cada fila pertenece a un usuario y RLS impide que otra cuenta la lea o modifique.
-- Los montos son pesos chilenos enteros.

create table public.compromisos (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  nombre text not null check (char_length(btrim(nombre)) between 1 and 80),
  monto bigint not null check (monto > 0),
  categoria text not null,
  primer_pago date not null,
  cuotas integer check (cuotas between 1 and 600), -- null = pago fijo sin término
  creado_en timestamptz not null default now(),
  unique (id, user_id)
);

create table public.movimientos (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  tipo text not null check (tipo in ('ingreso', 'gasto')),
  monto bigint not null check (monto > 0),
  categoria text not null,
  descripcion text not null default '' check (char_length(descripcion) <= 200),
  fecha date not null,
  -- Si el movimiento paga un compromiso: cuál y qué mes (siempre día 1).
  compromiso_id uuid,
  periodo date check (extract(day from periodo) = 1),
  creado_en timestamptz not null default now(),
  -- La llave compuesta impide enlazar un compromiso de otro usuario.
  -- Al borrar el compromiso se conservan sus pagos como gastos normales.
  foreign key (compromiso_id, user_id) references public.compromisos (id, user_id)
    on delete set null (compromiso_id),
  -- Un mismo mes no se puede pagar dos veces.
  unique (compromiso_id, periodo),
  check (compromiso_id is null or periodo is not null)
);

create index movimientos_usuario_fecha on public.movimientos (user_id, fecha desc);
create index movimientos_compromiso on public.movimientos (compromiso_id, user_id);
create index compromisos_usuario on public.compromisos (user_id);

create table public.presupuestos (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  categoria text not null,
  limite bigint not null check (limite > 0),
  primary key (user_id, categoria)
);

create table public.metas (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  nombre text not null check (char_length(btrim(nombre)) between 1 and 80),
  objetivo bigint not null check (objetivo > 0),
  ahorrado bigint not null default 0 check (ahorrado >= 0),
  fecha_limite date,
  creado_en timestamptz not null default now()
);

create index metas_usuario on public.metas (user_id);

alter table public.compromisos enable row level security;
alter table public.movimientos enable row level security;
alter table public.presupuestos enable row level security;
alter table public.metas enable row level security;

create policy "solo el dueño" on public.compromisos for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "solo el dueño" on public.movimientos for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "solo el dueño" on public.presupuestos for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "solo el dueño" on public.metas for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

revoke all on public.compromisos, public.movimientos, public.presupuestos, public.metas from anon;
grant select, insert, update, delete
  on public.compromisos, public.movimientos, public.presupuestos, public.metas to authenticated;

-- Suma (o resta, si es negativo) al ahorro en un solo paso, para no perder abonos simultáneos.
create function public.abonar_meta(p_meta uuid, p_monto bigint) returns void
language plpgsql security invoker set search_path = '' as $$
begin
  update public.metas set ahorrado = ahorrado + p_monto where id = p_meta;
  if not found then
    raise exception 'La meta no existe';
  end if;
end;
$$;

revoke execute on function public.abonar_meta(uuid, bigint) from public, anon;
grant execute on function public.abonar_meta(uuid, bigint) to authenticated;
