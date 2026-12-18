-- Esquema del servidor para sincronizar las listas.
-- Ejecutar una vez en el editor SQL del proyecto de Supabase.
--
-- No hay cuentas de usuario: cada lista se identifica por un código aleatorio
-- que la app envía en la cabecera `x-list-code`. Las políticas RLS solo dejan
-- leer y escribir las filas de la lista cuyo código coincide con esa cabecera.

create table if not exists public.lists (
    code text primary key,
    created_at bigint not null
);

create table if not exists public.items (
    id text primary key,
    list_code text not null references public.lists (code) on delete cascade,
    name text not null,
    quantity integer not null default 1,
    purchased boolean not null default false,
    created_at bigint not null,
    updated_at bigint not null
);

create index if not exists items_list_code_idx on public.items (list_code);

-- Código de la lista enviado por la app.
create or replace function public.request_list_code() returns text
language sql stable
set search_path = ''
as $$
    select current_setting('request.headers', true)::json ->> 'x-list-code'
$$;

alter table public.lists enable row level security;
alter table public.items enable row level security;

drop policy if exists lists_por_codigo on public.lists;
create policy lists_por_codigo on public.lists
    for all to anon
    using (code = public.request_list_code())
    with check (code = public.request_list_code());

drop policy if exists items_por_codigo on public.items;
create policy items_por_codigo on public.items
    for all to anon
    using (list_code = public.request_list_code())
    with check (list_code = public.request_list_code());

grant select, insert on public.lists to anon;
grant select, insert, update, delete on public.items to anon;

-- Gana el cambio más reciente: se ignora una actualización más antigua que la guardada.
create or replace function public.items_ultimo_gana() returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if new.updated_at < old.updated_at then
        return null;
    end if;
    return new;
end
$$;

drop trigger if exists items_ultimo_gana on public.items;
create trigger items_ultimo_gana
    before update on public.items
    for each row execute function public.items_ultimo_gana();
