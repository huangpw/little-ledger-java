-- 将已存在的 80 张壁纸归类，不插入 space_info。
-- 文件清单来自移动端 wallpapers.uts，file_id 来自 space_wallpaper_init.sql。
-- 优先按 file_id 匹配，其次按原文件名，再按存储路径或 URL 的文件名匹配。
-- 缺失、重名且无法区分或多张壁纸匹配到同一行时，整批回滚。
BEGIN;

-- 分类添加和文件匹配期间避免并发写入，普通查询仍可继续。
LOCK TABLE public.space_type, public.space_info IN SHARE ROW EXCLUSIVE MODE;

CREATE TEMP TABLE wallpaper_catalog (
    type_code text NOT NULL,
    file_id text NOT NULL UNIQUE,
    file_name text PRIMARY KEY
) ON COMMIT DROP;

INSERT INTO wallpaper_catalog (type_code, file_id, file_name) VALUES
    ('wallpaper_digital', 'wp_2a8619376906cd2b780a', 'asset-3d35f9c5a7fa.jpg'),
    ('wallpaper_digital', 'wp_487b3fb8679323afe2d7', 'asset-33ff2146dc69.jpg'),
    ('wallpaper_digital', 'wp_7b1cc5fcf7bcdebf42f4', 'digital-keyboard.jpg'),
    ('wallpaper_digital', 'wp_82b1fec642093edf30c5', 'digital-mouse.jpg'),
    ('wallpaper_digital', 'wp_3079ea3aad443b4ad136', 'digital-laptop.jpg'),
    ('wallpaper_digital', 'wp_bb08aabb405eb7b86bf0', 'digital-tablet.jpg'),
    ('wallpaper_digital', 'wp_d18e834e13a11ab595bc', 'digital-phone.jpg'),
    ('wallpaper_digital', 'wp_383961a4f5a8d016cdda', 'digital-smartwatch.jpg'),
    ('wallpaper_digital', 'wp_b03b708c7fff05762bc2', 'digital-monitor.jpg'),
    ('wallpaper_digital', 'wp_11a7feed15c230bf1d5f', 'digital-drone.jpg'),
    ('wallpaper_lifestyle', 'wp_13e1c3b98e3c3a870130', 'asset-b4ddba2daa94.jpg'),
    ('wallpaper_lifestyle', 'wp_e78380a8e2a79693626b', 'asset-cf07d6f14fe0.jpg'),
    ('wallpaper_lifestyle', 'wp_d3b4d577eb9d4e0965a5', 'lifestyle-coffee.jpg'),
    ('wallpaper_lifestyle', 'wp_a2a8b952be80bd99862e', 'lifestyle-candle.jpg'),
    ('wallpaper_lifestyle', 'wp_960f1f274088235d88b9', 'lifestyle-watch.jpg'),
    ('wallpaper_lifestyle', 'wp_d54ec3dfdaff39c3d9cf', 'lifestyle-perfume.jpg'),
    ('wallpaper_lifestyle', 'wp_0e81543569b24b2c8fb3', 'lifestyle-tea.jpg'),
    ('wallpaper_lifestyle', 'wp_1cb4b459230b67cc67f1', 'lifestyle-vase.jpg'),
    ('wallpaper_lifestyle', 'wp_7205cb7873d22ae1c2f8', 'lifestyle-wallet.jpg'),
    ('wallpaper_lifestyle', 'wp_4551fdd27f89f2bb1d37', 'lifestyle-turntable.jpg'),
    ('wallpaper_travel', 'wp_3ac64bf0331df11ddf2a', 'asset-e848a3059e8c.jpg'),
    ('wallpaper_travel', 'wp_466d4e2bddb32230b1c7', 'asset-62a21dc0ab8b.jpg'),
    ('wallpaper_travel', 'wp_55038abdd2e77be73753', 'travel-sunset.jpg'),
    ('wallpaper_travel', 'wp_54d2be28e02d8ef96a8f', 'travel-alpine.jpg'),
    ('wallpaper_travel', 'wp_af333c5f445ef774ce66', 'travel-desert.jpg'),
    ('wallpaper_travel', 'wp_3c0e01aefe3f85ebc67c', 'travel-cabin.jpg'),
    ('wallpaper_travel', 'wp_515b4ed5628e943bd40a', 'travel-hike.jpg'),
    ('wallpaper_travel', 'wp_5d70e454950ad3ef12ee', 'travel-street.jpg'),
    ('wallpaper_travel', 'wp_4c026e7a89bbabaf8753', 'travel-coast.jpg'),
    ('wallpaper_travel', 'wp_4c59e313ca4a34ee969e', 'travel-train.jpg'),
    ('wallpaper_study', 'wp_476d1bd9bed3bce2a8d5', 'asset-515f054f73a4.jpg'),
    ('wallpaper_study', 'wp_1ed0a59b6548e23399aa', 'asset-e57fb064849f.jpg'),
    ('wallpaper_study', 'wp_057192ed66f5dd499d50', 'study-library.jpg'),
    ('wallpaper_study', 'wp_10b6b2565344eed44cd4', 'study-book.jpg'),
    ('wallpaper_study', 'wp_ae41103fcd9897a66ac5', 'study-notebook.jpg'),
    ('wallpaper_study', 'wp_9c9a80f85f68fc11c257', 'study-stationery.jpg'),
    ('wallpaper_study', 'wp_e2c8d133a200b2006471', 'study-desk.jpg'),
    ('wallpaper_study', 'wp_de184c5f5c57d5ef64bd', 'study-sketch.jpg'),
    ('wallpaper_study', 'wp_75a94025695e05a82cab', 'study-watercolor.jpg'),
    ('wallpaper_study', 'wp_7d8036404cd819ecdd70', 'study-music.jpg'),
    ('wallpaper_clothing', 'wp_5f5be8a1891ca98e8ff9', 'wallpaper-clothing-tshirt.jpg'),
    ('wallpaper_clothing', 'wp_dfe8062f14419c9037b2', 'wallpaper-clothing-denim.jpg'),
    ('wallpaper_clothing', 'wp_f75a463909e386452db0', 'clothing-shirt.jpg'),
    ('wallpaper_clothing', 'wp_4b565e0c70329390e513', 'clothing-knit.jpg'),
    ('wallpaper_clothing', 'wp_8543a752324022ef5121', 'clothing-jacket.jpg'),
    ('wallpaper_clothing', 'wp_a6cda4f521c83d17a4b5', 'clothing-blazer.jpg'),
    ('wallpaper_clothing', 'wp_e737ca7403c163b49cd8', 'clothing-dress.jpg'),
    ('wallpaper_clothing', 'wp_4a3dc4cf34210ab1956c', 'clothing-sneakers.jpg'),
    ('wallpaper_clothing', 'wp_0efe2a3191a4fc32ca6e', 'clothing-cap.jpg'),
    ('wallpaper_clothing', 'wp_12d55efeb80cdf33f2a3', 'clothing-scarf.jpg'),
    ('wallpaper_sports', 'wp_a8de45afd51dfb2870bd', 'wallpaper-sports-running-shoe.jpg'),
    ('wallpaper_sports', 'wp_b3a09fe95e90e996d7ec', 'wallpaper-sports-cycling.jpg'),
    ('wallpaper_sports', 'wp_8f6cee60c069f4fb9528', 'sports-basketball.jpg'),
    ('wallpaper_sports', 'wp_77d807d5bcc3cda77065', 'sports-football.jpg'),
    ('wallpaper_sports', 'wp_bad655b44627ae2dd97b', 'sports-tennis.jpg'),
    ('wallpaper_sports', 'wp_22645d428de226b5029e', 'sports-badminton.jpg'),
    ('wallpaper_sports', 'wp_2037eec51b60f295f8fd', 'sports-yoga.jpg'),
    ('wallpaper_sports', 'wp_48626f791fad4d0b726f', 'sports-dumbbells.jpg'),
    ('wallpaper_sports', 'wp_c44aac9a043dc573f011', 'sports-swimming.jpg'),
    ('wallpaper_sports', 'wp_deef5ab150fddf29c95f', 'sports-skateboard.jpg'),
    ('wallpaper_entertainment', 'wp_5cbd5b53c629f37ed239', 'wallpaper-entertainment-controller.jpg'),
    ('wallpaper_entertainment', 'wp_f33d593afbb90195ab26', 'wallpaper-entertainment-cinema.jpg'),
    ('wallpaper_entertainment', 'wp_29015db6ba6f629abd29', 'entertainment-boardgame.jpg'),
    ('wallpaper_entertainment', 'wp_95f504e074bf922223c4', 'entertainment-puzzle.jpg'),
    ('wallpaper_entertainment', 'wp_0e66bb6590f79af93ebe', 'entertainment-guitar.jpg'),
    ('wallpaper_entertainment', 'wp_917ddec2e22e2a26ab4b', 'entertainment-concert.jpg'),
    ('wallpaper_entertainment', 'wp_cd64d31937455eae8b42', 'entertainment-ferris-wheel.jpg'),
    ('wallpaper_entertainment', 'wp_c14e6427260bc2e78790', 'entertainment-microphone.jpg'),
    ('wallpaper_entertainment', 'wp_212c3df49f45db3687ea', 'entertainment-arcade.jpg'),
    ('wallpaper_entertainment', 'wp_86fe07e17b54753b8de4', 'entertainment-pool.jpg'),
    ('wallpaper_home', 'wp_097ff5ded8870d69c425', 'wallpaper-home-sofa.jpg'),
    ('wallpaper_home', 'wp_140d1515e9448417b4c2', 'wallpaper-home-lamp.jpg'),
    ('wallpaper_home', 'wp_1753eb140425958f5061', 'home-chair.jpg'),
    ('wallpaper_home', 'wp_00a8f2895b7425a3e898', 'home-dining.jpg'),
    ('wallpaper_home', 'wp_7b68ad65241c6ffed8d3', 'home-bedding.jpg'),
    ('wallpaper_home', 'wp_aaeb3080aece766e6b4c', 'home-rug.jpg'),
    ('wallpaper_home', 'wp_bad2501859b2b4368378', 'home-plant.jpg'),
    ('wallpaper_home', 'wp_fd4170f79ca1a19bdf75', 'home-balcony.jpg'),
    ('wallpaper_home', 'wp_b56d8c279460e22d3751', 'home-nightstand.jpg'),
    ('wallpaper_home', 'wp_e8ec4e63accd2175e25d', 'home-storage.jpg');

