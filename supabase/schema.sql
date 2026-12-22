-- ============================================================================
-- Kalakruti Supabase PostgreSQL Schema, RLS Policies, Realtime & Storage Buckets
-- Run this script in the Supabase Dashboard > SQL Editor.
-- Safe to re-run (idempotent where possible).
--
-- AUTHENTICATION SETUP (Firebase Auth -> Supabase Third-Party Auth):
--   1. In Supabase Dashboard > Authentication > Sign In / Providers (or Third-Party Auth),
--      enable Firebase Auth and enter your Firebase Project ID:
--        gen-lang-client-0784315203
--   2. The Android app authenticates users via Firebase Auth (Google Sign-In via
--      Jetpack Credential Manager) and sends the Firebase ID token in the
--      `Authorization: Bearer <firebase_id_token>` header.
--   3. Because Firebase UIDs are opaque strings (not UUIDs), all user ID columns
--      below use `text` and RLS policies match `(auth.jwt() ->> 'sub')`.
-- ============================================================================

create extension if not exists "pgcrypto";

-- ----------------------------------------------------------------------------
-- 1. Categories (lookup table seeded with Kalakruti's 6 heritage traditions)
-- ----------------------------------------------------------------------------
create table if not exists public.categories (
    id text primary key,
    display_name text not null,
    region_hint text not null default '',
    description text not null default '',
    sort_order integer not null default 0,
    created_at timestamptz not null default now()
);

insert into public.categories (id, display_name, region_hint, description, sort_order) values
    ('POTTERY', 'Pottery & Ceramics', 'Jaipur & Khurja', 'Blue pottery, terracotta vessels & wheel-thrown stoneware', 1),
    ('HANDLOOM', 'Handloom & Textiles', 'Varanasi & Kutch', 'Banarasi silk, block-printed cotton & zari weaves', 2),
    ('METALCRAFT', 'Brass & Metalcraft', 'Moradabad & Bastar', 'Dhokra figurines, carved diyas & heirloom brassware', 3),
    ('WOODCRAFT', 'Woodcraft & Carving', 'Saharanpur & Channapatna', 'Inlaid boxes, turned toys & sacred relief panels', 4),
    ('PAINTING', 'Folk Paintings', 'Madhubani & Warli', 'Natural-pigment canvas art & heritage scrolls', 5),
    ('JEWELLERY', 'Artisan Jewellery', 'Jaipur & Bidar', 'Meenakari enamel, silver filigree & beadwork', 6)
on conflict (id) do update set
    display_name = excluded.display_name,
    region_hint = excluded.region_hint,
    description = excluded.description,
    sort_order = excluded.sort_order;

-- ----------------------------------------------------------------------------
-- 2. User Profiles (keyed by Firebase Auth UID)
-- ----------------------------------------------------------------------------
-- Drop legacy Supabase Auth trigger if upgrading from an earlier schema.
drop trigger if exists on_auth_user_created on auth.users;
drop function if exists public.handle_new_auth_user();

create table if not exists public.profiles (
    id text primary key check (char_length(trim(id)) > 0),
    full_name text not null default '',
    phone_number text not null default '',
    email text not null default '',
    role text not null check (role in ('SELLER', 'BUYER')) default 'BUYER',
    studio_or_city text not null default '',
    bio text not null default '',
    craft_specialty text not null default '',
    avatar_url text,
    is_onboarded boolean not null default false,
    auth_method text not null default 'GOOGLE' check (auth_method in ('GOOGLE')),
    years_of_experience integer not null default 0 check (years_of_experience >= 0),
    shipping_address text not null default '',
    city text not null default '',
    state text not null default '',
    pin_code text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Safe upgrade if public.profiles was created before Phase 2 onboarding fields existed.
alter table public.profiles add column if not exists shipping_address text not null default '';
alter table public.profiles add column if not exists city text not null default '';
alter table public.profiles add column if not exists state text not null default '';
alter table public.profiles add column if not exists pin_code text not null default '';

create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

drop trigger if exists trg_profiles_updated_at on public.profiles;
create trigger trg_profiles_updated_at
before update on public.profiles
for each row execute function public.set_updated_at();

-- ----------------------------------------------------------------------------
-- 3. Products
-- ----------------------------------------------------------------------------
create table if not exists public.products (
    id uuid primary key default gen_random_uuid(),
    seller_id text not null references public.profiles (id) on delete cascade,
    seller_name text not null,
    seller_location text not null default '',
    category_id text not null references public.categories (id) on delete restrict,
    title text not null check (char_length(trim(title)) > 0),
    description text not null default '',
    price_inr numeric(12, 2) not null check (price_inr > 0),
    available_quantity integer not null check (available_quantity >= 0),
    tags text[] not null default '{}',
    status text not null check (status in ('PUBLISHED', 'DRAFT', 'OUT_OF_STOCK')) default 'PUBLISHED',
    image_url text,
    enhanced_image_url text,
    is_featured boolean not null default false,
    is_recommended boolean not null default false,
    created_with_ai boolean not null default false,
    enhancement_preset text not null default 'ORIGINAL',
    materials_note text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_products_seller_id on public.products (seller_id);
create index if not exists idx_products_category_id on public.products (category_id);
create index if not exists idx_products_status on public.products (status, created_at desc);

-- Safe upgrade if public.products was created before enhanced_image_url / additional_image_urls existed.
alter table public.products add column if not exists enhanced_image_url text;
alter table public.products add column if not exists additional_image_urls text[] not null default '{}';

drop trigger if exists trg_products_updated_at on public.products;
create trigger trg_products_updated_at
before update on public.products
for each row execute function public.set_updated_at();

-- ----------------------------------------------------------------------------
-- 4. Saved Products (Buyer wishlist)
-- ----------------------------------------------------------------------------
create table if not exists public.saved_products (
    buyer_id text not null references public.profiles (id) on delete cascade,
    product_id uuid not null references public.products (id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (buyer_id, product_id)
);

-- ----------------------------------------------------------------------------
-- 5. Shared Conversations (Buyer <-> Seller)
-- ----------------------------------------------------------------------------
create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    buyer_id text not null references public.profiles (id) on delete cascade,
    buyer_name text not null,
    seller_id text not null references public.profiles (id) on delete cascade,
    seller_name text not null,
    seller_location text not null default '',
    product_id uuid references public.products (id) on delete set null,
    product_title text,
    product_image_url text,
    last_message text not null default '',
    last_message_at timestamptz not null default now(),
    unread_for_buyer boolean not null default false,
    unread_for_seller boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists idx_conversations_buyer_id on public.conversations (buyer_id);
create index if not exists idx_conversations_seller_id on public.conversations (seller_id);
create index if not exists idx_conversations_product_id on public.conversations (product_id);

-- ----------------------------------------------------------------------------
-- 6. Messages (within shared Conversations)
-- ----------------------------------------------------------------------------
create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations (id) on delete cascade,
    sender_id text not null references public.profiles (id) on delete cascade,
    sender_name text not null,
    body text not null default '',
    image_url text,
    image_mime_type text,
    created_at timestamptz not null default now()
);

-- Safe upgrade if public.messages was created before image attachments existed.
alter table public.messages add column if not exists image_url text;
alter table public.messages add column if not exists image_mime_type text;
alter table public.messages drop constraint if exists messages_body_check;
alter table public.messages drop constraint if exists messages_body_or_image_check;
alter table public.messages add constraint messages_body_or_image_check
    check (char_length(trim(body)) > 0 or (image_url is not null and char_length(trim(image_url)) > 0));

create index if not exists idx_messages_conversation_created on public.messages (conversation_id, created_at asc);

-- ----------------------------------------------------------------------------
-- 7. Enquiries
-- ----------------------------------------------------------------------------
create table if not exists public.enquiries (
    id uuid primary key default gen_random_uuid(),
    product_id uuid not null references public.products (id) on delete cascade,
    product_title text not null,
    product_image_url text,
    buyer_id text not null references public.profiles (id) on delete cascade,
    buyer_name text not null,
    seller_id text not null references public.profiles (id) on delete cascade,
    seller_name text not null,
    conversation_id uuid not null references public.conversations (id) on delete cascade,
    message text not null check (char_length(trim(message)) > 0),
    requested_quantity integer not null check (requested_quantity >= 1),
    status text not null check (status in ('PENDING', 'REPLIED', 'CLOSED')) default 'PENDING',
    created_at timestamptz not null default now()
);

create index if not exists idx_enquiries_buyer_id on public.enquiries (buyer_id);
create index if not exists idx_enquiries_seller_id on public.enquiries (seller_id);

-- ----------------------------------------------------------------------------
-- 7B. Orders (Buyer <-> Seller craft orders & fulfillment tracking)
-- ----------------------------------------------------------------------------
create table if not exists public.orders (
    id uuid primary key default gen_random_uuid(),
    product_id uuid not null references public.products (id) on delete cascade,
    product_title text not null,
    product_image_url text,
    buyer_id text not null references public.profiles (id) on delete cascade,
    buyer_name text not null,
    seller_id text not null references public.profiles (id) on delete cascade,
    seller_name text not null,
    conversation_id uuid references public.conversations (id) on delete set null,
    quantity integer not null check (quantity >= 1),
    unit_price_inr numeric(12, 2) not null check (unit_price_inr >= 0),
    total_price_inr numeric(12, 2) not null check (total_price_inr >= 0),
    shipping_address text not null check (char_length(trim(shipping_address)) > 0),
    buyer_note text not null default '',
    tracking_note text not null default '',
    status text not null check (status in ('REQUESTED', 'CONFIRMED', 'PACKED', 'SHIPPED', 'DELIVERED', 'CANCELLED')) default 'REQUESTED',
    has_review boolean not null default false,
    order_reference text not null default '',
    subtotal_inr numeric(12, 2) not null default 0 check (subtotal_inr >= 0),
    shipping_inr numeric(12, 2) not null default 99 check (shipping_inr >= 0),
    grand_total_inr numeric(12, 2) not null default 0 check (grand_total_inr >= subtotal_inr),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Safe upgrade if public.orders was created before Phase 2 WhatsApp order fields existed.
alter table public.orders add column if not exists order_reference text not null default '';
alter table public.orders add column if not exists subtotal_inr numeric(12, 2) not null default 0;
alter table public.orders add column if not exists shipping_inr numeric(12, 2) not null default 99;
alter table public.orders add column if not exists grand_total_inr numeric(12, 2) not null default 0;
alter table public.orders add column if not exists buyer_phone text not null default '';
alter table public.orders add column if not exists seller_phone text not null default '';

create unique index if not exists idx_orders_reference_unique
    on public.orders (order_reference)
    where order_reference <> '';

create index if not exists idx_orders_buyer_id on public.orders (buyer_id, updated_at desc);
create index if not exists idx_orders_seller_id on public.orders (seller_id, updated_at desc);
create index if not exists idx_orders_product_id on public.orders (product_id);

drop trigger if exists trg_orders_updated_at on public.orders;
create trigger trg_orders_updated_at
before update on public.orders
for each row execute function public.set_updated_at();

-- Server-side order notifications via SECURITY DEFINER triggers so cross-user
-- alerts bypass client-scoped RLS on public.notifications safely.
create or replace function public.notify_seller_on_order_insert()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_ref text;
begin
    v_ref := coalesce(nullif(trim(new.order_reference), ''), 'KK-' || upper(right(new.id::text, 6)));
    insert into public.notifications (user_id, title, body, type, reference_id, is_read)
    values (
        new.seller_id,
        'New Order Request',
        format(
            'Buyer %s placed order %s for "%s" (Qty: %s).',
            coalesce(nullif(trim(new.buyer_name), ''), 'Kalakriti Buyer'),
            v_ref,
            coalesce(nullif(trim(new.product_title), ''), 'Handcrafted Item'),
            greatest(new.quantity, 1)
        ),
        'ORDER',
        new.id::text,
        false
    );
    return new;
exception when others then
    raise warning 'notify_seller_on_order_insert failed for order %: %', new.id, sqlerrm;
    return new;
end;
$$;

drop trigger if exists trg_orders_notify_seller_insert on public.orders;
create trigger trg_orders_notify_seller_insert
after insert on public.orders
for each row execute function public.notify_seller_on_order_insert();

create or replace function public.notify_on_order_status_change()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_ref text;
    v_recipient text;
    v_title text;
    v_body text;
begin
    if old.status is not distinct from new.status then
        return new;
    end if;

    v_ref := coalesce(nullif(trim(new.order_reference), ''), 'KK-' || upper(right(new.id::text, 6)));
    if new.status = 'CANCELLED' then
        v_recipient := new.seller_id;
        v_title := 'Order Cancelled';
        v_body := format('Order %s for "%s" was cancelled.', v_ref, coalesce(nullif(trim(new.product_title), ''), 'Handcrafted Item'));
    else
        v_recipient := new.buyer_id;
        v_title := format('Order %s', initcap(lower(new.status)));
        v_body := format('Your order %s for "%s" is now %s.', v_ref, coalesce(nullif(trim(new.product_title), ''), 'Handcrafted Item'), initcap(lower(new.status)));
    end if;

    insert into public.notifications (user_id, title, body, type, reference_id, is_read)
    values (v_recipient, v_title, v_body, 'ORDER', new.id::text, false);
    return new;
exception when others then
    raise warning 'notify_on_order_status_change failed for order %: %', new.id, sqlerrm;
    return new;
end;
$$;

drop trigger if exists trg_orders_notify_status_change on public.orders;
create trigger trg_orders_notify_status_change
after update of status on public.orders
for each row execute function public.notify_on_order_status_change();

-- Scoped RPC helper: returns only the seller's registered WhatsApp number to signed-in users.
create or replace function public.get_seller_whatsapp(target_seller_id text)
returns text
language sql
stable
security definer
set search_path = public
as $$
    select p.phone_number
    from public.profiles p
    where nullif(auth.jwt() ->> 'sub', '') is not null
      and p.id = target_seller_id
      and p.role = 'SELLER'
    limit 1;
$$;

grant execute on function public.get_seller_whatsapp(text) to anon, authenticated;

-- ----------------------------------------------------------------------------
-- 8. Notifications (live alerts for messages, enquiries, and listings)
-- ----------------------------------------------------------------------------
create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.profiles (id) on delete cascade,
    title text not null check (char_length(trim(title)) > 0),
    body text not null default '',
    type text not null default 'GENERAL',
    reference_id text,
    is_read boolean not null default false,
    created_at timestamptz not null default now()
);

create index if not exists idx_notifications_user_created on public.notifications (user_id, created_at desc);

-- ----------------------------------------------------------------------------
-- 8A. Product Reviews (persistent buyer reviews linked to products & profiles)
-- ----------------------------------------------------------------------------
create table if not exists public.product_reviews (
    id uuid primary key default gen_random_uuid(),
    product_id uuid not null references public.products (id) on delete cascade,
    reviewer_id text not null references public.profiles (id) on delete cascade,
    reviewer_name text not null default 'Kalakriti Buyer',
    rating integer not null check (rating between 1 and 5),
    comment text not null check (char_length(trim(comment)) >= 4),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint product_reviews_unique_per_buyer unique (product_id, reviewer_id)
);

create index if not exists idx_product_reviews_product_id on public.product_reviews (product_id, created_at desc);
create index if not exists idx_product_reviews_reviewer_id on public.product_reviews (reviewer_id);

drop trigger if exists trg_product_reviews_updated_at on public.product_reviews;
create trigger trg_product_reviews_updated_at
before update on public.product_reviews
for each row execute function public.set_updated_at();

-- Safe non-PII seller profile view for public storefront browsing (no phone/email/address).
create or replace view public.public_seller_profiles as
select
    id,
    full_name,
    role,
    studio_or_city,
    bio,
    craft_specialty,
    avatar_url,
    is_onboarded,
    years_of_experience
from public.profiles
where role = 'SELLER';

grant select on public.public_seller_profiles to anon, authenticated;

-- ----------------------------------------------------------------------------
-- 8B. Kalakruti AI Assistant Conversations & Messages (Seller/Artist only)
-- ----------------------------------------------------------------------------
create table if not exists public.ai_conversations (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.profiles (id) on delete cascade,
    title text not null default 'Kalakriti AI',
    last_message text not null default '',
    last_message_at timestamptz not null default now(),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create unique index if not exists idx_ai_conversations_user_unique on public.ai_conversations (user_id);

drop trigger if exists trg_ai_conversations_updated_at on public.ai_conversations;
create trigger trg_ai_conversations_updated_at
before update on public.ai_conversations
for each row execute function public.set_updated_at();

create table if not exists public.ai_messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.ai_conversations (id) on delete cascade,
    user_id text not null references public.profiles (id) on delete cascade,
    role text not null check (role in ('USER', 'ASSISTANT')),
    content text not null default '',
    image_url text,
    image_mime_type text,
    created_at timestamptz not null default now(),
    constraint ai_messages_content_or_image_check
        check (char_length(trim(content)) > 0 or (image_url is not null and char_length(trim(image_url)) > 0))
);

create index if not exists idx_ai_messages_conv_created on public.ai_messages (conversation_id, created_at asc);
create index if not exists idx_ai_messages_user_created on public.ai_messages (user_id, created_at asc);

create or replace function public.is_authenticated_seller()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select nullif(auth.jwt() ->> 'sub', '') is not null
        and exists (
            select 1
            from public.profiles p
            where p.id = (auth.jwt() ->> 'sub')
              and p.role = 'SELLER'
        );
$$;

grant execute on function public.is_authenticated_seller() to anon, authenticated;

-- ----------------------------------------------------------------------------
-- 9. Row Level Security (RLS) Policies using Firebase JWT `sub` claim
-- ----------------------------------------------------------------------------
alter table public.categories enable row level security;
alter table public.profiles enable row level security;
alter table public.products enable row level security;
alter table public.saved_products enable row level security;
alter table public.conversations enable row level security;
alter table public.messages enable row level security;
alter table public.enquiries enable row level security;
alter table public.orders enable row level security;
alter table public.notifications enable row level security;
alter table public.product_reviews enable row level security;
alter table public.ai_conversations enable row level security;
alter table public.ai_messages enable row level security;

-- Explicit schema & table grants required on newer Supabase projects.
-- Note: Standard Firebase Auth ID tokens do not carry a custom `role: "authenticated"`
-- claim, so Supabase executes verified Firebase requests under the `anon` Postgres role.
-- Every private/write RLS policy below therefore applies `to anon, authenticated` AND
-- explicitly requires `nullif(auth.jwt() ->> 'sub', '') is not null` plus ownership checks,
-- so truly unauthenticated requests (only publishable key, no Firebase token) get zero access.
-- (If you later add a Firebase Admin backend that sets `role: "authenticated"` as a custom
-- claim on every Firebase user, you can scope these grants and policies strictly to `authenticated`.)
grant usage on schema public to anon, authenticated;
grant select on public.categories to anon, authenticated;
grant select, insert, update, delete on public.profiles to anon, authenticated;
grant select, insert, update, delete on public.products to anon, authenticated;
grant select, insert, update, delete on public.saved_products to anon, authenticated;
grant select, insert, update, delete on public.conversations to anon, authenticated;
grant select, insert, update, delete on public.messages to anon, authenticated;
grant select, insert, update, delete on public.enquiries to anon, authenticated;
grant select, insert, update, delete on public.orders to anon, authenticated;
grant select, insert, update, delete on public.notifications to anon, authenticated;
grant select, insert, update, delete on public.product_reviews to anon, authenticated;
grant select, insert, update, delete on public.ai_conversations to anon, authenticated;
grant select, insert, update, delete on public.ai_messages to anon, authenticated;

-- Categories: publicly readable lookup table
drop policy if exists "categories_public_read" on public.categories;
create policy "categories_public_read" on public.categories
for select using (true);

-- Product reviews: publicly readable; only signed-in owner can create/update/delete their review
drop policy if exists "product_reviews_public_read" on public.product_reviews;
create policy "product_reviews_public_read" on public.product_reviews
for select using (true);

drop policy if exists "product_reviews_insert_own" on public.product_reviews;
create policy "product_reviews_insert_own" on public.product_reviews
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = reviewer_id
);

drop policy if exists "product_reviews_update_own" on public.product_reviews;
create policy "product_reviews_update_own" on public.product_reviews
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = reviewer_id
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = reviewer_id
);

drop policy if exists "product_reviews_delete_own" on public.product_reviews;
create policy "product_reviews_delete_own" on public.product_reviews
for delete to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = reviewer_id
);

