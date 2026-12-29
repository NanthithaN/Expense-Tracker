-- Lightweight idempotent seed script for deployed/production demo DB (300 records).
-- Does NOT modify or replace scripts/seed_expenses.sql.
-- Creates the main/sub categories (if missing) and inserts 300 approved expenses across the past 90 days.

DO $$
DECLARE
    admin_user_id BIGINT;
    existing_prod_seed BIGINT;

    cat_food BIGINT; cat_travel BIGINT; cat_office BIGINT; cat_utilities BIGINT;
    sub_breakfast BIGINT; sub_lunch BIGINT; sub_dinner BIGINT; sub_snacks BIGINT;
    sub_cab BIGINT; sub_biz_travel BIGINT; sub_stationery BIGINT; sub_electricity BIGINT;

    sub_ids BIGINT[];
    sub_descs TEXT[];
BEGIN
    SELECT id INTO admin_user_id FROM users WHERE role = 'ADMIN' ORDER BY id LIMIT 1;
    IF admin_user_id IS NULL THEN
        SELECT id INTO admin_user_id FROM users ORDER BY id LIMIT 1;
    END IF;
    IF admin_user_id IS NULL THEN
        RAISE EXCEPTION 'No user found in users table. Deploy and start the backend first.';
    END IF;

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Food', '#16A34A', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_food FROM category WHERE owner_id = admin_user_id AND name = 'Food';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Travel', '#2563EB', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_travel FROM category WHERE owner_id = admin_user_id AND name = 'Travel';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Office', '#D97706', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_office FROM category WHERE owner_id = admin_user_id AND name = 'Office';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Utilities', '#0891B2', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_utilities FROM category WHERE owner_id = admin_user_id AND name = 'Utilities';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Breakfast', '#22C55E', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_breakfast FROM category WHERE owner_id = admin_user_id AND name = 'Breakfast';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Lunch', '#4ADE80', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_lunch FROM category WHERE owner_id = admin_user_id AND name = 'Lunch';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Dinner', '#15803D', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_dinner FROM category WHERE owner_id = admin_user_id AND name = 'Dinner';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Snacks and Beverages', '#86EFAC', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_snacks FROM category WHERE owner_id = admin_user_id AND name = 'Snacks and Beverages';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Cab', '#3B82F6', cat_travel) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_cab FROM category WHERE owner_id = admin_user_id AND name = 'Cab';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Business Travel', '#1D4ED8', cat_travel) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_biz_travel FROM category WHERE owner_id = admin_user_id AND name = 'Business Travel';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Stationery', '#92400E', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_stationery FROM category WHERE owner_id = admin_user_id AND name = 'Stationery';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Electricity', '#06B6D4', cat_utilities) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_electricity FROM category WHERE owner_id = admin_user_id AND name = 'Electricity';

    SELECT COUNT(*) INTO existing_prod_seed FROM expense WHERE description LIKE '[PROD-SEED]%';
    IF existing_prod_seed >= 300 THEN
        RAISE NOTICE 'Prod seed already present (% rows). Skipping duplicate insert.', existing_prod_seed;
        RETURN;
    END IF;

    sub_ids := ARRAY[sub_breakfast, sub_lunch, sub_dinner, sub_snacks, sub_cab, sub_biz_travel, sub_stationery, sub_electricity];
    sub_descs := ARRAY[
        '[PROD-SEED] Breakfast coffee & dosa #',
        '[PROD-SEED] Team lunch meal #',
        '[PROD-SEED] Swiggy team dinner #',
        '[PROD-SEED] Snacks and tea #',
        '[PROD-SEED] Uber to airport #',
        '[PROD-SEED] Business travel flight #',
        '[PROD-SEED] Office stationery #',
        '[PROD-SEED] Electricity bill #'
    ];

    INSERT INTO expense (owner_id, description, amount, currency, spent_on, category_id, set_by, rule_id, approved, created_at)
    SELECT
        COALESCE((SELECT u.id FROM users u WHERE u.assigned_category_id = (SELECT c.parent_id FROM category c WHERE c.id = sub_ids[1 + (gs % 8)]) ORDER BY u.id LIMIT 1), admin_user_id),
        sub_descs[1 + (gs % 8)] || gs,
        ROUND((150.00 + ((gs * 47) % 1850) + ((gs % 100) / 100.0))::NUMERIC, 2),
        'INR',
        (CURRENT_DATE - ((gs % 90))::INT),
        sub_ids[1 + (gs % 8)],
        'RULE',
        (SELECT r.id FROM rule r WHERE r.category_id = sub_ids[1 + (gs % 8)] ORDER BY r.id LIMIT 1),
        TRUE,
        NOW()
    FROM generate_series(1, 300) AS gs;

    RAISE NOTICE 'Inserted 300 deployed demo seed expense records.';
END $$;
