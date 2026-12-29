-- Ingresos fijos: un compromiso puede ser un gasto (pago mensual) o un ingreso (sueldo, beca).
-- Los ingresos se anotan solos en la cuenta indicada cuando llega su fecha.

alter table public.compromisos
  add column tipo text not null default 'gasto' check (tipo in ('ingreso', 'gasto')),
  add column cuenta_id uuid, -- donde llega el ingreso; null = sin cuenta
  add constraint compromisos_cuenta foreign key (cuenta_id, user_id)
    references public.cuentas (id, user_id) on delete set null (cuenta_id) deferrable initially deferred;

create index compromisos_cuenta on public.compromisos (cuenta_id, user_id);
