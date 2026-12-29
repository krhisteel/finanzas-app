-- Deudas y préstamos: lo que la persona debe y lo que le deben, con sus pagos parciales.
-- Si se indica una cuenta, el préstamo y cada pago mueven su saldo (como una transferencia),
-- pero no cuentan como gasto ni ingreso del mes.

create table public.deudas (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  tipo text not null check (tipo in ('debo', 'me_deben')),
  persona text not null check (char_length(btrim(persona)) between 1 and 60),
  monto bigint not null check (monto > 0),
  fecha date not null,
  vence date,
  nota text not null default '' check (char_length(nota) <= 200),
  cuenta_id uuid, -- de donde salió o adonde llegó el dinero; null = no mueve ninguna cuenta
  creado_en timestamptz not null default now(),
  unique (id, user_id),
  constraint deudas_cuenta foreign key (cuenta_id, user_id)
    references public.cuentas (id, user_id) deferrable initially deferred
);

create table public.abonos_deuda (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  deuda_id uuid not null,
  monto bigint not null check (monto > 0),
  fecha date not null,
  cuenta_id uuid,
  creado_en timestamptz not null default now(),
  constraint abonos_deuda_deuda foreign key (deuda_id, user_id)
    references public.deudas (id, user_id) on delete cascade,
  constraint abonos_deuda_cuenta foreign key (cuenta_id, user_id)
    references public.cuentas (id, user_id) deferrable initially deferred
);

create index deudas_usuario on public.deudas (user_id);
create index deudas_cuenta on public.deudas (cuenta_id, user_id);
create index abonos_deuda_deuda on public.abonos_deuda (deuda_id, user_id);
create index abonos_deuda_cuenta on public.abonos_deuda (cuenta_id, user_id);

alter table public.deudas enable row level security;
alter table public.abonos_deuda enable row level security;

create policy "solo el dueño" on public.deudas for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "solo el dueño" on public.abonos_deuda for all to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

revoke all on public.deudas, public.abonos_deuda from anon;
grant select, insert, update, delete on public.deudas, public.abonos_deuda to authenticated;

-- El saldo de cada cuenta ahora también considera préstamos y pagos de deudas.
-- Pedir prestado o recibir un pago suma; prestar o pagar una deuda resta.
create or replace view public.cuentas_con_saldo with (security_invoker = true) as
select
  c.id, c.nombre, c.tipo, c.saldo_inicial, c.archivada, c.creado_en,
  (c.saldo_inicial
    + coalesce((select sum(case m.tipo when 'ingreso' then m.monto else -m.monto end)
                from public.movimientos m where m.cuenta_id = c.id), 0)
    + coalesce((select sum(t.monto) from public.transferencias t where t.destino_id = c.id), 0)
    - coalesce((select sum(t.monto) from public.transferencias t where t.origen_id = c.id), 0)
    + coalesce((select sum(case d.tipo when 'debo' then d.monto else -d.monto end)
                from public.deudas d where d.cuenta_id = c.id), 0)
    + coalesce((select sum(case d.tipo when 'debo' then -a.monto else a.monto end)
                from public.abonos_deuda a join public.deudas d on d.id = a.deuda_id
                where a.cuenta_id = c.id), 0)
  )::bigint as saldo
from public.cuentas c;