-- Profiles: require signed-in JWT (removes unauthenticated access to phone_number/email/address).
-- Public non-PII storefront browsing should use public.public_seller_profiles;
-- seller WhatsApp lookup during Order Now uses public.get_seller_whatsapp(target_seller_id).
drop policy if exists "profiles_select_authenticated" on public.profiles;
create policy "profiles_select_authenticated" on public.profiles
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
);

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = id
);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = id
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = id
);

drop policy if exists "profiles_delete_own" on public.profiles;
create policy "profiles_delete_own" on public.profiles
for delete to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = id
);

-- Products: everyone can view PUBLISHED listings; sellers manage their own rows
drop policy if exists "products_select_published_or_own" on public.products;
create policy "products_select_published_or_own" on public.products
for select
using (
    status = 'PUBLISHED'
    or (nullif(auth.jwt() ->> 'sub', '') is not null and (auth.jwt() ->> 'sub') = seller_id)
);

drop policy if exists "products_insert_own" on public.products;
create policy "products_insert_own" on public.products
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = seller_id
);

drop policy if exists "products_update_own" on public.products;
create policy "products_update_own" on public.products
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = seller_id
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = seller_id
);

drop policy if exists "products_delete_own" on public.products;
create policy "products_delete_own" on public.products
for delete to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = seller_id
);

