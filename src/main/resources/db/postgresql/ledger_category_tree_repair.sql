-- ============================================================
-- 收支分类表 ledger_category 树形数据诊断与安全修复脚本（PostgreSQL）
-- 说明：
--   1. 先排查各账本/用户的数据分布与异常节点（游离父节点、跨账本父节点、ancestors/level 错位）
--   2. 递归重算所有有效树的 ancestors 与 level，不删除任何已有 ID（避免外键冲突）
--   3. 对早期 LedgerBookAccessService#ensurePersonal 砸扁的个人账本叶子节点：
--      自动反查系统预设树并补齐缺失父节点、恢复 parent_id/ancestors/level/node_type
-- ============================================================

-- ==================== 第一步：诊断检查（可单独运行） ====================
-- 1.1 查看各账本/用户下的分类数量与层级分布
SELECT ledger_id, user_id, is_system,
       COUNT(*) AS total_cnt,
       COUNT(*) FILTER (WHERE parent_id = 0) AS root_cnt,
       COUNT(*) FILTER (WHERE parent_id > 0) AS child_cnt,
       MAX(level) AS max_level
FROM public.ledger_category
WHERE is_deleted = FALSE
GROUP BY ledger_id, user_id, is_system
ORDER BY ledger_id, user_id;

-- 1.2 检查游离/跨账本/跨用户父节点（正常应为 0 条）
SELECT c.id, c.ledger_id, c.user_id, c.category_name, c.parent_id,
       p.id AS parent_exists_id, p.ledger_id AS parent_ledger_id, p.user_id AS parent_user_id
FROM public.ledger_category c
LEFT JOIN public.ledger_category p
  ON p.id = c.parent_id AND p.is_deleted = FALSE
WHERE c.is_deleted = FALSE
  AND c.parent_id <> 0
  AND (p.id IS NULL OR p.ledger_id <> c.ledger_id OR p.user_id <> c.user_id);

-- ==================== 第二步：安全修复（幂等事务） ====================
BEGIN;

-- 2.1 确保 system_preset_id 字段存在，并为历史用户副本按 category_code 回填 system_preset_id
ALTER TABLE public.ledger_category ADD COLUMN IF NOT EXISTS system_preset_id BIGINT;

UPDATE public.ledger_category c
SET system_preset_id = tpl.id
FROM public.ledger_category tpl
WHERE c.is_deleted = FALSE
  AND c.is_system = FALSE
  AND c.ledger_id > 0
  AND c.system_preset_id IS NULL
  AND tpl.ledger_id = 0
  AND tpl.user_id = 0
  AND tpl.is_system = TRUE
  AND tpl.is_deleted = FALSE
  AND (
      (COALESCE(c.category_code, '') <> '' AND c.category_code = tpl.category_code)
      OR (COALESCE(c.category_code, '') = '' AND c.category_name = tpl.category_name AND c.direction = tpl.direction)
  );

-- 2.2 修正跨账本或指向已删除父节点的异常引用（先回退为顶级节点，下一步会按系统预设重挂）
UPDATE public.ledger_category c
SET parent_id = 0, ancestors = '0', level = 1
WHERE c.is_deleted = FALSE
  AND c.parent_id <> 0
  AND NOT EXISTS (
      SELECT 1 FROM public.ledger_category p
      WHERE p.id = c.parent_id
        AND p.is_deleted = FALSE
        AND p.ledger_id = c.ledger_id
        AND p.user_id = c.user_id
  );

-- 2.3 为被旧版 ensurePersonal 砸扁的个人账本补齐缺失的系统预设父级节点（level 1 -> 2）
DO $$
DECLARE
    b RECORD;
    tpl RECORD;
    v_parent_id BIGINT;
    v_parent_ancestors VARCHAR(500);
    v_parent_level INT;
