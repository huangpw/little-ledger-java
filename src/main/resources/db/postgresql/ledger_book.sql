-- 原业务表+账本+成员；需先安装base_sys_user表。
BEGIN;
SET search_path=public;
CREATE OR REPLACE FUNCTION public.fn_family_first_guardian()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
DECLARE kind TEXT;
BEGIN
 SELECT book_type INTO kind FROM ledger_book WHERE id=NEW.ledger_id FOR UPDATE;
 IF kind IS DISTINCT FROM 'family' THEN RAISE EXCEPTION '成员只能关联家庭账本'; END IF;
 IF NOT EXISTS(SELECT 1 FROM ledger_family_member WHERE ledger_id=NEW.ledger_id) THEN
  NEW.is_guardian:=true; NEW.role:='owner'; NEW.status:='active'; NEW.approval_status:='approved';
  NEW.approved_by:=NEW.user_id; NEW.approved_at:=now();
  UPDATE ledger_book SET owner_id=NEW.user_id,owner_type='ADMIN' WHERE id=NEW.ledger_id;
 ELSE
  NEW.is_guardian:=false; NEW.approval_status:='pending'; NEW.approved_by:=NULL; NEW.approved_at:=NULL;
  IF NEW.role='owner' THEN NEW.role:='editor'; END IF;
 END IF;
 RETURN NEW;
END $function$;

CREATE OR REPLACE FUNCTION public.fn_ledger_validate_scope()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
DECLARE kind TEXT; owner_source BIGINT; owner_domain TEXT; ref_book BIGINT;
BEGIN
 IF NEW.ledger_id IS NULL OR NEW.ledger_id<=0 THEN
  IF TG_TABLE_NAME IN ('ledger_category','ledger_account_type') AND NEW.user_id=0 THEN RETURN NEW; END IF;
  RAISE EXCEPTION '业务数据必须指定有效账本ID';
 END IF;
 SELECT book_type,owner_id,owner_type INTO kind,owner_source,owner_domain FROM ledger_book WHERE id=NEW.ledger_id;
 IF kind IS NULL THEN RAISE EXCEPTION '账本不存在'; END IF;
 IF kind='personal' AND (NEW.user_id IS DISTINCT FROM owner_source OR NEW.user_type IS DISTINCT FROM owner_domain) THEN RAISE EXCEPTION '个人账本用户归属不匹配'; END IF;
 IF TG_TABLE_NAME='ledger_record' THEN
  SELECT ledger_id INTO ref_book FROM ledger_account WHERE id=NEW.account_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id THEN RAISE EXCEPTION '流水账户与账本不匹配'; END IF;
  SELECT ledger_id INTO ref_book FROM ledger_category WHERE id=NEW.category_id;
  IF ref_book IS DISTINCT FROM NEW.ledger_id AND ref_book IS DISTINCT FROM 0::BIGINT THEN RAISE EXCEPTION '流水分类与账本不匹配'; END IF;
 ELSIF TG_TABLE_NAME='ledger_transfer' THEN
  IF NEW.from_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.from_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转出账户与账本不匹配'; END IF;
  IF NEW.to_account_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM ledger_account WHERE id=NEW.to_account_id AND ledger_id=NEW.ledger_id) THEN RAISE EXCEPTION '转入账户与账本不匹配'; END IF;
 END IF;
 RETURN NEW;
END $function$;

CREATE OR REPLACE FUNCTION public.fn_set_updated_at()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$function$;





SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SET search_path=public;
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;


CREATE TABLE public.ledger_account (
    id bigint NOT NULL,
    user_id bigint,
    ledger_id bigint DEFAULT 0,
    account_type_id bigint,
    parent_type_id bigint,
    account_name character varying(64) NOT NULL,
    institution_name character varying(64) DEFAULT ''::character varying,
    subtitle character varying(100) DEFAULT ''::character varying,
    card_last_four character varying(8) DEFAULT ''::character varying,
    badge_text character varying(32) DEFAULT ''::character varying,
    status_hint character varying(64) DEFAULT ''::character varying,
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    initial_balance numeric(14,2) DEFAULT 0.00,
    current_balance numeric(14,2) DEFAULT 0.00,
    daily_profit numeric(14,2),
    include_in_net_worth boolean DEFAULT true,
    credit_limit numeric(14,2) DEFAULT 0.00,
    bill_day smallint,
    repay_day smallint,
    icon character varying(128) DEFAULT ''::character varying,
    theme_color character varying(32) DEFAULT '#006A42'::character varying,
    is_default boolean DEFAULT false,
    remark character varying(255) DEFAULT ''::character varying,
    sort_order integer DEFAULT 0,
    status smallint DEFAULT 1,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_account_bill_day CHECK (((bill_day IS NULL) OR ((bill_day >= 1) AND (bill_day <= 31)))),
    CONSTRAINT chk_account_credit_lim CHECK ((credit_limit >= (0)::numeric)),
    CONSTRAINT chk_account_repay_day CHECK (((repay_day IS NULL) OR ((repay_day >= 1) AND (repay_day <= 31)))),
    CONSTRAINT chk_account_status CHECK ((status = ANY (ARRAY[0, 1])))
);



COMMENT ON TABLE public.ledger_account IS '账户管理-用户资金账户表';



COMMENT ON COLUMN public.ledger_account.id IS '主键ID';



COMMENT ON COLUMN public.ledger_account.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_account.ledger_id IS '所属账本ID（0为全局账户）';



COMMENT ON COLUMN public.ledger_account.account_type_id IS '账户类型明细ID（关联 ledger_account_type.id）';



COMMENT ON COLUMN public.ledger_account.parent_type_id IS '账户一级大类ID（冗余字段，优化分组查询）';



COMMENT ON COLUMN public.ledger_account.account_name IS '账户名称';



COMMENT ON COLUMN public.ledger_account.institution_name IS '所属机构或银行名称';



COMMENT ON COLUMN public.ledger_account.subtitle IS '副标题/账户说明';



COMMENT ON COLUMN public.ledger_account.card_last_four IS '卡号或账号末四位';



COMMENT ON COLUMN public.ledger_account.badge_text IS '展示标签（如主薪资卡、常用）';



COMMENT ON COLUMN public.ledger_account.status_hint IS '余额下方辅助提示文案';



COMMENT ON COLUMN public.ledger_account.currency_code IS '币种代码（默认CNY）';



COMMENT ON COLUMN public.ledger_account.initial_balance IS '初始余额';



COMMENT ON COLUMN public.ledger_account.current_balance IS '当前余额（负债/已用额度可为负数）';



COMMENT ON COLUMN public.ledger_account.daily_profit IS '日收益（理财/货币基金类可选）';



COMMENT ON COLUMN public.ledger_account.include_in_net_worth IS '是否计入净资产总额';



COMMENT ON COLUMN public.ledger_account.credit_limit IS '信用总额度';



COMMENT ON COLUMN public.ledger_account.bill_day IS '每月账单日（1-31）';



COMMENT ON COLUMN public.ledger_account.repay_day IS '每月还款日（1-31）';



COMMENT ON COLUMN public.ledger_account.icon IS '自定义图标（空则继承类型图标）';



COMMENT ON COLUMN public.ledger_account.theme_color IS '账户主题色（HEX）';



COMMENT ON COLUMN public.ledger_account.is_default IS '是否为默认记账账户';



COMMENT ON COLUMN public.ledger_account.remark IS '备注信息';



COMMENT ON COLUMN public.ledger_account.sort_order IS '排序（升序）';



COMMENT ON COLUMN public.ledger_account.status IS '状态（1=启用，0=停用/归档）';



COMMENT ON COLUMN public.ledger_account.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_account.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_account.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_account.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_account.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_account ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_account_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_account_type (
    id bigint NOT NULL,
    parent_id bigint DEFAULT 0,
    ancestors character varying(500) DEFAULT '0'::character varying,
    level smallint DEFAULT 1,
    type_code character varying(64),
    type_name character varying(64) NOT NULL,
    subtitle character varying(100) DEFAULT ''::character varying,
    icon character varying(128) DEFAULT ''::character varying,
    icon_type character varying(16) DEFAULT 'font'::character varying,
    icon_color character varying(32) DEFAULT '#006A42'::character varying,
    icon_bg_color character varying(32) DEFAULT '#FFF1F2'::character varying,
    account_nature smallint DEFAULT 1,
    is_credit boolean DEFAULT false,
    need_card_no boolean DEFAULT false,
    default_include_net_worth boolean DEFAULT true,
    is_selectable boolean DEFAULT true,
    sort_order integer DEFAULT 0,
    is_system boolean DEFAULT true,
    status smallint DEFAULT 1,
    remark character varying(255) DEFAULT ''::character varying,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    is_pinned boolean DEFAULT false NOT NULL,
    user_id bigint DEFAULT 0 NOT NULL,
    ledger_id bigint DEFAULT 0,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_account_icon_type CHECK (((icon_type)::text = ANY (ARRAY[('font'::character varying)::text, ('svg'::character varying)::text, ('url'::character varying)::text]))),
    CONSTRAINT chk_account_type_level CHECK ((level >= 1)),
    CONSTRAINT chk_account_type_nature CHECK ((account_nature = ANY (ARRAY[1, 2, 3]))),
    CONSTRAINT chk_account_type_status CHECK ((status = ANY (ARRAY[0, 1])))
);