CREATE TEMP TABLE wallpaper_target_types (
    type_code text PRIMARY KEY,
    type_id bigint NOT NULL UNIQUE
) ON COMMIT DROP;

DO $$
DECLARE
    v_root_id public.space_type.id%TYPE;
    v_type_id public.space_type.id%TYPE;
    v_parent_id public.space_type.parent_id%TYPE;
    v_expected_parent_id public.space_type.parent_id%TYPE;
    v_type record;
BEGIN
    FOR v_type IN
        SELECT * FROM (VALUES
            ('wallpaper',               '壁纸灵感库', 100, true),
            ('wallpaper_digital',       '数码', 10, false),
            ('wallpaper_lifestyle',     '品质', 20, false),
            ('wallpaper_travel',        '旅行', 30, false),
            ('wallpaper_study',         '学习', 40, false),
            ('wallpaper_clothing',      '服饰', 50, false),
            ('wallpaper_sports',        '运动', 60, false),
            ('wallpaper_entertainment', '娱乐', 70, false),
            ('wallpaper_home',          '家居', 80, false)
        ) AS types(type_code, type_name, sort_order, is_root)
        ORDER BY is_root DESC, sort_order
    LOOP
        v_expected_parent_id := CASE WHEN v_type.is_root THEN NULL ELSE v_root_id::integer END;
        -- 子查询发现多条同编码或同级同名记录时会报错，避免任意选取。
        v_type_id := (
            SELECT id FROM public.space_type WHERE lower(code) = v_type.type_code
        );
        IF v_type_id IS NOT NULL THEN
            SELECT parent_id INTO v_parent_id FROM public.space_type WHERE id = v_type_id;
            IF NOT (v_type.is_root AND COALESCE(v_parent_id, 0) = 0)
                AND v_parent_id IS DISTINCT FROM v_expected_parent_id THEN
                RAISE EXCEPTION '分类 % (ID %) 的父分类不符合壁纸分类树', v_type.type_code, v_type_id;
            END IF;
        ELSE
            v_type_id := (
                SELECT id FROM public.space_type
                WHERE name = v_type.type_name
                  AND COALESCE(parent_id, 0) = COALESCE(v_expected_parent_id, 0)
            );
            IF v_type_id IS NULL THEN
                INSERT INTO public.space_type (create_time, update_time, name, code, parent_id, order_num)
                VALUES (now(), now(), v_type.type_name, v_type.type_code, v_expected_parent_id, v_type.sort_order)
                RETURNING id INTO v_type_id;
            ELSIF v_type.is_root THEN
                -- 壁纸查询接口以编码 wallpaper 为入口；沿用同名根分类时补齐空编码。
                UPDATE public.space_type
                SET code = v_type.type_code, update_time = now()
                WHERE id = v_type_id AND COALESCE(btrim(code), '') = '';
                IF NOT FOUND THEN
                    RAISE EXCEPTION '已有同名根分类（ID %），请确认其编码后再归类', v_type_id;
                END IF;
            END IF;
        END IF;

        IF v_type.is_root THEN
            v_root_id := v_type_id;
        ELSE
            INSERT INTO wallpaper_target_types (type_code, type_id) VALUES (v_type.type_code, v_type_id);
        END IF;
    END LOOP;
