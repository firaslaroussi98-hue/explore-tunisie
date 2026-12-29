-- Invented: 30 destinations and 5000 published activities all over Tunisia, to see the map, the search and the pages with many of them.
-- Only for a system without real data. The same every time; running it twice changes nothing.
BEGIN;
SELECT setseed(0.42);

CREATE TEMP TABLE place (n SERIAL, region TEXT, slug TEXT, fr TEXT, ar TEXT, governorate TEXT, latitude NUMERIC, longitude NUMERIC) ON COMMIT DROP;
INSERT INTO place (region, slug, fr, ar, governorate, latitude, longitude) VALUES
 ('tunis','sidi-bou-said','Sidi Bou Saïd','سيدي بوسعيد','Tunis',36.8702,10.3417), ('tunis','carthage','Carthage','قرطاج','Tunis',36.8529,10.3233),
 ('tunis','medina-tunis','Médina de Tunis','مدينة تونس','Tunis',36.7989,10.1710), ('tunis','boukornine','Bou Kornine','بوقرنين','Ben Arous',36.7000,10.3333),
 ('cap-bon','kelibia','Kélibia','قليبية','Nabeul',36.8475,11.0939), ('cap-bon','korbous','Korbous','قربص','Nabeul',36.8167,10.5667),
 ('cap-bon','hammamet','Hammamet','الحمامات','Nabeul',36.4000,10.6167), ('cap-bon','nabeul','Nabeul','نابل','Nabeul',36.4561,10.7376),
 ('nord-ouest','tabarka','Tabarka','طبرقة','Jendouba',36.9544,8.7580), ('nord-ouest','ain-draham','Aïn Draham','عين دراهم','Jendouba',36.7750,8.6875),
 ('nord-ouest','dougga','Dougga','دقة','Béja',36.4224,9.2203), ('nord-ouest','le-kef','Le Kef','الكاف','Le Kef',36.1742,8.7049),
 ('nord-ouest','bizerte','Bizerte','بنزرت','Bizerte',37.2744,9.8739), ('sahel','sousse','Sousse','سوسة','Sousse',35.8256,10.6370),
 ('sahel','monastir','Monastir','المنستير','Monastir',35.7780,10.8262), ('sahel','mahdia','Mahdia','المهدية','Mahdia',35.5047,11.0622),
 ('sahel','el-jem','El Jem','الجم','Mahdia',35.2964,10.7069), ('centre','kairouan','Kairouan','القيروان','Kairouan',35.6781,10.0963),
 ('centre','sbeitla','Sbeïtla','سبيطلة','Kasserine',35.2293,9.1294), ('centre','zaghouan','Zaghouan','زغوان','Zaghouan',36.4029,10.1429),
 ('centre','makthar','Makthar','مكثر','Siliana',35.8564,9.2006), ('djerba-sud-est','djerba','Djerba','جربة','Médenine',33.8076,10.8451),
 ('djerba-sud-est','matmata','Matmata','مطماطة','Gabès',33.5447,9.9713), ('djerba-sud-est','tataouine','Tataouine','تطاوين','Tataouine',32.9297,10.4518),
 ('djerba-sud-est','chenini','Chenini','شنني','Tataouine',32.9110,10.2618), ('djerba-sud-est','zarzis','Zarzis','جرجيس','Médenine',33.5040,11.1122),
 ('sud-ouest','tozeur','Tozeur','توزر','Tozeur',33.9197,8.1335), ('sud-ouest','nefta','Nefta','نفطة','Tozeur',33.8731,7.8776),
 ('sud-ouest','douz','Douz','دوز','Kébili',33.4663,9.0203), ('sud-ouest','chebika','Chebika','الشبيكة','Tozeur',34.3200,7.9370);

INSERT INTO destination (id, slug, name_fr, name_ar, name_en, summary_fr, summary_ar, summary_en, country_code, governorate, latitude, longitude, sort_order, valid_from, region_id)
SELECT md5('place' || p.slug)::uuid, p.slug, p.fr, p.ar, p.fr, 'Destination inventée pour les essais : ' || p.fr || '.', 'وجهة تجريبية: ' || p.ar || '.',
       'Invented for tests: ' || p.fr || '.', 'TN', p.governorate, p.latitude, p.longitude, 100 + p.n, '2026-01-01', r.id
  FROM place p JOIN region r ON r.slug = p.region
    ON CONFLICT DO NOTHING;

