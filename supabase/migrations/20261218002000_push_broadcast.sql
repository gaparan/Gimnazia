create table if not exists public.push_public_config (
    id integer primary key check (id = 1),
    project_id text not null default '',
    app_id text not null default '',
    api_key text not null default '',
    sender_id text not null default '',
    updated_at timestamptz not null default now()
);

alter table public.push_public_config enable row level security;

revoke all on table public.push_public_config from public, anon, authenticated;
grant select on table public.push_public_config to anon, authenticated;

drop policy if exists "push_public_config_read" on public.push_public_config;
create policy "push_public_config_read"
    on public.push_public_config for select
    to anon, authenticated
    using (true);

create table if not exists public.push_private_config (
    id integer primary key check (id = 1),
    service_account jsonb not null,
    updated_at timestamptz not null default now()
);

alter table public.push_private_config enable row level security;

revoke all on table public.push_private_config from public, anon, authenticated;
grant select on table public.push_private_config to authenticated;

drop policy if exists "push_private_config_admin_read" on public.push_private_config;
create policy "push_private_config_admin_read"
    on public.push_private_config for select
    to authenticated
    using (public.is_admin());

create or replace function public.save_push_config(p_public jsonb, p_service jsonb)
returns jsonb
language plpgsql
security invoker
set search_path = public
as $$
declare
    v_now timestamptz := now();
begin
    if not public.is_admin() then
        raise exception 'not_admin' using errcode = '42501';
    end if;
    if p_public is null or p_service is null then
        raise exception 'invalid_config';
    end if;
    insert into public.push_public_config (id, project_id, app_id, api_key, sender_id, updated_at)
    values (
        1,
        coalesce(p_public->>'project_id', ''),
        coalesce(p_public->>'app_id', ''),
        coalesce(p_public->>'api_key', ''),
        coalesce(p_public->>'sender_id', ''),
        v_now
    )
    on conflict (id) do update set
        project_id = excluded.project_id,
        app_id = excluded.app_id,
        api_key = excluded.api_key,
        sender_id = excluded.sender_id,
        updated_at = v_now;

    insert into public.push_private_config (id, service_account, updated_at)
    values (1, p_service, v_now)
    on conflict (id) do update set
        service_account = excluded.service_account,
        updated_at = v_now;

    return jsonb_build_object('updated_at', v_now);
end;
$$;

revoke all on function public.save_push_config(jsonb, jsonb) from public, anon;
grant execute on function public.save_push_config(jsonb, jsonb) to authenticated;