COMMENT ON TABLE public.ledger_account_type IS '账户管理-账户类型管理表（树形结构：大类/明细/子类）';



COMMENT ON COLUMN public.ledger_account_type.id IS '主键ID';



COMMENT ON COLUMN public.ledger_account_type.parent_id IS '父级ID（0为顶级大类）';



COMMENT ON COLUMN public.ledger_account_type.ancestors IS '祖级路径，逗号分隔（如 0,1）';



COMMENT ON COLUMN public.ledger_account_type.level IS '树层级（1=大类，2=明细类型，3=细分模板）';



COMMENT ON COLUMN public.ledger_account_type.type_code IS '类型唯一业务编码';



COMMENT ON COLUMN public.ledger_account_type.type_name IS '类型名称';



COMMENT ON COLUMN public.ledger_account_type.subtitle IS '分组副标题或提示文案';



COMMENT ON COLUMN public.ledger_account_type.icon IS '图标标识（字体码点/图标名/URL）';



COMMENT ON COLUMN public.ledger_account_type.icon_type IS '图标类型（font/svg/url）';



COMMENT ON COLUMN public.ledger_account_type.icon_color IS '图标默认前景色';



COMMENT ON COLUMN public.ledger_account_type.icon_bg_color IS '图标默认底色';



COMMENT ON COLUMN public.ledger_account_type.account_nature IS '账户性质（1=资产类，2=负债类，3=其他）';



COMMENT ON COLUMN public.ledger_account_type.is_credit IS '是否信用账户（控制额度/账单日/还款日表单）';



COMMENT ON COLUMN public.ledger_account_type.need_card_no IS '是否展示/建议填写卡号末四位';



COMMENT ON COLUMN public.ledger_account_type.default_include_net_worth IS '默认是否计入净资产总额';



COMMENT ON COLUMN public.ledger_account_type.is_selectable IS '新增账户时是否允许直接选择';



COMMENT ON COLUMN public.ledger_account_type.sort_order IS '同级展示顺序（升序）';



COMMENT ON COLUMN public.ledger_account_type.is_system IS '是否系统内置预设';



COMMENT ON COLUMN public.ledger_account_type.status IS '状态（1=启用，0=停用）';



COMMENT ON COLUMN public.ledger_account_type.remark IS '备注信息';



COMMENT ON COLUMN public.ledger_account_type.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_account_type.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_account_type.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_account_type.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_account_type.updated_at IS '最后更新时间';



COMMENT ON COLUMN public.ledger_account_type.is_pinned IS '是否系统置顶，同级内优先显示';



