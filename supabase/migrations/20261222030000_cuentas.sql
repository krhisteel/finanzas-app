-- Cuentas de dinero (efectivo, banco, ahorro, tarjeta de crédito) y transferencias entre ellas.

create table public.cuentas (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  nombre text not null check (char_length(btrim(nombre)) between 1 and 40),
  tipo text not null check (tipo in ('efectivo', 'banco', 'ahorro', 'credito')),
  saldo_inicial bigint not null default 0, -- negativo si es una deuda
  archivada boolean not null default false,
  creado_en timestamptz not null default now(),
  unique (id, user_id)
);

create index cuentas_usuario on public.cuentas (user_id);

-- Una cuenta con movimientos no se puede borrar, solo archivar: si no, cambiarían otros saldos.
-- Las llaves se revisan al final de la transacción para que sí se pueda borrar un usuario completo.
alter table public.movimientos
  add column cuenta_id uuid, -- null = sin cuenta asignada
  add constraint movimientos_cuenta foreign key (cuenta_id, user_id)
    references public.cuentas (id, user_id) deferrable initially deferred;

create index movimientos_cuenta on public.movimientos (cuenta_id, user_id);

create table public.transferencias (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  origen_id uuid not null,
  destino_id uuid not null,
  monto bigint not null check (monto > 0),
  fecha date not null,
  creado_en timestamptz not null default now(),
  check (origen_id <> destino_id),
  constraint transferencias_origen foreign key (origen_id, user_id)
    references public.cuentas (id, user_id) deferrable initially deferred,
  constraint transferencias_destino foreign key (destino_id, user_id)
    references public.cuentas (id, user_id) deferrable initially deferred
);

create index transferencias_usuario_fecha on public.transferencias (user_id, fecha desc);
create index transferencias_origen on public.transferencias (origen_id, user_id);
create index transferencias_destino on public.transferencias (destino_id, user_id);

alter table public.cuentas enable row level security;
alter table public.transferencias enable row level security;

create policy "solo el dueño" on public.cuentas for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "solo el dueño" on public.transferencias for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

-- El saldo se calcula aquí, con toda la historia, y no en el teléfono.
-- security_invoker hace que la vista respete las políticas de quien consulta.
create view public.cuentas_con_saldo with (security_invoker = true) as
select
  c.id, c.nombre, c.tipo, c.saldo_inicial, c.archivada, c.creado_en,
  (c.saldo_inicial
    + coalesce((select sum(case m.tipo when 'ingreso' then m.monto else -m.monto end)
                from public.movimientos m where m.cuenta_id = c.id), 0)
    + coalesce((select sum(t.monto) from public.transferencias t where t.destino_id = c.id), 0)
    - coalesce((select sum(t.monto) from public.transferencias t where t.origen_id = c.id), 0)
  )::bigint as saldo
from public.cuentas c;

revoke all on public.cuentas, public.transferencias, public.cuentas_con_saldo from anon;
revoke all on public.cuentas_con_saldo from authenticated;
grant select, insert, update, delete on public.cuentas, public.transferencias to authenticated;
grant select on public.cuentas_con_saldo to authenticated;
