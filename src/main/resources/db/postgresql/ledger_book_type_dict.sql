-- 账本类型字典（ledger_book_type：个人账本 / 家庭账本）及系统预设个人账本索引放行
BEGIN;

SELECT setval(pg_get_serial_sequence('public.dict_type', 'id'), COALESCE((SELECT max(id) FROM public.dict_type), 1));
SELECT setval(pg_get_serial_sequence('public.dict_info', 'id'), COALESCE((SELECT max(id) FROM public.dict_info), 1));

INSERT INTO public.dict_type (create_time, update_time, name, key)
SELECT now(), now(), '账本类型', 'ledger_book_type'
WHERE NOT EXISTS (SELECT 1 FROM public.dict_type WHERE key = 'ledger_book_type');

WITH dt AS (SELECT id FROM public.dict_type WHERE key = 'ledger_book_type')
INSERT INTO public.dict_info (create_time, update_time, type_id, name, value, order_num, remark)
SELECT now(), now(), dt.id, v.name, v.value, v.order_num, v.remark
FROM dt
CROSS JOIN (VALUES
    ('个人账本', 'personal', 1, '个人独享记账账本'),
    ('家庭账本', 'family',   2, '家庭成员共享记账账本')
) AS v(name, value, order_num, remark)
WHERE NOT EXISTS (
    SELECT 1 FROM public.dict_info di WHERE di.type_id = dt.id AND di.value = v.value
);

DROP INDEX IF EXISTS public.uq_book_personal_owner;
CREATE UNIQUE INDEX uq_book_personal_owner
    ON public.ledger_book (owner_id, owner_type)
    WHERE book_type = 'personal' AND NOT is_system;

COMMIT;