END;
$$;

CREATE TEMP TABLE wallpaper_matches ON COMMIT DROP AS
WITH candidates AS (
    SELECT c.file_name, c.type_code, i.id AS info_id,
           CASE WHEN i.file_id = c.file_id THEN 1 WHEN i.name = c.file_name THEN 2 ELSE 3 END AS priority
    FROM wallpaper_catalog c
    JOIN public.space_info i ON i.file_id = c.file_id
        OR i.name = c.file_name
        OR regexp_replace(replace(COALESCE(i.file_path, ''), chr(92), '/'), '^.*/', '') = c.file_name
        OR regexp_replace(regexp_replace(COALESCE(i.url, ''), '[?#].*$', ''), '^.*/', '') = c.file_name
), ranked AS (
    SELECT *, dense_rank() OVER (PARTITION BY file_name ORDER BY priority) AS match_rank
    FROM candidates
)
SELECT file_name, type_code, info_id FROM ranked WHERE match_rank = 1;

DO $$
DECLARE
    v_failures text;
BEGIN
    SELECT string_agg(format('%s（匹配 %s 条）', file_name, match_count), ', ' ORDER BY file_name)
    INTO v_failures
    FROM (
        SELECT c.file_name, count(m.info_id) AS match_count
        FROM wallpaper_catalog c LEFT JOIN wallpaper_matches m USING (file_name)
        GROUP BY c.file_name HAVING count(m.info_id) <> 1
    ) AS invalid;
    IF v_failures IS NOT NULL THEN
        RAISE EXCEPTION 'space_info 文件缺失或无法唯一匹配：%', v_failures;
    END IF;

    SELECT string_agg(format('ID %s：%s', info_id, file_names), '; ' ORDER BY info_id)
    INTO v_failures
    FROM (
        SELECT info_id, string_agg(file_name, ', ' ORDER BY file_name) AS file_names
        FROM wallpaper_matches GROUP BY info_id HAVING count(*) > 1
    ) AS reused;
    IF v_failures IS NOT NULL THEN
        RAISE EXCEPTION '多张壁纸匹配到同一条 space_info 记录：%', v_failures;
    END IF;
END;
$$;

UPDATE public.space_info i
SET classify_id = t.type_id::integer, update_time = now()
FROM wallpaper_matches m
JOIN wallpaper_target_types t USING (type_code)
WHERE i.id = m.info_id AND i.classify_id IS DISTINCT FROM t.type_id::integer;

SELECT t.name AS category, count(*) AS linked_count
FROM wallpaper_matches m
JOIN wallpaper_target_types dest USING (type_code)
JOIN public.space_type t ON t.id = dest.type_id
JOIN public.space_info i ON i.id = m.info_id AND i.classify_id = t.id
GROUP BY t.id, t.name, m.type_code
ORDER BY min(t.order_num), m.type_code;

COMMIT;