-- Saved products: strictly scoped to the owning buyer
drop policy if exists "saved_products_manage_own" on public.saved_products;
create policy "saved_products_manage_own" on public.saved_products
for all to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = buyer_id
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = buyer_id
);

-- Conversations: strictly scoped to buyer & seller participants
drop policy if exists "conversations_select_participant" on public.conversations;
create policy "conversations_select_participant" on public.conversations
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

drop policy if exists "conversations_insert_buyer" on public.conversations;
create policy "conversations_insert_buyer" on public.conversations
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = buyer_id
);

drop policy if exists "conversations_update_participant" on public.conversations;
create policy "conversations_update_participant" on public.conversations
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

-- Messages: strictly scoped to participants in the parent conversation
drop policy if exists "messages_select_participant" on public.messages;
create policy "messages_select_participant" on public.messages
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and exists (
        select 1 from public.conversations c
        where c.id = messages.conversation_id
          and (c.buyer_id = (auth.jwt() ->> 'sub') or c.seller_id = (auth.jwt() ->> 'sub'))
    )
);

drop policy if exists "messages_insert_participant" on public.messages;
create policy "messages_insert_participant" on public.messages
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = sender_id
    and exists (
        select 1 from public.conversations c
        where c.id = messages.conversation_id
          and (c.buyer_id = (auth.jwt() ->> 'sub') or c.seller_id = (auth.jwt() ->> 'sub'))
    )
);

