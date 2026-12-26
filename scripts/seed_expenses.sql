-- Idempotent seed script generating 100,000 realistic expense records across the past 2 years
-- covering all 8 main categories and 26 sub-categories.
-- Each expense is assigned to the user assigned to that main category (fallback: admin/first user).
--
-- To remove old seed data first:
--   DELETE FROM expense WHERE description LIKE '[SEED]%';

DO $$
DECLARE
    admin_user_id BIGINT;
    existing_seed_count BIGINT;

    cat_food BIGINT; cat_travel BIGINT; cat_office BIGINT; cat_utilities BIGINT;
    cat_software BIGINT; cat_hardware BIGINT; cat_welfare BIGINT; cat_rent_maint BIGINT;

    u_food BIGINT; u_travel BIGINT; u_office BIGINT; u_utilities BIGINT;
    u_software BIGINT; u_hardware BIGINT; u_welfare BIGINT; u_rent_maint BIGINT;

    sub_ids BIGINT[];
    sub_owners BIGINT[];
    sub_descs TEXT[];
    sub_id BIGINT;
BEGIN
    SELECT id INTO admin_user_id FROM users WHERE role = 'ADMIN' ORDER BY id LIMIT 1;
    IF admin_user_id IS NULL THEN
        SELECT id INTO admin_user_id FROM users ORDER BY id LIMIT 1;
    END IF;
    IF admin_user_id IS NULL THEN
        RAISE EXCEPTION 'No user found in users table. Start the backend first.';
    END IF;

    -- Main categories
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Food', '#16A34A', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_food FROM category WHERE owner_id = admin_user_id AND name = 'Food';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Travel', '#2563EB', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_travel FROM category WHERE owner_id = admin_user_id AND name = 'Travel';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Office', '#D97706', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_office FROM category WHERE owner_id = admin_user_id AND name = 'Office';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Utilities', '#0891B2', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_utilities FROM category WHERE owner_id = admin_user_id AND name = 'Utilities';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Software & IT Subscriptions', '#7C3AED', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_software FROM category WHERE owner_id = admin_user_id AND name = 'Software & IT Subscriptions';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Hardware & IT Infrastructure', '#DB2777', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_hardware FROM category WHERE owner_id = admin_user_id AND name = 'Hardware & IT Infrastructure';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Employee Welfare', '#059669', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_welfare FROM category WHERE owner_id = admin_user_id AND name = 'Employee Welfare';

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Office Rent & Maintenance', '#EA580C', NULL) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO cat_rent_maint FROM category WHERE owner_id = admin_user_id AND name = 'Office Rent & Maintenance';

    -- Assigned category users (fallback to admin_user_id)
    SELECT id INTO u_food FROM users WHERE assigned_category_id = cat_food ORDER BY id LIMIT 1; u_food := COALESCE(u_food, admin_user_id);
    SELECT id INTO u_travel FROM users WHERE assigned_category_id = cat_travel ORDER BY id LIMIT 1; u_travel := COALESCE(u_travel, admin_user_id);
    SELECT id INTO u_office FROM users WHERE assigned_category_id = cat_office ORDER BY id LIMIT 1; u_office := COALESCE(u_office, admin_user_id);
    SELECT id INTO u_utilities FROM users WHERE assigned_category_id = cat_utilities ORDER BY id LIMIT 1; u_utilities := COALESCE(u_utilities, admin_user_id);
    SELECT id INTO u_software FROM users WHERE assigned_category_id = cat_software ORDER BY id LIMIT 1; u_software := COALESCE(u_software, admin_user_id);
    SELECT id INTO u_hardware FROM users WHERE assigned_category_id = cat_hardware ORDER BY id LIMIT 1; u_hardware := COALESCE(u_hardware, admin_user_id);
    SELECT id INTO u_welfare FROM users WHERE assigned_category_id = cat_welfare ORDER BY id LIMIT 1; u_welfare := COALESCE(u_welfare, admin_user_id);
    SELECT id INTO u_rent_maint FROM users WHERE assigned_category_id = cat_rent_maint ORDER BY id LIMIT 1; u_rent_maint := COALESCE(u_rent_maint, admin_user_id);

    SELECT COUNT(*) INTO existing_seed_count FROM expense WHERE description LIKE '[SEED]%';
    IF existing_seed_count >= 100000 THEN
        RAISE NOTICE 'Seed already present (% rows). Skipping duplicate insert.', existing_seed_count;
        RETURN;
    END IF;

    -- Helper block via temp arrays for all 26 sub-categories
    sub_ids := ARRAY[]::BIGINT[];
    sub_owners := ARRAY[]::BIGINT[];
    sub_descs := ARRAY[]::TEXT[];

    -- Food (4)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Breakfast', '#22C55E', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Breakfast';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_food); sub_descs := array_append(sub_descs, '[SEED] Breakfast dosa & coffee #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Dinner', '#15803D', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Dinner';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_food); sub_descs := array_append(sub_descs, '[SEED] Swiggy team dinner #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Lunch', '#4ADE80', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Lunch';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_food); sub_descs := array_append(sub_descs, '[SEED] Office lunch meal #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Snacks and Beverages', '#86EFAC', cat_food) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Snacks and Beverages';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_food); sub_descs := array_append(sub_descs, '[SEED] Snacks and beverages #');

    -- Travel (2)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Business Travel', '#1D4ED8', cat_travel) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Business Travel';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_travel); sub_descs := array_append(sub_descs, '[SEED] Business travel flight #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Cab', '#3B82F6', cat_travel) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Cab';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_travel); sub_descs := array_append(sub_descs, '[SEED] Uber cab ride #');

    -- Office (5)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Furniture', '#B45309', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Furniture';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_office); sub_descs := array_append(sub_descs, '[SEED] Office furniture chair #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Office Equipment', '#F59E0B', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Office Equipment';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_office); sub_descs := array_append(sub_descs, '[SEED] Office equipment purchase #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Pantry Supplies', '#FBBF24', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Pantry Supplies';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_office); sub_descs := array_append(sub_descs, '[SEED] Office pantry supplies #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Printing', '#D97706', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Printing';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_office); sub_descs := array_append(sub_descs, '[SEED] Printing brochures #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Stationery', '#92400E', cat_office) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Stationery';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_office); sub_descs := array_append(sub_descs, '[SEED] Stationery pens & paper #');

    -- Utilities (2)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Electricity', '#06B6D4', cat_utilities) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Electricity';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_utilities); sub_descs := array_append(sub_descs, '[SEED] Electricity bill #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Internet', '#0E7490', cat_utilities) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Internet';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_utilities); sub_descs := array_append(sub_descs, '[SEED] Internet broadband bill #');

    -- Software & IT Subscriptions (4)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'AI Tools', '#8B5CF6', cat_software) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'AI Tools';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_software); sub_descs := array_append(sub_descs, '[SEED] AI tools subscription #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Cloud Services', '#6D28D9', cat_software) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Cloud Services';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_software); sub_descs := array_append(sub_descs, '[SEED] Cloud services hosting #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Domain & Hosting', '#A78BFA', cat_software) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Domain & Hosting';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_software); sub_descs := array_append(sub_descs, '[SEED] Domain & hosting renewal #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Software Licenses', '#5B21B6', cat_software) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Software Licenses';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_software); sub_descs := array_append(sub_descs, '[SEED] Software license seat #');

    -- Hardware & IT Infrastructure (3)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Computer Accessories', '#EC4899', cat_hardware) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Computer Accessories';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_hardware); sub_descs := array_append(sub_descs, '[SEED] Computer accessories #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Laptops & Desktops', '#BE185D', cat_hardware) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Laptops & Desktops';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_hardware); sub_descs := array_append(sub_descs, '[SEED] Laptop workstation #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Repairs & Maintenance', '#F472B6', cat_hardware) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Repairs & Maintenance';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_hardware); sub_descs := array_append(sub_descs, '[SEED] IT repairs & maintenance #');

    -- Employee Welfare (1)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Salary', '#10B981', cat_welfare) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Salary';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_welfare); sub_descs := array_append(sub_descs, '[SEED] Employee salary payout #');

    -- Office Rent & Maintenance (5)
    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Cleaning', '#F97316', cat_rent_maint) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Cleaning';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_rent_maint); sub_descs := array_append(sub_descs, '[SEED] Office cleaning service #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Office Rent', '#C2410C', cat_rent_maint) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Office Rent';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_rent_maint); sub_descs := array_append(sub_descs, '[SEED] Monthly office rent #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Repairs', '#FB923C', cat_rent_maint) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Repairs';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_rent_maint); sub_descs := array_append(sub_descs, '[SEED] Facility repairs #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Security', '#9A3412', cat_rent_maint) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Security';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_rent_maint); sub_descs := array_append(sub_descs, '[SEED] Office security service #');

    INSERT INTO category (owner_id, name, color, parent_id) VALUES (admin_user_id, 'Water', '#FDBA74', cat_rent_maint) ON CONFLICT (owner_id, name) DO NOTHING;
    SELECT id INTO sub_id FROM category WHERE owner_id = admin_user_id AND name = 'Water';
    sub_ids := array_append(sub_ids, sub_id); sub_owners := array_append(sub_owners, u_rent_maint); sub_descs := array_append(sub_descs, '[SEED] Drinking water supply #');

    INSERT INTO expense (owner_id, description, amount, currency, spent_on, category_id, set_by, rule_id, approved, created_at)
    SELECT
        sub_owners[1 + (gs % 26)],
        sub_descs[1 + (gs % 26)] || gs,
        ROUND((500.00 + ((gs * 37) % 3080) + ((gs % 100) / 100.0))::NUMERIC, 2),
        'INR',
        (CURRENT_DATE - ((gs % 730))::INT),
        sub_ids[1 + (gs % 26)],
        'RULE',
        (SELECT r.id FROM rule r WHERE r.category_id = sub_ids[1 + (gs % 26)] ORDER BY r.id LIMIT 1),
        TRUE,
        NOW()
    FROM generate_series(1, 100000) AS gs;

    RAISE NOTICE 'Inserted 100,000 seed expense records across 8 main categories and 26 sub-categories.';
END $$;
