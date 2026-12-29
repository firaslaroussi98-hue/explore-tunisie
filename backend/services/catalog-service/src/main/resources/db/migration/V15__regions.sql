-- The parts of the country (ADR-0029). Administrators manage them like destinations; travelers see one once it has a public activity.
CREATE TABLE region (
    id         UUID PRIMARY KEY,
    slug       VARCHAR(96)  NOT NULL UNIQUE,
    name_en    VARCHAR(255) NOT NULL,
    name_fr    VARCHAR(255) NOT NULL,
    name_ar    VARCHAR(255) NOT NULL,
    summary_en TEXT         NOT NULL,
    summary_fr TEXT         NOT NULL,
    summary_ar TEXT         NOT NULL,
    sort_order INTEGER      NOT NULL DEFAULT 0,
    valid_from DATE         NOT NULL,
    -- The first day on which it no longer counts.
    valid_to   DATE,
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT region_ends_after_start CHECK (valid_to >= valid_from)
);

CREATE TRIGGER region_history AFTER UPDATE OR DELETE ON region
    FOR EACH ROW EXECUTE FUNCTION keep_history('id');

INSERT INTO region (id, slug, name_fr, name_ar, name_en, summary_fr, summary_ar, summary_en, sort_order, valid_from)
SELECT id::uuid, slug, name_fr, name_ar, name_en, summary_fr, summary_ar, summary_en, sort_order, (now() AT TIME ZONE 'Africa/Tunis')::date
  FROM (VALUES
    ('33333333-0000-0000-0000-000000000001', 'tunis', 'Tunis et ses environs', 'تونس وضواحيها', 'Tunis and surroundings',
     'La médina de Tunis, les ruines de Carthage et les ruelles bleues et blanches de Sidi Bou Saïd.',
     'مدينة تونس العتيقة، وآثار قرطاج، وأزقة سيدي بوسعيد البيضاء والزرقاء.',
     'The medina of Tunis, the ruins of Carthage and the blue and white lanes of Sidi Bou Said.', 10),
    ('33333333-0000-0000-0000-000000000002', 'cap-bon', 'Cap Bon', 'الوطن القبلي', 'Cap Bon',
     'La presqu’île du nord-est : plages, falaises, vergers d’agrumes et ateliers de potiers.',
     'شبه الجزيرة في الشمال الشرقي: شواطئ وأجراف وبساتين قوارص وورشات خزف.',
     'The peninsula in the north-east: beaches, cliffs, citrus groves and potters’ workshops.', 20),
    ('33333333-0000-0000-0000-000000000003', 'nord-ouest', 'Nord-Ouest', 'الشمال الغربي', 'North-West',
     'Les forêts de chênes-lièges de Kroumirie, la côte de Tabarka et les sites romains de Dougga et Bulla Regia.',
     'غابات الفلين في خمير، وساحل طبرقة، والمواقع الرومانية في دقة وبلاريجيا.',
     'The cork oak forests of Kroumirie, the coast of Tabarka and the Roman sites of Dougga and Bulla Regia.', 30),
    ('33333333-0000-0000-0000-000000000004', 'sahel', 'Sahel', 'الساحل', 'Sahel',
     'La côte du centre-est : la médina de Sousse, le ribat de Monastir, le port de Mahdia et les oliveraies.',
     'ساحل الوسط الشرقي: مدينة سوسة العتيقة، ورباط المنستير، وميناء المهدية، وغابات الزيتون.',
     'The central east coast: the medina of Sousse, the ribat of Monastir, the port of Mahdia and olive groves.', 40),
    ('33333333-0000-0000-0000-000000000005', 'centre', 'Centre', 'الوسط', 'Centre',
     'Kairouan et sa Grande Mosquée, les ruines de Sbeïtla et les hautes steppes.',
     'القيروان وجامعها الكبير، وآثار سبيطلة، والسباسب العليا.',
     'Kairouan and its Great Mosque, the ruins of Sbeitla and the high steppes.', 50),
    ('33333333-0000-0000-0000-000000000006', 'djerba-sud-est', 'Djerba et le Sud-Est', 'جربة والجنوب الشرقي', 'Djerba and the South-East',
     'L’île de Djerba, les maisons creusées de Matmata et les villages berbères autour de Tataouine.',
     'جزيرة جربة، ومساكن مطماطة المحفورة، والقرى الأمازيغية حول تطاوين.',
     'The island of Djerba, the dug-out houses of Matmata and the Berber villages around Tataouine.', 60),
    ('33333333-0000-0000-0000-000000000007', 'sud-ouest', 'Sud-Ouest', 'الجنوب الغربي', 'South-West',
     'Les palmeraies de Tozeur, les oasis de montagne, le Chott el-Jérid et les dunes près de Douz.',
     'واحات توزر، والواحات الجبلية، وشط الجريد، والكثبان قرب دوز.',
     'The palm groves of Tozeur, the mountain oases, the Chott el-Jerid and the dunes near Douz.', 70)
  ) AS part (id, slug, name_fr, name_ar, name_en, summary_fr, summary_ar, summary_en, sort_order);

-- It held the governorate, as free text.
ALTER TABLE destination RENAME COLUMN region TO governorate;
ALTER TABLE destination ADD COLUMN region_id UUID REFERENCES region (id);
UPDATE destination SET region_id = '33333333-0000-0000-0000-000000000002' WHERE slug = 'el-haouaria';
CREATE INDEX idx_destination_region ON destination (region_id);