BEGIN
    -- 找出存在“对应系统预设不是顶级节点，但本账本内 parent_id=0”的账本
    FOR b IN
        SELECT DISTINCT c.ledger_id, c.user_id, COALESCE(c.user_type, 'ADMIN') AS user_type
        FROM public.ledger_category c
        JOIN public.ledger_category tpl ON tpl.id = c.system_preset_id
        WHERE c.is_deleted = FALSE
          AND c.ledger_id > 0
          AND c.parent_id = 0
          AND tpl.parent_id > 0
    LOOP
        -- 按层级升序补齐该账本缺失的系统预设父节点（非叶子目录/大类）
        FOR tpl IN
            SELECT *
            FROM public.ledger_category
            WHERE ledger_id = 0 AND user_id = 0 AND is_system = TRUE AND is_deleted = FALSE
            ORDER BY level ASC, direction ASC, parent_id ASC, sort_order ASC, id ASC
        LOOP
            IF NOT EXISTS (
                SELECT 1 FROM public.ledger_category x
                WHERE x.ledger_id = b.ledger_id
                  AND x.user_id = b.user_id
                  AND x.is_deleted = FALSE
                  AND x.system_preset_id = tpl.id
            ) THEN
                v_parent_id := 0;
                v_parent_ancestors := '0';
                v_parent_level := 1;
                IF tpl.parent_id > 0 THEN
                    SELECT id, ancestors, level
                    INTO v_parent_id, v_parent_ancestors, v_parent_level
                    FROM public.ledger_category
                    WHERE ledger_id = b.ledger_id
                      AND user_id = b.user_id
                      AND is_deleted = FALSE
                      AND system_preset_id = tpl.parent_id
                    ORDER BY id ASC LIMIT 1;
                    IF v_parent_id IS NOT NULL THEN
                        v_parent_ancestors := v_parent_ancestors || ',' || v_parent_id;
                        v_parent_level := v_parent_level + 1;
                    ELSE
                        v_parent_id := 0;
                        v_parent_ancestors := '0';
                        v_parent_level := 1;
                    END IF;
                END IF;

                INSERT INTO public.ledger_category (
                    ledger_id, user_id, user_type, parent_id, ancestors, level, node_type, direction,
                    category_code, category_name, badge_text, keywords, icon, icon_type, icon_color, icon_bg_color,
                    monthly_budget, over_budget_alert, include_in_total, is_pinned, is_fixed, is_selectable,
                    sort_order, is_system, system_preset_id, status, remark, is_deleted, created_by, updated_by
                ) VALUES (
                    b.ledger_id, b.user_id, b.user_type, v_parent_id, v_parent_ancestors, v_parent_level,
                    tpl.node_type, tpl.direction, tpl.category_code, tpl.category_name, tpl.badge_text, tpl.keywords,
                    tpl.icon, tpl.icon_type, tpl.icon_color, tpl.icon_bg_color, tpl.monthly_budget,
                    tpl.over_budget_alert, tpl.include_in_total, tpl.is_pinned, tpl.is_fixed, tpl.is_selectable,
                    tpl.sort_order, FALSE, tpl.id, tpl.status, tpl.remark, FALSE, b.user_id, b.user_id
                );
            END IF;
        END LOOP;

        -- 将本账本中被砸扁的叶子节点重新挂回对应的本账本父节点，并恢复 node_type/sort_order/icon_type
        UPDATE public.ledger_category child
        SET parent_id = parent_copy.id,
            node_type = tpl.node_type,
            sort_order = CASE WHEN child.sort_order = 0 THEN tpl.sort_order ELSE child.sort_order END,
            icon_type = tpl.icon_type,
            icon_color = CASE WHEN child.icon_color = '#006C3E' THEN tpl.icon_color ELSE child.icon_color END,
            icon_bg_color = CASE WHEN child.icon_bg_color = '#E6F0EC' THEN tpl.icon_bg_color ELSE child.icon_bg_color END
        FROM public.ledger_category tpl
        JOIN public.ledger_category parent_copy
          ON parent_copy.ledger_id = b.ledger_id
         AND parent_copy.user_id = b.user_id
         AND parent_copy.is_deleted = FALSE
         AND parent_copy.system_preset_id = tpl.parent_id
        WHERE child.ledger_id = b.ledger_id
          AND child.user_id = b.user_id
          AND child.is_deleted = FALSE
          AND child.system_preset_id = tpl.id
          AND child.parent_id = 0
          AND tpl.parent_id > 0;
    END LOOP;
END $$;

-- 2.4 用递归 CTE 统一重算全表所有有效记录的 ancestors 与 level（消除任何层级/路径错乱）
WITH RECURSIVE tree AS (
    SELECT id, ledger_id, user_id, parent_id, '0'::varchar AS calc_ancestors, 1 AS calc_level
    FROM public.ledger_category
    WHERE is_deleted = FALSE AND parent_id = 0
    UNION ALL
    SELECT c.id, c.ledger_id, c.user_id, c.parent_id,
           (t.calc_ancestors || ',' || t.id)::varchar AS calc_ancestors,
           t.calc_level + 1 AS calc_level
    FROM public.ledger_category c
    JOIN tree t
      ON c.parent_id = t.id
     AND c.ledger_id = t.ledger_id
     AND c.user_id = t.user_id
    WHERE c.is_deleted = FALSE
      AND t.calc_level < 10
)
UPDATE public.ledger_category c
SET ancestors = t.calc_ancestors,
    level = t.calc_level
FROM tree t
WHERE c.id = t.id
  AND (c.ancestors IS DISTINCT FROM t.calc_ancestors OR c.level IS DISTINCT FROM t.calc_level);

COMMIT;
