-- ============================================================
-- 系统角色表增加数据权限范围字段（幂等，PostgreSQL）
-- 1=全部数据，2=部门及子部门数据，3=本部门数据，4=本人数据，5=自定义部门数据
-- ============================================================
BEGIN;

ALTER TABLE public.base_sys_role
    ADD COLUMN IF NOT EXISTS data_scope SMALLINT NOT NULL DEFAULT 4;

COMMENT ON COLUMN public.base_sys_role.data_scope IS '数据权限范围（1=全部数据，2=部门及子部门数据，3=本部门数据，4=本人数据，5=自定义部门数据）';

ALTER TABLE public.base_sys_role DROP CONSTRAINT IF EXISTS chk_role_data_scope;
ALTER TABLE public.base_sys_role ADD CONSTRAINT chk_role_data_scope CHECK (data_scope IN (1, 2, 3, 4, 5));

-- 超级管理员固定为全部数据
UPDATE public.base_sys_role
SET data_scope = 1
WHERE id = 1 OR label = 'SUPER_ADMIN';

-- 已有自定义部门绑定的非超管角色自动归为 5（自定义部门数据）
UPDATE public.base_sys_role r
SET data_scope = 5
WHERE r.id <> 1
  AND r.label <> 'SUPER_ADMIN'
  AND r.data_scope = 4
  AND EXISTS (
      SELECT 1 FROM public.base_sys_role_department rd WHERE rd.role_id = r.id
  );

-- 追加字典：role_data_scope
INSERT INTO public.dict_type (name, key, create_time, update_time)
SELECT '角色数据权限', 'role_data_scope', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM public.dict_type dt WHERE dt.key = 'role_data_scope');

INSERT INTO public.dict_info (type_id, name, value, order_num, remark, parent_id, create_time, update_time)
SELECT dt.id, v.name, v.value, v.order_num, v.remark, NULL, NOW(), NOW()
FROM (
    VALUES
        ('role_data_scope', '全部数据', '1', 10, '可查看和操作全部数据'),
        ('role_data_scope', '部门及子部门数据', '2', 20, '可查看本部门及所有下级部门数据'),
        ('role_data_scope', '本部门数据', '3', 30, '仅可查看本部门数据'),
        ('role_data_scope', '本人数据', '4', 40, '仅可查看本人创建/归属数据'),
        ('role_data_scope', '自定义部门数据', '5', 50, '按角色勾选的指定部门控制数据范围')
) AS v(dict_key, name, value, order_num, remark)
JOIN public.dict_type dt ON dt.key = v.dict_key
WHERE NOT EXISTS (
    SELECT 1 FROM public.dict_info di WHERE di.type_id = dt.id AND di.value = v.value
);

COMMIT;
