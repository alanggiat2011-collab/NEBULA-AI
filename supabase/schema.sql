-- NEBULA AI database schema
-- Run once in Supabase SQL Editor. Do not expose the service-role key to Android or web clients.
create extension if not exists pgcrypto;

create table if not exists public.nebula_accounts (
  id uuid primary key default gen_random_uuid(),
  username text not null unique,
  display_name text,
  status text not null default 'active' check (status in ('active','locked')),
  app_locked boolean not null default false,
  gemini_enabled boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.nebula_admins (
  id uuid primary key default gen_random_uuid(),
  username text not null unique,
  password_hash text not null,
  status text not null default 'active' check (status in ('active','locked')),
  created_at timestamptz not null default now(),
  last_login_at timestamptz
);

create table if not exists public.nebula_tokens (
  id uuid primary key default gen_random_uuid(),
  account_id uuid not null references public.nebula_accounts(id) on delete cascade,
  token_hash text not null unique,
  token_type text not null default 'admin_issued' check (token_type in ('admin_issued','getkey','paid')),
  status text not null default 'active' check (status in ('active','revoked')),
  gemini_enabled boolean not null default false,
  expires_at timestamptz,
  created_at timestamptz not null default now(),
  last_used_at timestamptz
);
create index if not exists idx_nebula_tokens_account on public.nebula_tokens(account_id);
create index if not exists idx_nebula_tokens_expiry on public.nebula_tokens(expires_at);

create table if not exists public.nebula_conversations (
  id uuid primary key default gen_random_uuid(),
  account_id uuid not null references public.nebula_accounts(id) on delete cascade,
  title text not null default 'Cuộc trò chuyện mới',
  messages jsonb not null default '[]'::jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_nebula_conversations_account on public.nebula_conversations(account_id, updated_at desc);

create table if not exists public.nebula_files (
  id uuid primary key default gen_random_uuid(),
  account_id uuid not null references public.nebula_accounts(id) on delete cascade,
  object_key text not null unique,
  name text not null,
  mime text not null,
  size_bytes bigint not null default 0,
  created_at timestamptz not null default now()
);
create index if not exists idx_nebula_files_account on public.nebula_files(account_id, created_at desc);

create table if not exists public.nebula_getkey_claims (
  id uuid primary key default gen_random_uuid(),
  account_id uuid references public.nebula_accounts(id) on delete set null,
  claim_code_hash text not null,
  status text not null default 'pending' check (status in ('pending','completed','rejected')),
  token_id uuid references public.nebula_tokens(id) on delete set null,
  token_days integer not null default 1,
  gemini_enabled boolean not null default false,
  expires_at timestamptz,
  created_at timestamptz not null default now()
);
alter table public.nebula_getkey_claims add column if not exists token_days integer not null default 1;
alter table public.nebula_getkey_claims add column if not exists gemini_enabled boolean not null default false;
alter table public.nebula_getkey_claims add column if not exists expires_at timestamptz;
create unique index if not exists idx_nebula_getkey_claim_hash on public.nebula_getkey_claims(claim_code_hash);

create table if not exists public.nebula_products (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  description text not null default '',
  price_amount integer not null default 0 check (price_amount >= 0),
  currency text not null default 'VND',
  token_days integer not null default 30 check (token_days > 0),
  token_gemini_enabled boolean not null default false,
  active boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.nebula_orders (
  id uuid primary key default gen_random_uuid(),
  account_id uuid references public.nebula_accounts(id) on delete set null,
  product_id uuid not null references public.nebula_products(id),
  buyer_username text not null,
  amount integer not null,
  currency text not null default 'VND',
  status text not null default 'pending' check (status in ('pending','paid','cancelled','refunded')),
  payment_reference text,
  claim_secret_hash text,
  token_id uuid references public.nebula_tokens(id) on delete set null,
  token_claimed_at timestamptz,
  created_at timestamptz not null default now(),
  paid_at timestamptz
);
alter table public.nebula_orders add column if not exists claim_secret_hash text;
alter table public.nebula_orders add column if not exists token_claimed_at timestamptz;
create unique index if not exists idx_nebula_orders_claim_hash on public.nebula_orders(claim_secret_hash) where claim_secret_hash is not null;
create index if not exists idx_nebula_orders_status on public.nebula_orders(status, created_at desc);

create table if not exists public.nebula_audit_logs (
  id uuid primary key default gen_random_uuid(),
  admin_id uuid references public.nebula_admins(id) on delete set null,
  account_id uuid references public.nebula_accounts(id) on delete set null,
  event text not null,
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.nebula_app_config (
  key text primary key,
  value jsonb not null,
  updated_at timestamptz not null default now()
);
insert into public.nebula_app_config(key, value) values ('app_locked', 'false'::jsonb)
on conflict (key) do nothing;

-- Server-only data. Worker uses a Supabase Secret API key (service_role database role); public clients get no direct access.
alter table public.nebula_accounts enable row level security;
alter table public.nebula_admins enable row level security;
alter table public.nebula_tokens enable row level security;
alter table public.nebula_conversations enable row level security;
alter table public.nebula_files enable row level security;
alter table public.nebula_getkey_claims enable row level security;
alter table public.nebula_products enable row level security;
alter table public.nebula_orders enable row level security;
alter table public.nebula_audit_logs enable row level security;
alter table public.nebula_app_config enable row level security;

revoke all on public.nebula_accounts, public.nebula_admins, public.nebula_tokens,
  public.nebula_conversations, public.nebula_files, public.nebula_getkey_claims,
  public.nebula_products, public.nebula_orders, public.nebula_audit_logs,
  public.nebula_app_config from anon, authenticated;

grant all on public.nebula_accounts, public.nebula_admins, public.nebula_tokens,
  public.nebula_conversations, public.nebula_files, public.nebula_getkey_claims,
  public.nebula_products, public.nebula_orders, public.nebula_audit_logs,
  public.nebula_app_config to service_role;