ALTER TABLE public.ledger_account_type ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_account_type_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_ai_prompt (
    id bigint NOT NULL,
    prompt_code character varying(64) NOT NULL,
    prompt_name character varying(64) NOT NULL,
    model_name character varying(64) DEFAULT ''::character varying,
    system_prompt text DEFAULT ''::text,
    user_prompt text DEFAULT ''::text NOT NULL,
    temperature numeric(3,2) DEFAULT 0.20,
    status smallint DEFAULT 1,
    remark character varying(255) DEFAULT ''::character varying,
    is_deleted boolean DEFAULT false,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ai_prompt_status CHECK ((status = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_ai_prompt_temp CHECK (((temperature >= (0)::numeric) AND (temperature <= (2)::numeric)))
);



COMMENT ON TABLE public.ledger_ai_prompt IS 'AI提示词管理表（简化版）';



COMMENT ON COLUMN public.ledger_ai_prompt.prompt_code IS '场景唯一编码（如 bill_ocr / wish_item_recognize）';



COMMENT ON COLUMN public.ledger_ai_prompt.prompt_name IS '提示词名称';



COMMENT ON COLUMN public.ledger_ai_prompt.model_name IS '指定模型名称（空则走默认）';



COMMENT ON COLUMN public.ledger_ai_prompt.system_prompt IS '系统提示词（System Prompt）';



COMMENT ON COLUMN public.ledger_ai_prompt.user_prompt IS '用户提示词模板（User Prompt）';



COMMENT ON COLUMN public.ledger_ai_prompt.temperature IS '模型温度参数（0.00~2.00）';



COMMENT ON COLUMN public.ledger_ai_prompt.status IS '状态（1=启用，0=停用）';



COMMENT ON COLUMN public.ledger_ai_prompt.remark IS '备注说明';



COMMENT ON COLUMN public.ledger_ai_prompt.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_ai_prompt.created_at IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_ai_prompt.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_ai_prompt ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_ai_prompt_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_book (
    id bigint NOT NULL,
    name character varying(64) NOT NULL,
    owner_id bigint NOT NULL,
    currency_code character varying(8) DEFAULT 'CNY'::character varying NOT NULL,
    timezone character varying(64) DEFAULT 'Asia/Shanghai'::character varying NOT NULL,
    status character varying(16) DEFAULT 'active'::character varying NOT NULL,
    revision bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    book_type character varying(16) DEFAULT 'family'::character varying NOT NULL,
    owner_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT ledger_book_book_type_check CHECK (((book_type)::text = ANY (ARRAY[('personal'::character varying)::text, ('family'::character varying)::text]))),
    CONSTRAINT ledger_book_status_check CHECK (((status)::text = ANY (ARRAY[('active'::character varying)::text, ('archived'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_book IS '家庭账本（个人账本沿用原业务表）';



COMMENT ON COLUMN public.ledger_book.owner_id IS '创建者用户ID，由owner_type标识登录域；家庭账本关联base_sys_user.id';



COMMENT ON COLUMN public.ledger_book.book_type IS '账本类型：personal个人，family家庭；由服务端解析，不信任客户端类型';



COMMENT ON COLUMN public.ledger_book.owner_type IS '创建者登录域：ADMIN系统用户、APP移动端用户';



ALTER TABLE public.ledger_book ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_book_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_family_member (
    id bigint NOT NULL,
    ledger_id bigint NOT NULL,
    role character varying(16) NOT NULL,
    status character varying(16) DEFAULT 'active'::character varying NOT NULL,
    joined_at timestamp with time zone DEFAULT now() NOT NULL,
    left_at timestamp with time zone,
    user_id bigint NOT NULL,
    approval_status character varying(16) DEFAULT 'pending'::character varying NOT NULL,
    is_guardian boolean DEFAULT false NOT NULL,
    approved_by bigint,
    approved_at timestamp with time zone,
    CONSTRAINT chk_family_guardian CHECK (((NOT is_guardian) OR (((role)::text = 'owner'::text) AND ((status)::text = 'active'::text) AND ((approval_status)::text = 'approved'::text)))),
    CONSTRAINT chk_family_member_approval CHECK (((approval_status)::text = ANY ((ARRAY['pending'::character varying, 'approved'::character varying, 'rejected'::character varying])::text[]))),
    CONSTRAINT ledger_book_member_role_check CHECK (((role)::text = ANY (ARRAY[('owner'::character varying)::text, ('admin'::character varying)::text, ('editor'::character varying)::text, ('viewer'::character varying)::text]))),
    CONSTRAINT ledger_book_member_status_check CHECK (((status)::text = ANY (ARRAY[('active'::character varying)::text, ('left'::character varying)::text, ('removed'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_family_member IS '家庭账本与系统用户的成员关系';



COMMENT ON COLUMN public.ledger_family_member.id IS '成员关系主键ID';



COMMENT ON COLUMN public.ledger_family_member.ledger_id IS '关联账本ID，引用ledger_book.id';



COMMENT ON COLUMN public.ledger_family_member.role IS '成员角色：owner创建者、admin管理员、editor记账成员、viewer只读成员';



COMMENT ON COLUMN public.ledger_family_member.status IS '成员状态：active有效、left已退出、removed已移除';



COMMENT ON COLUMN public.ledger_family_member.joined_at IS '加入账本时间';



COMMENT ON COLUMN public.ledger_family_member.left_at IS '退出或移除时间';



COMMENT ON COLUMN public.ledger_family_member.user_id IS '关联系统用户ID，引用base_sys_user.id；仅历史无账号个人账本或APP个人账本可为空';



COMMENT ON COLUMN public.ledger_family_member.approval_status IS '审批状态：pending待审批、approved已通过、rejected已拒绝';



COMMENT ON COLUMN public.ledger_family_member.is_guardian IS '是否家长及审批人，首位关联家庭账本的成员自动成为家长';



COMMENT ON COLUMN public.ledger_family_member.approved_by IS '审批人系统用户ID';



COMMENT ON COLUMN public.ledger_family_member.approved_at IS '审批时间';



ALTER TABLE public.ledger_family_member ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_book_member_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_category (
    id bigint NOT NULL,
    user_id bigint DEFAULT 0,
    ledger_id bigint DEFAULT 0,
    parent_id bigint DEFAULT 0,
    ancestors character varying(500) DEFAULT '0'::character varying,
    level smallint DEFAULT 1,
    node_type smallint DEFAULT 3,
    direction smallint NOT NULL,
    category_code character varying(64) DEFAULT ''::character varying,
    category_name character varying(64) NOT NULL,
    badge_text character varying(32) DEFAULT ''::character varying NOT NULL,
    keywords character varying(255) DEFAULT ''::character varying,
    icon character varying(128) DEFAULT ''::character varying,
    icon_type character varying(16) DEFAULT 'font'::character varying,
    icon_color character varying(32) DEFAULT '#006A42'::character varying,
    icon_bg_color character varying(32) DEFAULT '#FFF1F2'::character varying,
    monthly_budget numeric(14,2),
    over_budget_alert boolean DEFAULT false,
    include_in_total boolean DEFAULT true,
    is_pinned boolean DEFAULT false,
    is_fixed boolean DEFAULT false,
    is_selectable boolean DEFAULT true,
    sort_order integer DEFAULT 0,
    is_system boolean DEFAULT true,
    status smallint DEFAULT 1,
    remark character varying(255) DEFAULT ''::character varying,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_category_budget CHECK (((monthly_budget IS NULL) OR (monthly_budget >= (0)::numeric))),
    CONSTRAINT chk_category_direction CHECK ((direction = ANY (ARRAY[1, 2]))),
    CONSTRAINT chk_category_icon_type CHECK (((icon_type)::text = ANY (ARRAY[('font'::character varying)::text, ('svg'::character varying)::text, ('url'::character varying)::text]))),
    CONSTRAINT chk_category_level CHECK ((level >= 1)),
    CONSTRAINT chk_category_node_type CHECK ((node_type = ANY (ARRAY[1, 2, 3]))),
    CONSTRAINT chk_category_status CHECK ((status = ANY (ARRAY[0, 1])))
);



COMMENT ON TABLE public.ledger_category IS '收支分类管理表（树形结构：目录[支出/收入]->大类->大类明细）';



COMMENT ON COLUMN public.ledger_category.id IS '主键ID';



COMMENT ON COLUMN public.ledger_category.user_id IS '所属用户ID（0为系统默认分类）';



COMMENT ON COLUMN public.ledger_category.ledger_id IS '所属账本ID（0为全局）';



COMMENT ON COLUMN public.ledger_category.parent_id IS '父节点ID（0为顶级目录）';



COMMENT ON COLUMN public.ledger_category.ancestors IS '祖级路径（如 0,1,101）';



COMMENT ON COLUMN public.ledger_category.level IS '树层级（1=目录，2=大类，3=明细）';



COMMENT ON COLUMN public.ledger_category.node_type IS '节点类型（1=目录，2=大类，3=明细）';



COMMENT ON COLUMN public.ledger_category.direction IS '收支方向（1=支出，2=收入）';



COMMENT ON COLUMN public.ledger_category.category_code IS '分类唯一业务编码（预设分类用）';



COMMENT ON COLUMN public.ledger_category.category_name IS '分类名称';



COMMENT ON COLUMN public.ledger_category.badge_text IS '分类标签（如核心主业、固定账单）';



COMMENT ON COLUMN public.ledger_category.keywords IS '智能记账匹配关键字（逗号分隔）';



COMMENT ON COLUMN public.ledger_category.icon IS '图标标识';



COMMENT ON COLUMN public.ledger_category.icon_type IS '图标类型（font/svg/url）';



COMMENT ON COLUMN public.ledger_category.icon_color IS '图标颜色（HEX）';



COMMENT ON COLUMN public.ledger_category.icon_bg_color IS '图标底色（HEX）';



COMMENT ON COLUMN public.ledger_category.monthly_budget IS '每月预算限额（仅支出类有效）';



COMMENT ON COLUMN public.ledger_category.over_budget_alert IS '是否开启超支提醒';



COMMENT ON COLUMN public.ledger_category.include_in_total IS '是否计入月度总支出/总收入';



COMMENT ON COLUMN public.ledger_category.is_pinned IS '是否在快捷记账中置顶';



COMMENT ON COLUMN public.ledger_category.is_fixed IS '是否标记为固定支出/固定收入';



COMMENT ON COLUMN public.ledger_category.is_selectable IS '记账时是否允许选中';



COMMENT ON COLUMN public.ledger_category.sort_order IS '排序序号（支持拖拽排序，升序）';



COMMENT ON COLUMN public.ledger_category.is_system IS '是否系统预设';



COMMENT ON COLUMN public.ledger_category.status IS '状态（1=启用，0=停用）';



COMMENT ON COLUMN public.ledger_category.remark IS '备注信息';



COMMENT ON COLUMN public.ledger_category.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_category.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_category.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_category.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_category.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_category ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_category_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_icon (
    id bigint NOT NULL,
    scene character varying(24) DEFAULT 'expense'::character varying,
    group_name character varying(32) DEFAULT '其他'::character varying NOT NULL,
    icon_name character varying(64) NOT NULL,
    icon_code character varying(128),
    icon_type character varying(16) DEFAULT 'font'::character varying,
    sort_order integer DEFAULT 0,
    status smallint DEFAULT 1,
    is_deleted boolean DEFAULT false,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_icon_scene CHECK (((scene)::text = ANY (ARRAY[('expense'::character varying)::text, ('income'::character varying)::text, ('account'::character varying)::text, ('common'::character varying)::text]))),
    CONSTRAINT chk_icon_status CHECK ((status = ANY (ARRAY[0, 1]))),
    CONSTRAINT chk_icon_type CHECK (((icon_type)::text = ANY (ARRAY[('font'::character varying)::text, ('svg'::character varying)::text, ('url'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_icon IS '图标管理表（简化版）';



COMMENT ON COLUMN public.ledger_icon.id IS '主键ID';



COMMENT ON COLUMN public.ledger_icon.scene IS '适用场景（expense/income/account/common）';



COMMENT ON COLUMN public.ledger_icon.group_name IS '筛选分组标签（如：工作、投资、餐饮、其他）';



COMMENT ON COLUMN public.ledger_icon.icon_name IS '图标名称';



COMMENT ON COLUMN public.ledger_icon.icon_code IS '图标标识（图标名/字体码点/URL）';



COMMENT ON COLUMN public.ledger_icon.icon_type IS '图标类型（font/svg/url）';



COMMENT ON COLUMN public.ledger_icon.sort_order IS '排序（升序）';



COMMENT ON COLUMN public.ledger_icon.status IS '状态（1=启用，0=停用）';



COMMENT ON COLUMN public.ledger_icon.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_icon.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_icon.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_icon ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_icon_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_message (
    id bigint NOT NULL,
    msg_type character varying(32) NOT NULL,
    title character varying(100) NOT NULL,
    content character varying(500) NOT NULL,
    icon character varying(128) DEFAULT ''::character varying,
    icon_color character varying(32) DEFAULT '#006A42'::character varying,
    icon_bg_color character varying(32) DEFAULT '#FFF1F2'::character varying,
    target_scope smallint DEFAULT 1,
    jump_type character varying(16) DEFAULT 'none'::character varying,
    jump_url character varying(255) DEFAULT ''::character varying,
    jump_params jsonb DEFAULT '{}'::jsonb,
    biz_id bigint,
    publish_status smallint DEFAULT 1,
    publish_time timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_msg_jump CHECK (((jump_type)::text = ANY (ARRAY[('none'::character varying)::text, ('page'::character varying)::text, ('tab'::character varying)::text, ('webview'::character varying)::text]))),
    CONSTRAINT chk_msg_scope CHECK ((target_scope = ANY (ARRAY[1, 2]))),
    CONSTRAINT chk_msg_status CHECK ((publish_status = ANY (ARRAY[0, 1, 2])))
);



COMMENT ON TABLE public.ledger_message IS '消息管理表（支持页面跳转与全员/定向发送）';



COMMENT ON COLUMN public.ledger_message.id IS '主键ID';



COMMENT ON COLUMN public.ledger_message.msg_type IS '消息类型（字典码：msg_type）';



COMMENT ON COLUMN public.ledger_message.title IS '消息标题';



COMMENT ON COLUMN public.ledger_message.content IS '消息正文';



COMMENT ON COLUMN public.ledger_message.icon IS '图标标识';



COMMENT ON COLUMN public.ledger_message.icon_color IS '图标前景色';



COMMENT ON COLUMN public.ledger_message.icon_bg_color IS '图标底色';



COMMENT ON COLUMN public.ledger_message.target_scope IS '发送范围（1=指定用户，2=全员广播）';



COMMENT ON COLUMN public.ledger_message.jump_type IS '跳转方式（none/page/tab/webview）';



COMMENT ON COLUMN public.ledger_message.jump_url IS '跳转目标页面路径或URL';



COMMENT ON COLUMN public.ledger_message.jump_params IS '跳转附带参数（JSONB）';



COMMENT ON COLUMN public.ledger_message.biz_id IS '关联业务主键ID（溯源用）';



COMMENT ON COLUMN public.ledger_message.publish_status IS '发布状态（0=草稿，1=已发布，2=已撤回）';



COMMENT ON COLUMN public.ledger_message.publish_time IS '发布时间';



COMMENT ON COLUMN public.ledger_message.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_message.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_message.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_message.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_message.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_message ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_message_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_message_user (
    id bigint NOT NULL,
    message_id bigint NOT NULL,
    user_id bigint NOT NULL,
    is_read boolean DEFAULT false NOT NULL,
    read_at timestamp with time zone,
    is_deleted boolean DEFAULT false,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP
);



COMMENT ON TABLE public.ledger_message_user IS '消息与用户阅读状态关联表';



COMMENT ON COLUMN public.ledger_message_user.id IS '主键ID';



COMMENT ON COLUMN public.ledger_message_user.message_id IS '消息ID';



COMMENT ON COLUMN public.ledger_message_user.user_id IS '用户ID';



COMMENT ON COLUMN public.ledger_message_user.is_read IS '是否已读';



COMMENT ON COLUMN public.ledger_message_user.read_at IS '已读时间';



COMMENT ON COLUMN public.ledger_message_user.is_deleted IS '用户单侧逻辑删除标记';



COMMENT ON COLUMN public.ledger_message_user.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_message_user.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_message_user ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_message_user_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_record (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    direction smallint NOT NULL,
    amount numeric(14,2) NOT NULL,
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    category_id bigint,
    parent_category_id bigint DEFAULT 0,
    account_id bigint NOT NULL,
    record_time timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    record_date date DEFAULT CURRENT_DATE,
    include_in_total boolean DEFAULT true,
    source_type character varying(16) DEFAULT 'manual'::character varying,
    balance_after numeric(14,2),
    remark character varying(255) DEFAULT ''::character varying,
    attachment_urls jsonb DEFAULT '[]'::jsonb,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_record_amount CHECK ((amount > (0)::numeric)),
    CONSTRAINT chk_record_dir CHECK ((direction = ANY (ARRAY[1, 2]))),
    CONSTRAINT chk_record_source CHECK (((source_type)::text = ANY (ARRAY[('manual'::character varying)::text, ('ai_ocr'::character varying)::text, ('shortcut'::character varying)::text, ('import'::character varying)::text, ('recurring'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_record IS '记账管理-收支记账流水表（支出/收入）';



COMMENT ON COLUMN public.ledger_record.id IS '主键ID';



COMMENT ON COLUMN public.ledger_record.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_record.ledger_id IS '所属账本ID（0为默认账本）';



COMMENT ON COLUMN public.ledger_record.direction IS '收支方向（1=支出，2=收入）';



COMMENT ON COLUMN public.ledger_record.amount IS '记账金额（恒为正数）';



COMMENT ON COLUMN public.ledger_record.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_record.category_id IS '收支分类明细ID';



COMMENT ON COLUMN public.ledger_record.parent_category_id IS '冗余分类大类ID';



COMMENT ON COLUMN public.ledger_record.account_id IS '支付/收款账户ID';



COMMENT ON COLUMN public.ledger_record.record_time IS '记账精确时间';



COMMENT ON COLUMN public.ledger_record.record_date IS '记账日期（按日/月统计用）';



COMMENT ON COLUMN public.ledger_record.include_in_total IS '是否计入月度总收支';



COMMENT ON COLUMN public.ledger_record.source_type IS '录入来源（manual/ai_ocr/shortcut/import/recurring）';



COMMENT ON COLUMN public.ledger_record.balance_after IS '记账后账户余额快照';



COMMENT ON COLUMN public.ledger_record.remark IS '备注信息';



COMMENT ON COLUMN public.ledger_record.attachment_urls IS '凭证图片附件URL列表（JSONB数组）';



COMMENT ON COLUMN public.ledger_record.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_record.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_record.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_record.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_record.updated_at IS '最后更新时间';



CREATE TABLE public.ledger_record_ai_log (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    image_url character varying(500) NOT NULL,
    direction smallint DEFAULT 1 NOT NULL,
    recognized_amount numeric(14,2),
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    recognized_category_name character varying(64) DEFAULT ''::character varying,
    matched_category_id bigint,
    recognized_account_name character varying(64) DEFAULT ''::character varying,
    matched_account_id bigint,
    recognized_date date,
    recognized_time timestamp with time zone,
    merchant_name character varying(100) DEFAULT ''::character varying,
    recognized_remark character varying(255) DEFAULT ''::character varying,
    confidence numeric(5,4),
    recognize_status smallint DEFAULT 0,
    model_name character varying(64) DEFAULT ''::character varying,
    raw_response jsonb DEFAULT '{}'::jsonb,
    error_msg character varying(500) DEFAULT ''::character varying,
    cost_ms integer,
    total_tokens integer,
    is_adopted boolean DEFAULT false,
    record_id bigint,
    is_deleted boolean DEFAULT false,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    include_in_total boolean,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_rec_ai_amount CHECK (((recognized_amount IS NULL) OR (recognized_amount >= (0)::numeric))),
    CONSTRAINT chk_rec_ai_conf CHECK (((confidence IS NULL) OR ((confidence >= (0)::numeric) AND (confidence <= (1)::numeric)))),
    CONSTRAINT chk_rec_ai_dir CHECK ((direction = ANY (ARRAY[1, 2]))),
    CONSTRAINT chk_rec_ai_status CHECK ((recognize_status = ANY (ARRAY[0, 1, 2])))
);



COMMENT ON TABLE public.ledger_record_ai_log IS '记账管理-AI识图记账记录表（单张小票/账单截图）';



COMMENT ON COLUMN public.ledger_record_ai_log.id IS '主键ID';



COMMENT ON COLUMN public.ledger_record_ai_log.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_record_ai_log.ledger_id IS '所属账本ID';



COMMENT ON COLUMN public.ledger_record_ai_log.image_url IS '上传的小票或账单图片URL';



COMMENT ON COLUMN public.ledger_record_ai_log.direction IS '识别出的收支方向（1=支出，2=收入）';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_amount IS '识别出的账单金额';



COMMENT ON COLUMN public.ledger_record_ai_log.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_category_name IS '识别出的分类名称';



COMMENT ON COLUMN public.ledger_record_ai_log.matched_category_id IS '自动匹配到的分类ID';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_account_name IS '识别出的支付方式/账户名';



COMMENT ON COLUMN public.ledger_record_ai_log.matched_account_id IS '自动匹配到的账户ID';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_date IS '识别出的账单日期';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_time IS '识别出的精确交易时间';



COMMENT ON COLUMN public.ledger_record_ai_log.merchant_name IS '识别出的商家名称';



COMMENT ON COLUMN public.ledger_record_ai_log.recognized_remark IS '识别出的备注摘要';



COMMENT ON COLUMN public.ledger_record_ai_log.confidence IS '识别置信度（0~1）';



COMMENT ON COLUMN public.ledger_record_ai_log.recognize_status IS '识别状态（0=识别中，1=成功，2=失败）';



COMMENT ON COLUMN public.ledger_record_ai_log.model_name IS '视觉模型名称';



COMMENT ON COLUMN public.ledger_record_ai_log.raw_response IS 'AI原始返回JSON';



COMMENT ON COLUMN public.ledger_record_ai_log.error_msg IS '失败错误信息';



COMMENT ON COLUMN public.ledger_record_ai_log.cost_ms IS '识别耗时（毫秒）';



COMMENT ON COLUMN public.ledger_record_ai_log.total_tokens IS '消耗总Token数';



COMMENT ON COLUMN public.ledger_record_ai_log.is_adopted IS '是否已保存为正式记账流水';



COMMENT ON COLUMN public.ledger_record_ai_log.record_id IS '关联的记账流水ID';



COMMENT ON COLUMN public.ledger_record_ai_log.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_record_ai_log.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_record_ai_log.updated_at IS '最后更新时间';



COMMENT ON COLUMN public.ledger_record_ai_log.include_in_total IS '是否计入月度总收支；NULL 表示沿用分类配置';



ALTER TABLE public.ledger_record_ai_log ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_record_ai_log_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



ALTER TABLE public.ledger_record ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_record_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_reminder (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    is_enabled boolean DEFAULT true,
    remind_time time without time zone DEFAULT '21:30:00'::time without time zone,
    timezone character varying(64) DEFAULT 'Asia/Shanghai'::character varying,
    repeat_mode character varying(16) DEFAULT 'daily'::character varying,
    repeat_days character varying(32) DEFAULT '1,2,3,4,5,6,7'::character varying,
    smart_skip_recorded boolean DEFAULT true,
    weekend_light_mode boolean DEFAULT true,
    weekend_remind_time time without time zone DEFAULT '22:00:00'::time without time zone,
    sound_code character varying(32) DEFAULT 'water_drop'::character varying,
    haptic_enabled boolean DEFAULT true,
    notify_title character varying(64) DEFAULT '今天有值得记录的美好生活吗?'::character varying,
    notify_content character varying(200) DEFAULT '轻触开启，用 10 秒记下今日的咖啡与微风。'::character varying,
    follow_sleep_focus boolean DEFAULT true,
    vacation_enabled boolean DEFAULT false,
    vacation_start_date date,
    vacation_end_date date,
    last_notified_date date,
    last_notified_at timestamp with time zone,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_reminder_repeat_mode CHECK (((repeat_mode)::text = ANY (ARRAY[('daily'::character varying)::text, ('workdays'::character varying)::text, ('weekends'::character varying)::text, ('custom'::character varying)::text]))),
    CONSTRAINT chk_reminder_sound_code CHECK (((sound_code)::text = ANY (ARRAY[('water_drop'::character varying)::text, ('spring_stone'::character varying)::text, ('forest_breeze'::character varying)::text, ('vibrate_only'::character varying)::text]))),
    CONSTRAINT chk_reminder_vacation CHECK (((vacation_start_date IS NULL) OR (vacation_end_date IS NULL) OR (vacation_end_date >= vacation_start_date)))
);



COMMENT ON TABLE public.ledger_reminder IS '记账提醒配置表';



COMMENT ON COLUMN public.ledger_reminder.id IS '主键ID';



COMMENT ON COLUMN public.ledger_reminder.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_reminder.ledger_id IS '所属账本ID（0为全局）';



COMMENT ON COLUMN public.ledger_reminder.is_enabled IS '每日记账提醒总开关';



COMMENT ON COLUMN public.ledger_reminder.remind_time IS '提醒时间（HH:MM:SS）';



COMMENT ON COLUMN public.ledger_reminder.timezone IS '用户时区';



COMMENT ON COLUMN public.ledger_reminder.repeat_mode IS '重复模式（daily/workdays/weekends/custom）';



COMMENT ON COLUMN public.ledger_reminder.repeat_days IS '生效星期列表（1=周一~7=周日，逗号分隔）';



COMMENT ON COLUMN public.ledger_reminder.smart_skip_recorded IS '智能防漏记检测（当日已记账则跳过推送）';



COMMENT ON COLUMN public.ledger_reminder.weekend_light_mode IS '周末轻量模式（周六日顺延至 weekend_remind_time）';



COMMENT ON COLUMN public.ledger_reminder.weekend_remind_time IS '周末轻量模式提醒时间（默认 22:00）';



COMMENT ON COLUMN public.ledger_reminder.sound_code IS '提示音编码（water_drop/spring_stone/forest_breeze/vibrate_only）';



COMMENT ON COLUMN public.ledger_reminder.haptic_enabled IS '轻柔触感震动反馈开关';



COMMENT ON COLUMN public.ledger_reminder.notify_title IS '通知标题';



COMMENT ON COLUMN public.ledger_reminder.notify_content IS '通知正文';



COMMENT ON COLUMN public.ledger_reminder.follow_sleep_focus IS '是否跟随系统睡眠/勿扰专注模式';



COMMENT ON COLUMN public.ledger_reminder.vacation_enabled IS '休假免打扰开关';



COMMENT ON COLUMN public.ledger_reminder.vacation_start_date IS '休假开始日期';



COMMENT ON COLUMN public.ledger_reminder.vacation_end_date IS '休假结束日期';



COMMENT ON COLUMN public.ledger_reminder.last_notified_date IS '最近已推送日期（防重）';



COMMENT ON COLUMN public.ledger_reminder.last_notified_at IS '最近已推送时间';



COMMENT ON COLUMN public.ledger_reminder.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_reminder.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_reminder.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_reminder.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_reminder.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_reminder ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_reminder_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_transfer (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    from_account_id bigint,
    to_account_id bigint,
    amount numeric(14,2),
    fee_amount numeric(14,2) DEFAULT 0.00,
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    from_balance_after numeric(14,2),
    to_balance_after numeric(14,2),
    transfer_time timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    transfer_date date DEFAULT CURRENT_DATE,
    source_type character varying(16) DEFAULT 'manual'::character varying,
    remark character varying(255) DEFAULT ''::character varying,
    attachment_urls jsonb DEFAULT '[]'::jsonb,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    transfer_type character varying(32) DEFAULT 'self_transfer'::character varying,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_transfer_accounts CHECK (((((transfer_type)::text = ANY (ARRAY[('self_transfer'::character varying)::text, ('credit_repay'::character varying)::text])) AND (from_account_id IS NOT NULL) AND (to_account_id IS NOT NULL)) OR (((transfer_type)::text = ANY (ARRAY[('transfer_in'::character varying)::text, ('borrow_in'::character varying)::text])) AND (to_account_id IS NOT NULL)) OR (((transfer_type)::text = ANY (ARRAY[('transfer_out'::character varying)::text, ('lend_out'::character varying)::text])) AND (from_account_id IS NOT NULL)))),
    CONSTRAINT chk_transfer_amount CHECK ((amount > (0)::numeric)),
    CONSTRAINT chk_transfer_diff CHECK (((from_account_id IS NULL) OR (to_account_id IS NULL) OR (from_account_id <> to_account_id))),
    CONSTRAINT chk_transfer_fee CHECK ((fee_amount >= (0)::numeric)),
    CONSTRAINT chk_transfer_source CHECK (((source_type)::text = ANY (ARRAY[('manual'::character varying)::text, ('ai_ocr'::character varying)::text, ('shortcut'::character varying)::text, ('import'::character varying)::text]))),
    CONSTRAINT chk_transfer_type CHECK (((transfer_type)::text = ANY (ARRAY[('self_transfer'::character varying)::text, ('credit_repay'::character varying)::text, ('transfer_in'::character varying)::text, ('transfer_out'::character varying)::text, ('borrow_in'::character varying)::text, ('lend_out'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_transfer IS '记账管理-账户互转记录表（不影响月度收支统计）';



COMMENT ON COLUMN public.ledger_transfer.id IS '主键ID';



COMMENT ON COLUMN public.ledger_transfer.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_transfer.ledger_id IS '所属账本ID';



COMMENT ON COLUMN public.ledger_transfer.from_account_id IS '转出账户ID';



COMMENT ON COLUMN public.ledger_transfer.to_account_id IS '转入账户ID';



COMMENT ON COLUMN public.ledger_transfer.amount IS '转账金额（正数）';



COMMENT ON COLUMN public.ledger_transfer.fee_amount IS '转账手续费（默认0）';



COMMENT ON COLUMN public.ledger_transfer.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_transfer.from_balance_after IS '转出后账户余额快照';



COMMENT ON COLUMN public.ledger_transfer.to_balance_after IS '转入后账户余额快照';



COMMENT ON COLUMN public.ledger_transfer.transfer_time IS '转账精确时间';



COMMENT ON COLUMN public.ledger_transfer.transfer_date IS '转账日期';



COMMENT ON COLUMN public.ledger_transfer.source_type IS '录入来源（manual/ai_ocr/shortcut/import）';



COMMENT ON COLUMN public.ledger_transfer.remark IS '备忘备注';



COMMENT ON COLUMN public.ledger_transfer.attachment_urls IS '凭证附件URL列表（JSONB数组）';



COMMENT ON COLUMN public.ledger_transfer.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_transfer.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_transfer.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_transfer.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_transfer.updated_at IS '最后更新时间';



COMMENT ON COLUMN public.ledger_transfer.transfer_type IS '转账类型：self_transfer=内部互转，credit_repay=信用卡还款，transfer_in=他人转入，transfer_out=转出给他人，borrow_in=借入资金，lend_out=借出资金';



ALTER TABLE public.ledger_transfer ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_transfer_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_wish (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    wish_name character varying(64) NOT NULL,
    product_url character varying(500) DEFAULT ''::character varying NOT NULL,
    cover_url character varying(500) DEFAULT ''::character varying NOT NULL,
    source_type character varying(16) DEFAULT 'manual'::character varying,
    category_code character varying(32) DEFAULT 'digital'::character varying,
    priority smallint DEFAULT 2,
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    target_amount numeric(14,2),
    initial_amount numeric(14,2) DEFAULT 0.00,
    saved_amount numeric(14,2) DEFAULT 0.00,
    plan_mode character varying(16) DEFAULT 'monthly'::character varying,
    monthly_save_amount numeric(14,2),
    target_date date,
    auto_transfer_surplus boolean DEFAULT false,
    is_pinned_home boolean DEFAULT false,
    declaration character varying(300) DEFAULT ''::character varying,
    status smallint DEFAULT 1,
    achieved_at timestamp with time zone,
    purchased_at timestamp with time zone,
    sort_order integer DEFAULT 0,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    is_priority boolean DEFAULT false NOT NULL,
    wish_tag character varying(64) DEFAULT ''::character varying NOT NULL,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_wish_init_amt CHECK ((initial_amount >= (0)::numeric)),
    CONSTRAINT chk_wish_monthly_amt CHECK (((monthly_save_amount IS NULL) OR (monthly_save_amount >= (0)::numeric))),
    CONSTRAINT chk_wish_plan_mode CHECK (((plan_mode)::text = ANY (ARRAY[('monthly'::character varying)::text, ('target_date'::character varying)::text]))),
    CONSTRAINT chk_wish_priority CHECK ((priority = ANY (ARRAY[1, 2, 3]))),
    CONSTRAINT chk_wish_saved_amt CHECK ((saved_amount >= (0)::numeric)),
    CONSTRAINT chk_wish_source CHECK (((source_type)::text = ANY (ARRAY[('manual'::character varying)::text, ('link_parse'::character varying)::text, ('ai_photo'::character varying)::text]))),
    CONSTRAINT chk_wish_status CHECK ((status = ANY (ARRAY[1, 2, 3, 4, 5, 6]))),
    CONSTRAINT chk_wish_target_amt CHECK ((target_amount > (0)::numeric))
);



COMMENT ON TABLE public.ledger_wish IS '心愿清单-心愿商品管理表';



COMMENT ON COLUMN public.ledger_wish.id IS '主键ID';



COMMENT ON COLUMN public.ledger_wish.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_wish.ledger_id IS '所属账本ID（0为全局）';



COMMENT ON COLUMN public.ledger_wish.wish_name IS '心愿商品名称';



COMMENT ON COLUMN public.ledger_wish.product_url IS '商品链接（智能识别用）';



COMMENT ON COLUMN public.ledger_wish.cover_url IS '心愿封面图片URL';



COMMENT ON COLUMN public.ledger_wish.source_type IS '添加来源（manual/link_parse/ai_photo）';



COMMENT ON COLUMN public.ledger_wish.category_code IS '心愿所属分类编码';



COMMENT ON COLUMN public.ledger_wish.priority IS '优先级别（1=高优先级，2=日常心愿，3=长远梦想）';



COMMENT ON COLUMN public.ledger_wish.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_wish.target_amount IS '目标总金额';



COMMENT ON COLUMN public.ledger_wish.initial_amount IS '初始启动资金';



COMMENT ON COLUMN public.ledger_wish.saved_amount IS '当前累计已存金额';



COMMENT ON COLUMN public.ledger_wish.plan_mode IS '储蓄测算模式（monthly/target_date）';



COMMENT ON COLUMN public.ledger_wish.monthly_save_amount IS '每月计划/推荐存入金额';



COMMENT ON COLUMN public.ledger_wish.target_date IS '目标达成日期';



COMMENT ON COLUMN public.ledger_wish.auto_transfer_surplus IS '消费结余是否自动转入心愿金库';



COMMENT ON COLUMN public.ledger_wish.is_pinned_home IS '是否在首页看板置顶展示';



COMMENT ON COLUMN public.ledger_wish.declaration IS '心愿达成宣言/备忘录';



COMMENT ON COLUMN public.ledger_wish.status IS '心愿状态（1=想要，2=对比中，3=进行中，4=已存满，5=已圆梦，6=已取消）';



COMMENT ON COLUMN public.ledger_wish.achieved_at IS '达标/圆梦时间';



COMMENT ON COLUMN public.ledger_wish.purchased_at IS '实际购买时间';



COMMENT ON COLUMN public.ledger_wish.sort_order IS '排序序号（升序）';



COMMENT ON COLUMN public.ledger_wish.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_wish.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_wish.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_wish.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_wish.updated_at IS '最后更新时间';



COMMENT ON COLUMN public.ledger_wish.is_priority IS '是否设为优先心愿';



CREATE TABLE public.ledger_wish_ai_record (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    image_urls jsonb DEFAULT '[]'::jsonb NOT NULL,
    image_count smallint DEFAULT 1 NOT NULL,
    recognized_name character varying(100) DEFAULT ''::character varying NOT NULL,
    recognized_amount numeric(14,2),
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    recognized_category character varying(32) DEFAULT ''::character varying,
    recognized_tags jsonb DEFAULT '[]'::jsonb,
    brand character varying(64) DEFAULT ''::character varying,
    model_spec character varying(128) DEFAULT ''::character varying,
    recognized_remark character varying(255) DEFAULT ''::character varying,
    confidence numeric(5,4),
    recognize_status smallint DEFAULT 0,
    model_name character varying(64) DEFAULT ''::character varying,
    raw_response jsonb DEFAULT '{}'::jsonb,
    error_msg character varying(500) DEFAULT ''::character varying,
    cost_ms integer,
    total_tokens integer,
    is_adopted boolean DEFAULT false,
    wish_id bigint,
    is_deleted boolean DEFAULT false,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_wish_ai_amount CHECK (((recognized_amount IS NULL) OR (recognized_amount >= (0)::numeric))),
    CONSTRAINT chk_wish_ai_conf CHECK (((confidence IS NULL) OR ((confidence >= (0)::numeric) AND (confidence <= (1)::numeric)))),
    CONSTRAINT chk_wish_ai_img_cnt CHECK ((image_count >= 1)),
    CONSTRAINT chk_wish_ai_status CHECK ((recognize_status = ANY (ARRAY[0, 1, 2])))
);



COMMENT ON TABLE public.ledger_wish_ai_record IS '心愿清单-AI识物记录表（支持单张/多张图片）';



COMMENT ON COLUMN public.ledger_wish_ai_record.id IS '主键ID';



COMMENT ON COLUMN public.ledger_wish_ai_record.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_wish_ai_record.ledger_id IS '所属账本ID';



COMMENT ON COLUMN public.ledger_wish_ai_record.image_urls IS '上传的物品图片URL列表（JSONB数组）';



COMMENT ON COLUMN public.ledger_wish_ai_record.image_count IS '上传图片张数';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognized_name IS '识别出的商品/心愿名称';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognized_amount IS '识别出的参考金额';



COMMENT ON COLUMN public.ledger_wish_ai_record.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognized_category IS '识别出的心愿分类编码';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognized_tags IS '识别出的心愿标签列表（JSONB数组，可多选）';



COMMENT ON COLUMN public.ledger_wish_ai_record.brand IS '识别出的品牌';



COMMENT ON COLUMN public.ledger_wish_ai_record.model_spec IS '识别出的型号或规格';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognized_remark IS '识别出的综合备注信息';



COMMENT ON COLUMN public.ledger_wish_ai_record.confidence IS '识别置信度（0~1）';



COMMENT ON COLUMN public.ledger_wish_ai_record.recognize_status IS '识别状态（0=识别中，1=成功，2=失败）';



COMMENT ON COLUMN public.ledger_wish_ai_record.model_name IS '使用的视觉模型名称';



COMMENT ON COLUMN public.ledger_wish_ai_record.raw_response IS 'AI原始返回JSON';



COMMENT ON COLUMN public.ledger_wish_ai_record.error_msg IS '识别失败错误信息';



COMMENT ON COLUMN public.ledger_wish_ai_record.cost_ms IS '识别耗时（毫秒）';



COMMENT ON COLUMN public.ledger_wish_ai_record.total_tokens IS '消耗总Token数';



COMMENT ON COLUMN public.ledger_wish_ai_record.is_adopted IS '是否已采纳添加到心愿清单';



COMMENT ON COLUMN public.ledger_wish_ai_record.wish_id IS '关联生成的心愿ID';



COMMENT ON COLUMN public.ledger_wish_ai_record.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_wish_ai_record.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_wish_ai_record.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_wish_ai_record ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_wish_ai_record_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



ALTER TABLE public.ledger_wish ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_wish_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_wish_link (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    wish_id bigint NOT NULL,
    platform_code character varying(32) DEFAULT 'other'::character varying NOT NULL,
    platform_name character varying(32) DEFAULT ''::character varying NOT NULL,
    product_url character varying(1000) NOT NULL,
    share_text character varying(500) DEFAULT ''::character varying NOT NULL,
    product_title character varying(200) DEFAULT ''::character varying NOT NULL,
    shop_name character varying(100) DEFAULT ''::character varying NOT NULL,
    spec_desc character varying(128) DEFAULT ''::character varying NOT NULL,
    currency_code character varying(8) DEFAULT 'CNY'::character varying NOT NULL,
    price numeric(14,2),
    original_price numeric(14,2),
    lowest_price numeric(14,2),
    price_updated_at timestamp with time zone,
    is_primary boolean DEFAULT false NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    status smallint DEFAULT 1 NOT NULL,
    remark character varying(255) DEFAULT ''::character varying NOT NULL,
    is_deleted boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ledger_id bigint DEFAULT 0,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_wish_link_lowest CHECK (((lowest_price IS NULL) OR (lowest_price >= (0)::numeric))),
    CONSTRAINT chk_wish_link_orig CHECK (((original_price IS NULL) OR (original_price >= (0)::numeric))),
    CONSTRAINT chk_wish_link_price CHECK (((price IS NULL) OR (price >= (0)::numeric))),
    CONSTRAINT chk_wish_link_status CHECK ((status = ANY (ARRAY[0, 1])))
);



COMMENT ON TABLE public.ledger_wish_link IS '心愿清单-多平台商品链接与比价表';



COMMENT ON COLUMN public.ledger_wish_link.id IS '主键ID';



COMMENT ON COLUMN public.ledger_wish_link.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_wish_link.wish_id IS '关联心愿商品ID';



COMMENT ON COLUMN public.ledger_wish_link.platform_code IS '电商平台编码（字典：ledger_shop_platform）';



COMMENT ON COLUMN public.ledger_wish_link.platform_name IS '平台展示名称';



COMMENT ON COLUMN public.ledger_wish_link.product_url IS '商品详情或分享链接';



COMMENT ON COLUMN public.ledger_wish_link.share_text IS '分享口令原文（如淘口令）';



COMMENT ON COLUMN public.ledger_wish_link.product_title IS '平台商品标题';



COMMENT ON COLUMN public.ledger_wish_link.shop_name IS '店铺名称';



COMMENT ON COLUMN public.ledger_wish_link.spec_desc IS '规格/型号描述';



COMMENT ON COLUMN public.ledger_wish_link.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_wish_link.price IS '当前/记录到手价';



COMMENT ON COLUMN public.ledger_wish_link.original_price IS '原价/划线价';



COMMENT ON COLUMN public.ledger_wish_link.lowest_price IS '历史最低价';



COMMENT ON COLUMN public.ledger_wish_link.price_updated_at IS '价格更新时间';



COMMENT ON COLUMN public.ledger_wish_link.is_primary IS '是否为主选购买渠道';



COMMENT ON COLUMN public.ledger_wish_link.sort_order IS '排序序号（升序）';



COMMENT ON COLUMN public.ledger_wish_link.status IS '状态（1=有效，0=已失效/下架）';



COMMENT ON COLUMN public.ledger_wish_link.remark IS '备注说明';



ALTER TABLE public.ledger_wish_link ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_wish_link_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



CREATE TABLE public.ledger_wish_vault (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    ledger_id bigint DEFAULT 0 NOT NULL,
    wish_id bigint NOT NULL,
    direction smallint DEFAULT 1 NOT NULL,
    amount numeric(14,2) NOT NULL,
    currency_code character varying(8) DEFAULT 'CNY'::character varying,
    from_account_id bigint,
    to_account_id bigint,
    saved_amount_after numeric(14,2),
    source_type character varying(16) DEFAULT 'manual'::character varying,
    enable_weekly_plan boolean DEFAULT false,
    biz_time timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    biz_date date DEFAULT CURRENT_DATE,
    note character varying(255) DEFAULT ''::character varying,
    is_deleted boolean DEFAULT false,
    created_by bigint,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    updated_by bigint,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP,
    user_type character varying(16) DEFAULT 'ADMIN'::character varying NOT NULL,
    CONSTRAINT chk_wish_vault_amount CHECK ((amount > (0)::numeric)),
    CONSTRAINT chk_wish_vault_dir CHECK ((direction = ANY (ARRAY[1, 2]))),
    CONSTRAINT chk_wish_vault_source CHECK (((source_type)::text = ANY (ARRAY[('manual'::character varying)::text, ('initial'::character varying)::text, ('auto_surplus'::character varying)::text, ('weekly_plan'::character varying)::text])))
);



COMMENT ON TABLE public.ledger_wish_vault IS '心愿清单-心愿金库资金记录表（存入/转出流水）';



COMMENT ON COLUMN public.ledger_wish_vault.id IS '主键ID';



COMMENT ON COLUMN public.ledger_wish_vault.user_id IS '所属用户ID';



COMMENT ON COLUMN public.ledger_wish_vault.ledger_id IS '所属账本ID（0为全局）';



COMMENT ON COLUMN public.ledger_wish_vault.wish_id IS '关联心愿商品ID';



COMMENT ON COLUMN public.ledger_wish_vault.direction IS '流向（1=存入，2=转出）';



COMMENT ON COLUMN public.ledger_wish_vault.amount IS '本次存入/转出金额（正数）';



COMMENT ON COLUMN public.ledger_wish_vault.currency_code IS '币种代码';



COMMENT ON COLUMN public.ledger_wish_vault.from_account_id IS '支出账户ID（关联 ledger_account.id）';



COMMENT ON COLUMN public.ledger_wish_vault.to_account_id IS '存入专户/接收账户ID（关联 ledger_account.id）';



COMMENT ON COLUMN public.ledger_wish_vault.saved_amount_after IS '操作后心愿累计已存金额快照';



COMMENT ON COLUMN public.ledger_wish_vault.source_type IS '资金来源（manual/initial/auto_surplus/weekly_plan）';



COMMENT ON COLUMN public.ledger_wish_vault.enable_weekly_plan IS '是否开启每周定存计划';



COMMENT ON COLUMN public.ledger_wish_vault.biz_time IS '业务发生精确时间';



COMMENT ON COLUMN public.ledger_wish_vault.biz_date IS '业务发生日期';



COMMENT ON COLUMN public.ledger_wish_vault.note IS '心愿存入便签';



COMMENT ON COLUMN public.ledger_wish_vault.is_deleted IS '逻辑删除标记';



COMMENT ON COLUMN public.ledger_wish_vault.created_by IS '创建人用户ID';



COMMENT ON COLUMN public.ledger_wish_vault.created_at IS '创建时间';



COMMENT ON COLUMN public.ledger_wish_vault.updated_by IS '最后更新人用户ID';



COMMENT ON COLUMN public.ledger_wish_vault.updated_at IS '最后更新时间';



ALTER TABLE public.ledger_wish_vault ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.ledger_wish_vault_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);



ALTER TABLE ONLY public.ledger_account
    ADD CONSTRAINT ledger_account_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_account_type
    ADD CONSTRAINT ledger_account_type_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_ai_prompt
    ADD CONSTRAINT ledger_ai_prompt_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_family_member
    ADD CONSTRAINT ledger_book_member_ledger_id_id_key UNIQUE (ledger_id, id);



ALTER TABLE ONLY public.ledger_family_member
    ADD CONSTRAINT ledger_book_member_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_book
    ADD CONSTRAINT ledger_book_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_category
    ADD CONSTRAINT ledger_category_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_icon
    ADD CONSTRAINT ledger_icon_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_message
    ADD CONSTRAINT ledger_message_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_message_user
    ADD CONSTRAINT ledger_message_user_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_record_ai_log
    ADD CONSTRAINT ledger_record_ai_log_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_record
    ADD CONSTRAINT ledger_record_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_reminder
    ADD CONSTRAINT ledger_reminder_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_transfer
    ADD CONSTRAINT ledger_transfer_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_wish_ai_record
    ADD CONSTRAINT ledger_wish_ai_record_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_wish_link
    ADD CONSTRAINT ledger_wish_link_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_wish
    ADD CONSTRAINT ledger_wish_pkey PRIMARY KEY (id);



ALTER TABLE ONLY public.ledger_wish_vault
    ADD CONSTRAINT ledger_wish_vault_pkey PRIMARY KEY (id);



CREATE INDEX idx_account_type_ancestors ON public.ledger_account_type USING btree (ancestors) WHERE (is_deleted = false);



CREATE INDEX idx_account_type_id ON public.ledger_account USING btree (account_type_id) WHERE (is_deleted = false);



CREATE INDEX idx_account_type_parent_sort ON public.ledger_account_type USING btree (parent_id, sort_order) WHERE (is_deleted = false);



CREATE INDEX idx_account_user_group ON public.ledger_account USING btree (user_id, ledger_id, parent_type_id, sort_order) WHERE (is_deleted = false);



CREATE INDEX idx_category_ancestors ON public.ledger_category USING btree (ancestors) WHERE (is_deleted = false);



CREATE INDEX idx_category_user_dir_parent ON public.ledger_category USING btree (user_id, ledger_id, direction, parent_id, sort_order) WHERE (is_deleted = false);



CREATE INDEX idx_family_member_sys_user ON public.ledger_family_member USING btree (user_id, status, ledger_id);



CREATE INDEX idx_ledger_account_book_scope ON public.ledger_account USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_account_type_book_scope ON public.ledger_account_type USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_category_book_scope ON public.ledger_category USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_icon_scene_group ON public.ledger_icon USING btree (scene, group_name, sort_order) WHERE ((is_deleted = false) AND (status = 1));



CREATE INDEX idx_ledger_record_ai_log_book_scope ON public.ledger_record_ai_log USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_record_book_scope ON public.ledger_record USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_reminder_book_scope ON public.ledger_reminder USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_transfer_book_scope ON public.ledger_transfer USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_wish_ai_record_book_scope ON public.ledger_wish_ai_record USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_wish_book_scope ON public.ledger_wish USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_wish_link_book_scope ON public.ledger_wish_link USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_ledger_wish_vault_book_scope ON public.ledger_wish_vault USING btree (ledger_id, user_id, user_type);



CREATE INDEX idx_message_publish_scope ON public.ledger_message USING btree (target_scope, publish_status, publish_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_message_type_time ON public.ledger_message USING btree (msg_type, publish_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_msg_user_read ON public.ledger_message_user USING btree (user_id, is_read, message_id DESC) WHERE (is_deleted = false);



CREATE INDEX idx_rec_ai_record_id ON public.ledger_record_ai_log USING btree (record_id) WHERE ((record_id IS NOT NULL) AND (is_deleted = false));



CREATE INDEX idx_rec_ai_user_time ON public.ledger_record_ai_log USING btree (user_id, created_at DESC) WHERE (is_deleted = false);



CREATE INDEX idx_record_account_time ON public.ledger_record USING btree (account_id, record_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_record_category_date ON public.ledger_record USING btree (user_id, category_id, record_date) WHERE (is_deleted = false);



CREATE INDEX idx_record_user_date ON public.ledger_record USING btree (user_id, ledger_id, record_date DESC, record_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_record_user_dir_date ON public.ledger_record USING btree (user_id, ledger_id, direction, record_date) WHERE (is_deleted = false);



CREATE INDEX idx_reminder_schedule_scan ON public.ledger_reminder USING btree (is_enabled, remind_time, weekend_remind_time) WHERE ((is_deleted = false) AND (is_enabled = true));



CREATE INDEX idx_transfer_from_acct ON public.ledger_transfer USING btree (from_account_id, transfer_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_transfer_to_acct ON public.ledger_transfer USING btree (to_account_id, transfer_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_transfer_user_date ON public.ledger_transfer USING btree (user_id, ledger_id, transfer_date DESC, transfer_time DESC) WHERE (is_deleted = false);



CREATE INDEX idx_transfer_user_type_date ON public.ledger_transfer USING btree (user_id, transfer_type, transfer_date DESC) WHERE (is_deleted = false);



CREATE INDEX idx_wish_ai_user_time ON public.ledger_wish_ai_record USING btree (user_id, created_at DESC) WHERE (is_deleted = false);



CREATE INDEX idx_wish_ai_wish_id ON public.ledger_wish_ai_record USING btree (wish_id) WHERE ((wish_id IS NOT NULL) AND (is_deleted = false));



CREATE INDEX idx_wish_auto_transfer ON public.ledger_wish USING btree (user_id, priority, id) WHERE ((is_deleted = false) AND (status = 1) AND (auto_transfer_surplus = true));



CREATE INDEX idx_wish_link_wish_sort ON public.ledger_wish_link USING btree (wish_id, is_primary DESC, sort_order, price) WHERE (is_deleted = false);



CREATE INDEX idx_wish_user_list ON public.ledger_wish USING btree (user_id, ledger_id, status, is_pinned_home DESC, priority, sort_order) WHERE (is_deleted = false);



CREATE INDEX idx_wish_vault_user_date ON public.ledger_wish_vault USING btree (user_id, biz_date DESC) WHERE (is_deleted = false);



CREATE INDEX idx_wish_vault_wish_time ON public.ledger_wish_vault USING btree (wish_id, biz_time DESC) WHERE (is_deleted = false);



CREATE UNIQUE INDEX uk_account_book_default ON public.ledger_account USING btree (ledger_id, user_id, user_type) WHERE (is_default AND (NOT is_deleted));



CREATE UNIQUE INDEX uk_account_type_code ON public.ledger_account_type USING btree (ledger_id, user_type, user_id, type_code) WHERE ((NOT is_deleted) AND ((type_code)::text <> ''::text));



CREATE UNIQUE INDEX uk_ai_prompt_code ON public.ledger_ai_prompt USING btree (prompt_code) WHERE (is_deleted = false);



CREATE UNIQUE INDEX uk_category_code ON public.ledger_category USING btree (ledger_id, user_type, user_id, category_code) WHERE ((NOT is_deleted) AND ((category_code)::text <> ''::text));



CREATE UNIQUE INDEX uk_ledger_icon_scene_code ON public.ledger_icon USING btree (scene, icon_code) WHERE (is_deleted = false);



CREATE UNIQUE INDEX uk_msg_user_unique ON public.ledger_message_user USING btree (message_id, user_id);



CREATE UNIQUE INDEX uk_reminder_user_ledger ON public.ledger_reminder USING btree (user_id, ledger_id) WHERE (is_deleted = false);



CREATE UNIQUE INDEX uk_wish_link_primary ON public.ledger_wish_link USING btree (wish_id) WHERE ((is_primary = true) AND (is_deleted = false));



CREATE UNIQUE INDEX uq_book_personal_owner ON public.ledger_book USING btree (owner_id, owner_type) WHERE ((book_type)::text = 'personal'::text);



CREATE UNIQUE INDEX uq_family_guardian ON public.ledger_family_member USING btree (ledger_id) WHERE is_guardian;



CREATE UNIQUE INDEX uq_family_member_book_user ON public.ledger_family_member USING btree (ledger_id, user_id) WHERE (user_id IS NOT NULL);



CREATE UNIQUE INDEX uq_family_owner ON public.ledger_family_member USING btree (ledger_id) WHERE (((role)::text = 'owner'::text) AND ((status)::text = 'active'::text));



CREATE TRIGGER trg_account_type_updated_at BEFORE UPDATE ON public.ledger_account_type FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_family_first_guardian BEFORE INSERT ON public.ledger_family_member FOR EACH ROW EXECUTE FUNCTION public.fn_family_first_guardian();



CREATE TRIGGER trg_ledger_account_updated_at BEFORE UPDATE ON public.ledger_account FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_ai_prompt_updated_at BEFORE UPDATE ON public.ledger_ai_prompt FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_category_updated_at BEFORE UPDATE ON public.ledger_category FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_icon_updated_at BEFORE UPDATE ON public.ledger_icon FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_message_updated_at BEFORE UPDATE ON public.ledger_message FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_message_user_updated_at BEFORE UPDATE ON public.ledger_message_user FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_record_ai_log_updated_at BEFORE UPDATE ON public.ledger_record_ai_log FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_record_updated_at BEFORE UPDATE ON public.ledger_record FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_reminder_updated_at BEFORE UPDATE ON public.ledger_reminder FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_transfer_updated_at BEFORE UPDATE ON public.ledger_transfer FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_wish_ai_record_updated_at BEFORE UPDATE ON public.ledger_wish_ai_record FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_wish_link_updated_at BEFORE UPDATE ON public.ledger_wish_link FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_wish_updated_at BEFORE UPDATE ON public.ledger_wish FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_ledger_wish_vault_updated_at BEFORE UPDATE ON public.ledger_wish_vault FOR EACH ROW EXECUTE FUNCTION public.fn_set_updated_at();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_account FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_account_type FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_category FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_record FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_record_ai_log FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_reminder FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_transfer FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_wish FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_wish_ai_record FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_wish_link FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



CREATE TRIGGER trg_unified_scope BEFORE INSERT OR UPDATE ON public.ledger_wish_vault FOR EACH ROW EXECUTE FUNCTION public.fn_ledger_validate_scope();



ALTER TABLE ONLY public.ledger_account
    ADD CONSTRAINT fk_account_parent_type FOREIGN KEY (parent_type_id) REFERENCES public.ledger_account_type(id);



ALTER TABLE ONLY public.ledger_account
    ADD CONSTRAINT fk_account_type_id FOREIGN KEY (account_type_id) REFERENCES public.ledger_account_type(id);



ALTER TABLE ONLY public.ledger_family_member
    ADD CONSTRAINT fk_family_member_sys_user FOREIGN KEY (user_id) REFERENCES public.base_sys_user(id);



ALTER TABLE ONLY public.ledger_message_user
    ADD CONSTRAINT fk_msg_user_message FOREIGN KEY (message_id) REFERENCES public.ledger_message(id);



ALTER TABLE ONLY public.ledger_record_ai_log
    ADD CONSTRAINT fk_rec_ai_account FOREIGN KEY (matched_account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_record_ai_log
    ADD CONSTRAINT fk_rec_ai_category FOREIGN KEY (matched_category_id) REFERENCES public.ledger_category(id);



ALTER TABLE ONLY public.ledger_record_ai_log
    ADD CONSTRAINT fk_rec_ai_record FOREIGN KEY (record_id) REFERENCES public.ledger_record(id);



ALTER TABLE ONLY public.ledger_record
    ADD CONSTRAINT fk_record_account FOREIGN KEY (account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_record
    ADD CONSTRAINT fk_record_category FOREIGN KEY (category_id) REFERENCES public.ledger_category(id);



ALTER TABLE ONLY public.ledger_transfer
    ADD CONSTRAINT fk_transfer_from_acct FOREIGN KEY (from_account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_transfer
    ADD CONSTRAINT fk_transfer_to_acct FOREIGN KEY (to_account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_account
    ADD CONSTRAINT fk_unified_account_book FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_record_ai_log
    ADD CONSTRAINT fk_unified_ai_book FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_record
    ADD CONSTRAINT fk_unified_record_book FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_transfer
    ADD CONSTRAINT fk_unified_transfer_book FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_wish
    ADD CONSTRAINT fk_unified_wish_book FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_wish_ai_record
    ADD CONSTRAINT fk_wish_ai_wish FOREIGN KEY (wish_id) REFERENCES public.ledger_wish(id);



ALTER TABLE ONLY public.ledger_wish_link
    ADD CONSTRAINT fk_wish_link_wish FOREIGN KEY (wish_id) REFERENCES public.ledger_wish(id);



ALTER TABLE ONLY public.ledger_wish_vault
    ADD CONSTRAINT fk_wish_vault_from_acct FOREIGN KEY (from_account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_wish_vault
    ADD CONSTRAINT fk_wish_vault_to_acct FOREIGN KEY (to_account_id) REFERENCES public.ledger_account(id);



ALTER TABLE ONLY public.ledger_wish_vault
    ADD CONSTRAINT fk_wish_vault_wish FOREIGN KEY (wish_id) REFERENCES public.ledger_wish(id);



ALTER TABLE ONLY public.ledger_family_member
    ADD CONSTRAINT ledger_book_member_ledger_id_fkey FOREIGN KEY (ledger_id) REFERENCES public.ledger_book(id);



ALTER TABLE ONLY public.ledger_family_member
    ADD CONSTRAINT ledger_family_member_approved_by_fkey FOREIGN KEY (approved_by) REFERENCES public.base_sys_user(id);




COMMIT;
