-- Reference data. El Haouaria is the initial destination; the model is not limited to it.

INSERT INTO category (id, code, name_en, name_fr, name_ar, sort_order, active) VALUES
    ('11111111-0000-0000-0000-000000000001', 'boat-trips',     'Boat trips',        'Sorties en bateau', 'رحلات بحرية',   10, TRUE),
    ('11111111-0000-0000-0000-000000000002', 'water-activities','Water activities',  'Activités nautiques','أنشطة مائية',  20, TRUE),
    ('11111111-0000-0000-0000-000000000003', 'hiking',         'Hiking & nature',   'Randonnée & nature','المشي في الطبيعة', 30, TRUE),
    ('11111111-0000-0000-0000-000000000004', 'camping',        'Camping',           'Camping',           'التخييم',       40, TRUE),
    ('11111111-0000-0000-0000-000000000005', 'guided-tours',   'Guided tours',      'Visites guidées',   'جولات مرشدة',   50, TRUE),
    ('11111111-0000-0000-0000-000000000006', 'cultural',       'Cultural & culinary','Culture & cuisine','ثقافة وطبخ',    60, TRUE),
    ('11111111-0000-0000-0000-000000000007', 'workshops',      'Local workshops',   'Ateliers locaux',   'ورشات محلية',   70, TRUE),
    ('11111111-0000-0000-0000-000000000008', 'family',         'Family & groups',   'Famille & groupes', 'عائلي ومجموعات', 80, TRUE);

INSERT INTO destination (id, slug, name_en, name_fr, name_ar, summary_en, summary_fr, summary_ar, country_code, region, latitude, longitude, active) VALUES
    ('22222222-0000-0000-0000-000000000001', 'el-haouaria', 'El Haouaria', 'El Haouaria', 'الهوارية',
     'At the tip of Cap Bon, where Tunisia comes closest to Sicily: ancient seaside quarries, clear coves, and a long tradition of falconry.',
     'À la pointe du Cap Bon, là où la Tunisie est la plus proche de la Sicile : des carrières antiques au bord de l’eau, des criques claires et une longue tradition de fauconnerie.',
     'في أقصى الوطن القبلي، حيث تكون تونس أقرب ما يكون إلى صقلية: مقاطع حجارة أثرية على شاطئ البحر، وخلجان صافية، وتقاليد عريقة في تربية الصقور.',
     'TN', 'Nabeul', 37.048900, 11.017200, TRUE);