-- Enquiries: buyers create & view their own; sellers view & update status of received enquiries
drop policy if exists "enquiries_select_participant" on public.enquiries;
create policy "enquiries_select_participant" on public.enquiries
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

drop policy if exists "enquiries_insert_buyer" on public.enquiries;
create policy "enquiries_insert_buyer" on public.enquiries
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = buyer_id
);

drop policy if exists "enquiries_update_seller_or_buyer" on public.enquiries;
create policy "enquiries_update_seller_or_buyer" on public.enquiries
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

-- Orders: buyers create orders; participants view and update fulfillment / cancellation
drop policy if exists "orders_select_participant" on public.orders;
create policy "orders_select_participant" on public.orders
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

drop policy if exists "orders_insert_buyer" on public.orders;
create policy "orders_insert_buyer" on public.orders
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = buyer_id
);

drop policy if exists "orders_update_participant" on public.orders;
create policy "orders_update_participant" on public.orders
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and ((auth.jwt() ->> 'sub') = buyer_id or (auth.jwt() ->> 'sub') = seller_id)
);

-- Notifications: strictly scoped to recipient user
drop policy if exists "notifications_select_own" on public.notifications;
create policy "notifications_select_own" on public.notifications
for select to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "notifications_insert_authenticated" on public.notifications;
create policy "notifications_insert_authenticated" on public.notifications
for insert to anon, authenticated
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "notifications_update_own" on public.notifications;
create policy "notifications_update_own" on public.notifications
for update to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = user_id
)
with check (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "notifications_delete_own" on public.notifications;
create policy "notifications_delete_own" on public.notifications
for delete to anon, authenticated
using (
    nullif(auth.jwt() ->> 'sub', '') is not null
    and (auth.jwt() ->> 'sub') = user_id
);

-- Kalakruti AI Conversations: strictly authenticated SELLER & owner-scoped
drop policy if exists "ai_conversations_select_seller_own" on public.ai_conversations;
create policy "ai_conversations_select_seller_own" on public.ai_conversations
for select to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "ai_conversations_insert_seller_own" on public.ai_conversations;
create policy "ai_conversations_insert_seller_own" on public.ai_conversations
for insert to anon, authenticated
with check (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "ai_conversations_update_seller_own" on public.ai_conversations;
create policy "ai_conversations_update_seller_own" on public.ai_conversations
for update to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
)
with check (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "ai_conversations_delete_seller_own" on public.ai_conversations;
create policy "ai_conversations_delete_seller_own" on public.ai_conversations
for delete to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

-- Kalakruti AI Messages: strictly authenticated SELLER & owning conversation participant
drop policy if exists "ai_messages_select_seller_own" on public.ai_messages;
create policy "ai_messages_select_seller_own" on public.ai_messages
for select to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
    and exists (
        select 1 from public.ai_conversations c
        where c.id = ai_messages.conversation_id
          and c.user_id = (auth.jwt() ->> 'sub')
    )
);

drop policy if exists "ai_messages_insert_seller_own" on public.ai_messages;
create policy "ai_messages_insert_seller_own" on public.ai_messages
for insert to anon, authenticated
with check (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
    and exists (
        select 1 from public.ai_conversations c
        where c.id = ai_messages.conversation_id
          and c.user_id = (auth.jwt() ->> 'sub')
    )
);

drop policy if exists "ai_messages_update_seller_own" on public.ai_messages;
create policy "ai_messages_update_seller_own" on public.ai_messages
for update to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
)
with check (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

drop policy if exists "ai_messages_delete_seller_own" on public.ai_messages;
create policy "ai_messages_delete_seller_own" on public.ai_messages
for delete to anon, authenticated
using (
    public.is_authenticated_seller()
    and (auth.jwt() ->> 'sub') = user_id
);

-- ----------------------------------------------------------------------------
-- 10. Storage Buckets & Access Policies
--     Suggested buckets: product-images, profile-images, enhanced-images
-- ----------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    ('product-images', 'product-images', true, 10485760, array['image/jpeg', 'image/png', 'image/webp', 'image/gif']),
    ('profile-images', 'profile-images', true, 5242880, array['image/jpeg', 'image/png', 'image/webp']),
    ('enhanced-images', 'enhanced-images', true, 10485760, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

-- Product images: public read, owner folder (<firebase_uid>/...) write/update/delete
drop policy if exists "product_images_public_read" on storage.objects;
create policy "product_images_public_read" on storage.objects
for select using (bucket_id = 'product-images');

drop policy if exists "product_images_owner_insert" on storage.objects;
create policy "product_images_owner_insert" on storage.objects
for insert to anon, authenticated
with check (
    bucket_id = 'product-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "product_images_owner_update" on storage.objects;
create policy "product_images_owner_update" on storage.objects
for update to anon, authenticated
using (
    bucket_id = 'product-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
)
with check (
    bucket_id = 'product-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "product_images_owner_delete" on storage.objects;
create policy "product_images_owner_delete" on storage.objects
for delete to anon, authenticated
using (
    bucket_id = 'product-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

-- Profile images: public read, owner folder (<firebase_uid>/...) write/update/delete
drop policy if exists "profile_images_public_read" on storage.objects;
create policy "profile_images_public_read" on storage.objects
for select using (bucket_id = 'profile-images');

drop policy if exists "profile_images_owner_insert" on storage.objects;
create policy "profile_images_owner_insert" on storage.objects
for insert to anon, authenticated
with check (
    bucket_id = 'profile-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "profile_images_owner_update" on storage.objects;
create policy "profile_images_owner_update" on storage.objects
for update to anon, authenticated
using (
    bucket_id = 'profile-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
)
with check (
    bucket_id = 'profile-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "profile_images_owner_delete" on storage.objects;
create policy "profile_images_owner_delete" on storage.objects
for delete to anon, authenticated
using (
    bucket_id = 'profile-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

-- Enhanced images: public read, owner folder (<firebase_uid>/...) write/update/delete
drop policy if exists "enhanced_images_public_read" on storage.objects;
create policy "enhanced_images_public_read" on storage.objects
for select using (bucket_id = 'enhanced-images');

drop policy if exists "enhanced_images_owner_insert" on storage.objects;
create policy "enhanced_images_owner_insert" on storage.objects
for insert to anon, authenticated
with check (
    bucket_id = 'enhanced-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "enhanced_images_owner_update" on storage.objects;
create policy "enhanced_images_owner_update" on storage.objects
for update to anon, authenticated
using (
    bucket_id = 'enhanced-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
)
with check (
    bucket_id = 'enhanced-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

drop policy if exists "enhanced_images_owner_delete" on storage.objects;
create policy "enhanced_images_owner_delete" on storage.objects
for delete to anon, authenticated
using (
    bucket_id = 'enhanced-images'
    and nullif(auth.jwt() ->> 'sub', '') is not null
    and (storage.foldername(name))[1] = (auth.jwt() ->> 'sub')
);

-- ----------------------------------------------------------------------------
-- 11. Supabase Realtime (live updates for messages, conversations, enquiries & notifications)
-- ----------------------------------------------------------------------------
alter table public.messages replica identity full;
alter table public.conversations replica identity full;
alter table public.enquiries replica identity full;
alter table public.orders replica identity full;
alter table public.notifications replica identity full;

do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        begin
            alter publication supabase_realtime add table public.messages;
        exception when duplicate_object then null;
        end;
        begin
            alter publication supabase_realtime add table public.conversations;
        exception when duplicate_object then null;
        end;
        begin
            alter publication supabase_realtime add table public.enquiries;
        exception when duplicate_object then null;
        end;
        begin
            alter publication supabase_realtime add table public.orders;
        exception when duplicate_object then null;
        end;
        begin
            alter publication supabase_realtime add table public.notifications;
        exception when duplicate_object then null;
        end;
    end if;
end;
$$;