CREATE TEMP TABLE invented ON COMMIT DROP AS
SELECT i, md5('activity' || i)::uuid AS id, md5('revision' || i)::uuid AS revision, md5('provider' || i % 200)::uuid AS provider,
       c.id AS category, md5('place' || p.slug)::uuid AS destination, k.fr || ' à ' || p.fr || ' n° ' || i AS title_fr, k.ar || ' في ' || p.ar || ' ' || i AS title_ar,
       -- Every tenth gives no meeting point.
       CASE WHEN i % 10 > 0 THEN round((p.latitude + (random() - 0.5) * 0.3)::numeric, 6) END AS latitude,
       CASE WHEN i % 10 > 0 THEN round((p.longitude - random() * 0.25)::numeric, 6) END AS longitude,
       (20 + floor(random() * 180))::bigint * 1000 AS price, (60 + floor(random() * 6) * 60)::int AS minutes, now() - i * interval '1 minute' AS published
  FROM generate_series(1, 5000) i
  JOIN place p ON p.n = 1 + i % 30
  JOIN (VALUES (0, 'boat-trips', 'Balade en bateau', 'جولة بالقارب'), (1, 'water-activities', 'Kayak de mer', 'كاياك البحر'), (2, 'hiking', 'Randonnée', 'مشي في الطبيعة'),
               (3, 'camping', 'Nuit sous la tente', 'ليلة في خيمة'), (4, 'guided-tours', 'Visite guidée', 'زيارة مع دليل')) k (n, code, fr, ar) ON k.n = i % 5
  JOIN category c ON c.code = k.code;

INSERT INTO activity (id, provider_id, slug, title, summary, category_id, destination_id, status, duration_minutes, min_participants, max_participants, price_amount,
                      price_currency, latitude, longitude, created_at, updated_at, search_titles, search_text)
SELECT id, provider, 'load-' || id, title_fr, 'Inventée', category, destination, 'DRAFT', minutes, 1, 10, price, 'TND', latitude, longitude, published, published,
       title_fr || ' ' || title_ar, title_fr || ' ' || title_ar || ' Activité inventée pour les essais'
  FROM invented ON CONFLICT DO NOTHING;

INSERT INTO activity_revision (id, activity_id, status, content, created_at, decided_at)
SELECT revision, id, 'APPROVED', jsonb_build_object('categoryId', category, 'destinationId', destination, 'durationMinutes', minutes, 'minParticipants', 1,
         'maxParticipants', 10, 'priceAmount', price, 'latitude', latitude, 'longitude', longitude, 'cancellationPolicy', 'FLEXIBLE', 'languages', '["FR","AR"]'::jsonb,
         'tags', '[]'::jsonb, 'originalLanguage', 'FR', 'photos', '[]'::jsonb, 'texts', jsonb_build_object(
           'FR', jsonb_build_object('title', title_fr, 'summary', 'Inventée', 'description', 'Activité inventée pour les essais', 'meetingPoint', 'Le port'),
           'AR', jsonb_build_object('title', title_ar, 'summary', 'تجربة', 'description', 'نشاط تجريبي', 'meetingPoint', 'الميناء'))), published, published
  FROM invented ON CONFLICT DO NOTHING;

UPDATE activity a SET live_revision_id = i.revision, status = 'PUBLISHED', published_at = i.published FROM invented i WHERE a.id = i.id AND a.status = 'DRAFT';
INSERT INTO activity_language (activity_id, language) SELECT i.id, l FROM invented i CROSS JOIN (VALUES ('FR'), ('AR')) x (l) ON CONFLICT DO NOTHING;
-- Every twentieth is a trip with two nights, and half of their providers have a checked licence: the others must not be found.
UPDATE activity a SET nights = 2, duration_minutes = 3360 FROM invented i WHERE a.id = i.id AND i.i % 20 = 0;
UPDATE activity_revision r SET content = r.content || '{"durationMinutes": 3360, "trip": {"nights": 2, "meals": [["DINNER"], ["BREAKFAST", "DINNER"], ["BREAKFAST"]]}}'
  FROM invented i WHERE r.id = i.revision AND i.i % 20 = 0;
INSERT INTO provider_copy (provider_id, business_name, status, version, stays_allowed)
SELECT DISTINCT provider, 'Prestataire inventé', 'ACTIVE', 0, true FROM invented WHERE i % 40 = 0 ON CONFLICT DO NOTHING;
COMMIT;
ANALYZE;
