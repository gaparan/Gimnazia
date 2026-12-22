create or replace function public.save_schedule(p_data jsonb)
returns jsonb
language plpgsql
security invoker
set search_path = public
as $$
declare
    v_updated timestamptz;
begin
    if not public.is_admin() then
        raise exception 'not_admin' using errcode = '42501';
    end if;
    update public.schedules set data = p_data where id = 1 returning updated_at into v_updated;
    if v_updated is null then
        insert into public.schedules (id, data) values (1, p_data) returning updated_at into v_updated;
    end if;
    return jsonb_build_object('updated_at', v_updated);
end;
$$;

create or replace function public.save_theme(p_tokens jsonb)
returns jsonb
language plpgsql
security invoker
set search_path = public
as $$
declare
    v_updated timestamptz;
begin
    if not public.is_admin() then
        raise exception 'not_admin' using errcode = '42501';
    end if;
    update public.app_theme set tokens = p_tokens where id = 1 returning updated_at into v_updated;
    if v_updated is null then
        insert into public.app_theme (id, tokens) values (1, p_tokens) returning updated_at into v_updated;
    end if;
    return jsonb_build_object('updated_at', v_updated);
end;
$$;

revoke all on function public.save_schedule(jsonb) from public, anon;
revoke all on function public.save_theme(jsonb) from public, anon;
grant execute on function public.save_schedule(jsonb) to authenticated;
grant execute on function public.save_theme(jsonb) to authenticated;
