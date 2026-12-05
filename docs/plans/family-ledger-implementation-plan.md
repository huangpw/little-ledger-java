# 家庭账本实施方案

编制日期：2026-12-05。适用项目：`little-ledger-java`、`little-ledger-vue`、`little-ledger-uni`。

本文是基于当前源码与本机数据库结构的实施设计，尚未创建家庭账本表、修改业务流程或执行迁移。目标是让已有个人账本与家庭账本共存，并使三端共享同一套身份、权限、账务与同步规则。

## 1. 先确定产品与工程边界

推荐的首个正式版本提供：

- 一个用户拥有个人账本，可以创建或加入多个家庭账本；每次明确选择一个当前账本。
- 家庭账本内有独立的成员、账户、收支分类、月预算、流水、转账、共同心愿和动态。
- 角色为创建者、管理员、记账成员、只读成员。角色作用域为一个账本。
- 默认共享整个家庭账本内的账单与账户余额；个人账本完全独立。
- 记录人、实际付款人、账户负责人分别保存。成员离开后历史记录不消失。
- 支持家庭公共账户，也支持个人为家庭垫付与报销。
- 家庭账本以服务端为准，首版联网写入；离线可查看已经授权的缓存和编辑本地草稿，联网后由用户确认提交。
- 默认人民币、时区 Asia/Shanghai；同一账本使用一种结算币种。历史个人多币种数据保留原币种且分币种统计，不能直接相加。
- 首版不增加逐条私密账、自动跨账本共享、AA 分摊、复杂审批或银行自动扣款。它们可以在明确账务语义后扩展。

**家庭账本独立记账**：加入家庭不意味着家庭成员可以访问你的个人流水、个人账户余额、个人照片、个人 AI 识别草稿。

“记账账户”是软件内的余额台账，不意味着系统拥有银行账户的支付或扣款权限。

## 2. 当前项目的实际基础

| 部分 | 当前情况 | 对家庭账本的影响 |
| --- | --- | --- |
| 数据库 | `ledger_account`、`ledger_record`、`ledger_transfer`、`ledger_category`、心愿和 AI 表已有 `ledger_id`，但没有账本主表和成员关系表 | 目前 `ledger_id` 没有成员权限与完整生命周期支撑 |
| 默认值 | 多张表默认 `ledger_id=0`；管理端账户页面新增又固定传 `ledgerId=1` | 0/1 不是可直接复用的全局账本身份，需要迁移映射 |
| 后端权限 | `DataScopeHelper` 基于用户和部门；记录服务按账户 `user_id` 找归属；转账要求两个账户归于同一用户 | 无法正确表达多人共同使用同一家庭账本 |
| 账户列表 | 正数账本查询包含 `ledger_id IN (0, 指定账本)` | 家庭账本不能沿用“全局个人账户自动混入”的逻辑 |
| 账户余额 | 新增、修改、删除流水会更新账户余额，已有事务、原子余额 SQL 和用户维度锁 | 可以复用计算逻辑，但需要改成账本权限及账户锁 |
| 首页 | `LedgerDashboardServiceImpl` 根据“游客”角色选择个人视图，其他角色走平台汇总 | 家庭角色不能复用此判断；需独立账本统计接口 |
| 注册 | 管理端自主注册创建 `base_sys_user`，随后复制个人分类和账户类型 | 可提取初始化服务；不能让家庭角色变成后台系统角色 |
| 另一套登录 | `/app/user/login` 使用 `user_info`；后台使用 `base_sys_user` | 数字相同的两个用户 ID 未必属于同一个人，跨端必须统一业务身份 |
| Vue | 已有记账 CRUD、权限按钮、用户 store；没有统一的当前账本 store | 页面适配成本低于重写，但所有入口必须带账本上下文 |
| 移动端 | `services/ledger.uts` 使用单一 `little-ledger.data.v1` 本地快照，以名称关联账户/分类；实际登录操作仍提示服务未接入 | 接入认证、服务端数据及按账本缓存是前置工作 |
| 移动公共设施 | `.cool` 已有请求、token、刷新能力，但当前业务页尚未接通，`config/index.ts` 的 host/baseUrl 为空 | 复用可用设施，按 UTS 编译目标确认类型兼容性，避免另造一套刷新流程 |
| 文件与 AI | 图片使用 COS URL；AI 草稿通过后端采纳为正式流水 | 业务接口授权之外，还需要文件访问授权，不能只隐藏图片列表 |

以上发现来自当前工作区，不代表三个项目已经处于相同版本或全部部署。

关键定位：

- Java：`core/security/DataScopeHelper.java`、`modules/ledger/service/impl/LedgerRecordServiceImpl.java`、`LedgerAccountServiceImpl.java`、`LedgerTransferServiceImpl.java`、`LedgerDashboardServiceImpl.java`、`LedgerUserInitServiceImpl.java`。
- Vue：`src/modules/ledger/service/index.ts`、`views/account/account.vue`、`views/record/record.vue`、`src/modules/home/views/home/index.vue`。
- Uni：`services/ledger.uts`、`services/screen.uts`、`config/index.ts`、`pkg/auth/*`、`.cool/service/index.ts`。

## 3. 总体架构

```mermaid
flowchart LR
    W[Vue 个人与家庭工作区] --> API[版本化账本业务 API]
    M[Uni 移动端] --> API
    API --> ID[统一业务身份]
    API --> ACL[账本成员与能力校验]
    ACL --> S[流水 / 账户 / 预算 / 心愿服务]
    S --> DB[(PostgreSQL)]
    S --> F[私有凭证文件]
    S --> O[事务消息与变更通知]
    P[平台运营后台] --> OPS[独立运营 API 与审计]
    OPS --> DB
```

采用现有 Spring Boot 单体、MyBatis-Flex、PostgreSQL，不需要先拆微服务。Vue 与 Uni 共用业务 API；平台运营 API 单独授权。

权威数据顺序：服务端事务结果 > 客户端已确认缓存 > 客户端待提交草稿。客户端余额与统计仅用于展示，不作为后端记账依据。

## 4. 统一身份：先解决“同一人”

新增 `ledger_user` 作为业务用户，不与登录凭据或后台部门混用。

新增 `ledger_user_identity` 映射：

- `ledger_user_id`：业务用户。
- `admin_user_id`：可空，外键到 `base_sys_user.id`。
- `app_user_id`：可空，外键到 `user_info.id`。
- `verified_at`、`created_at`。
- `CHECK (num_nonnulls(admin_user_id, app_user_id)=1)`；两类来源分别唯一。

同一业务用户允许关联多个已经验证的身份。服务端从登录 token 的实际来源解析业务用户，不能从请求体中的 `userId` 判定当前人。

推荐：保留已有 Web 登录入口；移动接通 APP 登录入口，通过“已验证的账号绑定”映射到同一个 `ledger_user`。现有 Web 自主注册账号依然可作为身份来源。必要时新增 APP 端账号密码登录适配器，复用密码验证服务，但签发的身份来源必须准确，不能将 `base_sys_user.id` 直接冒充 `user_info.id`。

只有双边登录确认或相应的已验证手机号证明才能绑定。禁止仅凭昵称、手机号字符串相同或两个数值 ID 相同自动合并。解绑时要保证业务用户仍有可用登录身份。

**旧数据迁移先核验身份来源**：现有 `user_id` 同时存在两种登录系统的语义风险。以注册链路、历史访问和可确认的数据来源建立映射；无法唯一确定的记录进入异常清单，暂不分配到任何家庭。不能采用“先查后台用户，查不到再查 APP 用户”的自动归属规则。

## 5. 数据模型与约束

所有 ID 使用 PostgreSQL BIGINT；对外以十进制字符串传输，避免 JavaScript/UTS 数值精度问题。金额 API 使用十进制定点字符串，例如 `"128.50"`，后端 `BigDecimal`、数据库 `NUMERIC(14,2)`。

### 5.1 新增核心表

| 表 | 关键字段 | 核心约束与用途 |
| --- | --- | --- |
| `ledger_user` | id、display_name、avatar_file_id、status、last_ledger_id、created_at | 统一业务用户；保留停用用户的历史引用 |
| `ledger_user_identity` | ledger_user_id、admin_user_id、app_user_id、verified_at | 验证登录身份到业务用户的唯一映射 |
| `ledger_book` | id、book_type(personal/family)、name、owner_user_id、currency_code、timezone、status(active/archived)、cover_file_id、version、created_at、updated_at | 全局唯一正数账本 ID；个人账本只允许所有者成员 |
| `ledger_book_member` | id、ledger_id、user_id、role(owner/admin/editor/viewer)、status(active/left/removed)、membership_version、joined_at、left_at、default_account_id、notify_enabled | UNIQUE(ledger_id,user_id)；保留离开成员；同一本至多一个 active owner |
| `ledger_book_invite` | id、ledger_id、token_hash、role、inviter_user_id、expires_at、status、accepted_by、accepted_at | 摘要唯一，首版单次使用；邀请不能授予 owner |
| `ledger_audit_log` | id、ledger_id、actor_user_id、actor_name_snapshot、action、entity_type、entity_id、before_json、after_json、request_id、created_at | 追加式业务审计；不存密码、原始邀请 token 或不必要的 AI 全文 |
| `ledger_write_request` | id、ledger_id、actor_user_id、operation、idempotency_key、request_hash、result_json、created_at | UNIQUE(ledger_id,actor_user_id,operation,idempotency_key)；解决重试重复入账 |

`ledger_book_member` 的唯一 active owner 部分索引只能保证“最多一个”。还需事务锁与延迟约束触发器保证“账本所有者对应一个 active owner，且至少一个”。创建、转让、归档在同一事务维护该不变量。

### 5.2 账务、预算与通知表

| 表 | 字段与规则 |
| --- | --- |
| `ledger_account_entry` | ledger_id、account_id、operation_id、entry_kind、signed_amount、balance_after、source_type、source_id、reversal_of、actor_user_id、created_at；账户余额变动分录，禁止直接修改或删除；冲正后写新分录 |
| `ledger_budget` | ledger_id、month、dimension(total/category)、category_id、amount、threshold_percent、version；总预算与分类预算分别使用部分唯一索引，避免 NULL 唯一性陷阱 |
| `ledger_book_revision` | ledger_id(PK)、revision；每个已提交业务变更的有序版本，用于三端失效缓存与后续增量同步 |
| `ledger_outbox` | event_id(UUID)、ledger_id、revision、event_type、payload、status、retry_count、available_at；和账务同事务写入，异步投递 |
| `ledger_notification` | ledger_id、recipient_user_id、event_id、type、title、content、read_at、created_at；UNIQUE(recipient_user_id,event_id) 防重复通知 |
| `ledger_file` | ledger_id、uploader_user_id、object_key、mime_type、size、status、created_at；文件对象归属及授权 |
| `ledger_file_link` | ledger_id、file_id、entity_type、entity_id；凭证与流水/心愿关联，允许校验草稿和正式记录的不同可见范围 |

通知首版可按当前消息中心样式展示，但不要把某家庭的账单动态写成全平台广播。可以复用消息模板，收件人和账本归属必须独立。

预算定义：当月 `record_date`、支出 `direction=1`、`include_in_total=true`、未删除流水计入实际支出；内部转账、报销偿还、余额调整不计入消费预算。退款在首版按收入展示，不默认冲减原月份预算；若后续支持退款关联，另定义按交易或原账单归集的统一规则。`amount=0` 表示零预算，不是无限额；未设置预算则无预算控制。

### 5.3 现有表改造清单

| 现有表 | 改造 |
| --- | --- |
| `ledger_account` | ledger_id 外键；user_id 统一为业务账户负责人，仅做归属展示，不授权；增加 usage(normal/member_advance)、version、archived_at；默认账户改为成员偏好 |
| `ledger_category` | family/personal 数据必须明确属于一个账本；系统模板独立标识；相同 code 可存在于不同账本；家人共用同一棵分类树 |
| `ledger_account_type` | 加 ledger_id/scope_type(template/book)；系统模板不直接作为家庭可编辑节点；复制树后重建父 ID |
| `ledger_record` | ledger_id 外键；新增 created_by_user_id、updated_by_user_id、payer_user_id、version、operation_id；user_id 转换为业务归属信息，不能作为家庭权限条件 |
| `ledger_transfer` | ledger_id 外键；新增业务操作者、version、operation_id；允许同一账本的不同负责人账户之间转账 |
| `ledger_record_ai_log` | ledger_id 外键、creator 业务身份、version；未采纳草稿仅创建者可编辑，采纳后的正式流水按账本权限展示 |
| `ledger_wish` / `ledger_wish_vault` | ledger_id 外键；心愿归账本，增加提出人/贡献人/操作者；金库与账户分录同事务 |
| `ledger_wish_ai_record` | 绑定账本及创建者；未经采纳草稿按本人授权 |
| `ledger_wish_link` | 新增 ledger_id；通过 (ledger_id,wish_id) 复合关系校验，不能只校验 user_id |
| `ledger_reminder` | 是成员个人提醒：UNIQUE(ledger_id,user_id)，离开家庭后停用；一个成员的“今天已记账”不能让全家提醒都跳过 |
| `space_info` | 公共素材库继续独立；私密记账凭证迁至 ledger_file，不能沿用“全部空间文件可见”的管理列表 |
| `ledger_icon` / `ledger_ai_prompt` / 字典 | 平台资源或系统模板，不因为属于某家庭而自动复制整库；家庭管理员不得编辑系统 AI 提示词或平台字典 |

统一保留原 `created_by/updated_by` 的旧登录来源审计含义；新增的 `created_by_user_id/updated_by_user_id` 专门指向业务用户，避免将历史操作者错误解释成另外一套用户。

`user_id` 现有值向业务用户转换使用新临时映射列、双读核验、切换后再换列，不可直接假定新旧 ID 相等。账本归属与操作者不一致是正常现象，例如妈妈在家庭账本记录爸爸支付的费用。

### 5.4 数据库层关键约束

- 新业务 ledger_id 必须 >0，并 FK 到 `ledger_book`。0 只允许在迁移前兼容数据和明确的系统模板范围。
- 主数据增加 `UNIQUE(ledger_id,id)`，子表使用复合外键：流水账户、分类、转账两端、金库账户、心愿链接均不能跨账本引用。
- 分类父子、账户类型父子都必须同范围；自关联父节点仍使用项目既有 0 根节点时，通过服务+触发器校验；迁移后也可将根改为 NULL 并建立复合自外键，不能仅建 FK 后继续写 0。
- 新流水金额 >0；分录金额允许正负但不得为 0；账户余额不能由表单直接改写。
- 每次写入 version 自增，`UPDATE ... WHERE id=? AND ledger_id=? AND version=?`，更新 0 行返回业务冲突，不静默覆盖。
- 家庭垫付账户 UNIQUE(ledger_id, user_id) WHERE usage='member_advance'，软停用不释放这一身份。
- 账本成员、邀请、默认账户、预算外键都检查相同 ledger_id；金额与账本币种一致。

### 5.5 共同心愿与家庭净资产

家庭心愿的提出人不等于唯一所有者。所有成员可查看共同心愿，记账成员可以从已获使用权限的家庭账户贡献，贡献记录保留操作者和资金来源。

将“为心愿预留资金”与“实际消费”区分：预留采用普通账户到专用心愿账户的内部转账，公共账户减少、心愿账户增加，家庭总资产不变，也不产生消费。购买时从心愿账户记支出，才进入消费与预算。取消心愿退回预留款同样是内部转账。

现有 `saved_amount`、`saved_amount_after` 可继续作为进度快照，但必须由贡献/转出记录计算，不能前端直接改数。若复用现有金库逻辑，需要移除“扣减真实账户余额、同时又将 saved_amount 当成独立资产重复统计”的风险；`saved_amount` 与专用心愿账户余额只能选一个作为净资产来源。

默认 editor 可新建心愿、编辑自己提出的名称/备注；目标金额、资金提取和归档交给 owner/admin。所有实际账户出入金仍使用同一套账务事务和分录。

建议索引：

```sql
-- 在字段、外键迁移完成后建立；这是索引设计示例，不是可直接运行的整库迁移。
CREATE UNIQUE INDEX uq_book_active_owner
ON ledger_book_member (ledger_id)
WHERE role = 'owner' AND status = 'active';

CREATE INDEX idx_book_member_user
ON ledger_book_member (user_id, status, ledger_id);

CREATE INDEX idx_record_book_date
ON ledger_record (ledger_id, record_date DESC, record_time DESC, id DESC)
WHERE is_deleted = FALSE;

CREATE INDEX idx_record_book_creator_date
ON ledger_record (ledger_id, created_by_user_id, record_date DESC, id DESC)
WHERE is_deleted = FALSE;

CREATE INDEX idx_record_book_payer_date
ON ledger_record (ledger_id, payer_user_id, record_date DESC, id DESC)
WHERE is_deleted = FALSE;

CREATE INDEX idx_account_entry_account
ON ledger_account_entry (ledger_id, account_id, id DESC);

CREATE UNIQUE INDEX uq_budget_total
ON ledger_budget (ledger_id, month)
WHERE dimension = 'total';

CREATE UNIQUE INDEX uq_budget_category
ON ledger_budget (ledger_id, month, category_id)
WHERE dimension = 'category';
```

## 6. 家庭角色与权限

这里的 owner/admin/editor/viewer 是账本角色，与系统“超级管理员/部门/游客角色”完全分开。

| 能力 | 创建者 owner | 管理员 admin | 记账成员 editor | 只读成员 viewer |
| --- | --- | --- | --- | --- |
| 查看账单、余额、预算、心愿 | 是 | 是 | 是 | 是 |
| 查看正式账单的凭证 | 是 | 是 | 是 | 是 |
| 新增流水、转账、自己的 AI 草稿 | 是 | 是 | 是 | 否 |
| 编辑/删除自己创建的正式流水 | 是 | 是 | 是 | 否 |
| 编辑/删除其他成员正式流水 | 是 | 是 | 否 | 否 |
| 编辑他人未采纳 AI 草稿 | 否 | 否 | 否 | 否 |
| 创建/归档账户、分类和预算 | 是 | 是 | 否 | 否 |
| 提出共同心愿、为其存入 | 是 | 是 | 是 | 否 |
| 修改自己提出的心愿文案 | 是 | 是 | 是 | 否 |
| 归档已发生贡献的共同心愿 | 是 | 是 | 否 | 否 |
| 邀请 editor/viewer、移除普通成员 | 是 | 是 | 否 | 否 |
| 任命/降级管理员、移除管理员 | 是 | 否 | 否 | 否 |
| 转让/归档/恢复家庭账本 | 是 | 否 | 否 | 否 |
| 导出家庭账本 | 是 | 是 | 默认否，可账本设置开放 | 默认否 |
| 退出家庭 | 先转让或归档 | 是 | 是 | 是 |

管理员不能修改创建者，不能提权为 owner。新加入者首版可看全部家庭历史账单；邀请确认页明确说明，加入后不额外提供按加入日期截断的伪隐私规则。

“归档账本”使全账本只读；管理员也不得继续改账。首版通过归档保留历史，不提供误触后立即物理删除全账本的接口。

### 6.1 服务层授权

新增 `BookAccessService`，返回 `BookAccessContext`：

```text
actorLedgerUserId, sourceIdentity, ledgerId, memberId,
role, membershipVersion, bookStatus, capabilities
```

统一方法：`requireRead`、`requireWrite`、`requireManage`、`requireOwner`、`requireRecordEdit`、`requireDraftOwner`。

必须遵守：

1. 先从当前登录身份解析业务用户，再查该账本有效成员。
2. 通过详情 ID 访问时，先读其 ledger_id，再执行成员校验；请求携带另一个 ledger_id 不能覆盖实体归属。
3. 写入时同时检查关联账户、分类、付款成员、心愿均属于当前账本。
4. editor 是否有权编辑，按 `created_by_user_id` 判断，不能按付款人或账户负责人判断。
5. 家庭权限禁止调用 `DataScopeHelper` 来扩大成员范围；部门权限只留给独立运营流程。
6. 不仅页面查询：批量删除、导出、统计、附件签名、AI 采纳、异步任务全部走相同策略。
7. 家庭成员角色变化不放进长期有效 token 作为最终权限，写请求在事务内重新核对；移除后新请求立即失败。
8. 普通业务入口只允许账本成员访问。平台管理员若有客服查看功能，需要单独权限、原因和审计；本次默认不给平台角色自动越过成员授权。

## 7. 三条核心业务流程

### 7.1 创建家庭与邀请加入

1. 用户完成登录及业务身份映射。
2. 创建家庭：生成 book、owner member、revision 初始行；从系统模板复制分类和账户类型并重建树。
3. 不复制创建者个人账户或历史流水，不凭空添加一笔家庭初始收入。
4. 管理员创建单次邀请：服务端使用加密安全随机数生成至少 128 位 token，仅保存其摘要，建议 7 天到期、随时撤销。
5. 通过链接/二维码/复制邀请文案分享；服务端不主动给通讯录联系人发消息。
6. 接收者未登录时先登录，保留邀请导航意图；确认页只展示家庭名、邀请者昵称和角色，不展示账单/余额。
7. 接收者点“加入”才触发接受接口。事务中锁定邀请、核对邀请者仍有邀请权限、角色合法、账本活跃、未过期、成员上限。
8. 同一 token 并发接受只成功一次；已是成员时返回已有成员结果，不重复建立关系；不同用户不能重用同一邀请。
9. 接受完成返回 capabilities 和 ledgerId，切换家庭账本、刷新成员列表。

首版不承诺所有社交平台都能唤醒 App。HTTPS 邀请页是兜底：Web 可加入；已配置的 Universal Links/App Links 可打开 App；微信小程序需要专用路径码。短数字码若增加，需要独立限速、短过期及尝试次数限制。

### 7.2 家庭共同记账

例：妈妈记录爸爸从家庭银行卡支付的 128.50 元买菜支出。

```json
POST /api/v1/ledgers/8001/records
Idempotency-Key: a UUID generated once for this submission
{
  "amount": "128.50",
  "direction": 1,
  "accountId": "9001",
  "categoryId": "9101",
  "payerUserId": "7002",
  "recordTime": "2026-12-05T18:30:00+08:00",
  "includeInTotal": true,
  "remark": "周末买菜",
  "attachmentFileIds": ["9201"]
}
```

记录人来自 token。默认付款人为自己；指定另一位有效成员属于“代记”，界面明确显示并审计。系统不信任客户端提供的 createdBy、userId、余额、账本所有者或权限。

事务顺序：

1. 锁定账本/成员读权限状态，校验账本允许写入。
2. 按唯一键占用幂等请求；相同 key+内容返回原结果，不同内容返回冲突。
3. 编辑时锁定原业务记录，校验 version 与编辑权限。
4. 按 account_id 升序锁定涉及账户，核对分类、成员和附件归属。
5. 计算余额差额并原子更新，写业务流水、账户分录、审计。
6. 最后锁定该账本 revision 行，递增 revision，写 outbox；此后不再拿其他业务锁。
7. 提交事务后发送更新通知。任一步失败，全部回滚。

所有账本写入、成员角色变化和批量操作都需遵守这套锁顺序。事件按可见范围投递：家庭正式流水事件可以给有效成员，私有 AI 草稿只给创建者；不能把 AI 原文或私人附件链接放进家庭广播载荷。

成员撤权写事务需要对应成员行排他锁，与写请求的成员读锁串行：撤权完成后新请求拒绝；已经先通过授权锁的请求会先完成，撤权接口之后才返回成功。

账户锁、成员锁、业务记录锁要在所有相关接口使用同一个排序规则；不要将现有 `lockOwner(userId)` 原封不动复用为家庭锁。小家庭初期也可用每账本单一事务锁简化并发，但必须以实际压测结果决定。

新增 `ledger_account_entry` 后，余额变动有可追溯来源：编辑先冲正旧分录再写新分录；删除写冲正并逻辑删除业务记录，分录保留。历史初始化使用迁移基线分录，以迁移时余额为切点，不重复应用旧流水。新余额 = 迁移基线 + 基线之后的所有有效分录，支持定时核对。

历史 `balance_after` 只是当时入账的快照。补记过去日期不会重写所有后续历史快照；按记账日期推导日余额应使用分录与清晰的入账时间/业务日期定义。

### 7.3 个人垫付与报销

家人不必为了记一笔家庭消费而公开整张个人银行卡。

- 每个付款成员在家庭中可有一个 `usage=member_advance` 的“成员垫付”账户。
- 爸爸用个人微信付 100 元买菜：家庭账本记支出 100 元，付款人爸爸，垫付账户余额变为 -100 元，表示家庭欠爸爸 100 元。
- 家庭公共银行卡报销给爸爸 100 元：登记一笔内部转账，公共账户 -100、爸爸垫付账户 +100；不再生成第二笔消费。
- 垫付账户仅允许“家庭支出增加应付”和“报销转账减少应付”等明确操作，禁止任意收入、超额报销或让余额变正。
- 家庭净资产显示公共资产减未结清垫付款；成员垫付负债单独显示，不算作爸爸的个人银行卡余额。
- 系统只记录报销，真实银行付款由用户完成。个人账本不会自动新增同一流水；如以后要同步，必须通过显式跨账本关联及独立授权。
- 离开成员仍可作为历史付款人。已有应付款不能删除；首版要求非零垫付余额先处理，再退出/移除。账本整体归档可以保留未结清款，恢复后继续处理。

## 8. 退出、移除、转让与归档

- editor/viewer/admin 可退出；需要核对待处理报销，确认后成员状态改 left，membership_version 增加。
- owner 不能直接退出；先转给当前有效且同意接任的成员，或归档账本。
- 移除使用 removed，不物理删除成员；历史记录人保留名称快照与用户引用。
- 邀请者退出、被降权或账本归档时，其未使用邀请失效。
- 转让在同一事务锁定账本和双方成员，原 owner 降为 admin、新 owner 生效；账本仅有一个 owner。
- 归档时撤销邀请、冻结写入、停用家庭提醒；有效成员仍可只读访问。恢复只允许 owner。
- 移除后接口拒绝，三端收到事件后清理缓存；设备离线且此前已合法缓存的数据不能保证远程立即抹除，产品文案不承诺“移除即收回已看过的数据”。
- 用户注销或更换账号必须先处置自己拥有的活跃家庭，业务用户历史引用使用停用/匿名化保留，不能级联删除家庭账务。

## 9. 接口设计

推荐新增显式 `/api/v1` 业务入口，保留原路径作为兼容适配。不要把客户端是 Web 还是 App 等同于是否拥有管理权限。

| 接口 | 用途 |
| --- | --- |
| `GET /api/v1/me/ledgers` | 我可访问的个人/家庭账本，返回角色和 capabilities |
| `POST /api/v1/ledgers` | 创建个人/家庭账本；首版个人账本按用户唯一默认规则处理 |
| `GET/PATCH /api/v1/ledgers/{id}` | 详情、名称、封面、预算显示配置等 |
| `POST /api/v1/ledgers/{id}/archive`、`restore`、`transfer-ownership` | 生命周期和所有权 |
| `GET /api/v1/ledgers/{id}/members` | 成员及历史成员简要资料 |
| `POST /api/v1/ledgers/{id}/invites` | 创建邀请 |
| `POST /api/v1/invites/preview`、`accept` | 用 token 查询有限预览、确认加入 |
| `POST /api/v1/ledgers/{id}/invites/{inviteId}/revoke` | 撤销邀请 |
| `PATCH /api/v1/ledgers/{id}/members/{memberId}` | 角色管理 |
| `POST .../members/{memberId}/remove`、`POST .../leave` | 移除、退出 |
| `GET/POST /api/v1/ledgers/{id}/records` | 分页/筛选、新增流水 |
| `GET/PATCH/DELETE /api/v1/ledgers/{id}/records/{recordId}` | 详情、带版本修改、删除冲正 |
| `GET/POST .../accounts`、`.../categories`、`.../account-types` | 账本内账户与分类 |
| `POST .../transfers`、`.../reimbursements` | 共同账户转账、成员报销 |
| `GET/PUT .../budgets/{month}` | 总预算与分类预算 |
| `GET .../statistics`、`.../overview` | 当前账本统计，与平台首页分离 |
| `GET .../activity`、`.../revision` | 操作动态、轻量版本检查 |
| `POST .../record-ai/recognize`、`.../record-ai/{draftId}/adopt` | 在账本范围识别、采纳 |
| `POST .../files/upload-policy`、`GET .../files/{fileId}/download` | 带账本归属的私有文件上传和短效下载 |
| `GET/POST .../wishes`、`.../wishes/{wishId}/contributions` | 共同心愿及出入金 |
| `POST .../exports`、`GET .../exports/{jobId}` | 异步导出，每次下载重新授权 |

写接口返回 `{id,version,ledgerId,revision}`。详情返回 `permissions.canEdit/canDelete` 或相应能力，界面据此展示入口，后端仍独立校验。

沿用现有 `R` 包装格式，额外提供稳定的业务错误标识：`BOOK_ACCESS_DENIED`、`BOOK_ARCHIVED`、`VERSION_CONFLICT`、`IDEMPOTENCY_CONFLICT`、`INVITE_EXPIRED`、`INVITE_USED`、`ADVANCE_UNSETTLED`。兼容当前前端按业务 code 解析的约定，不能只修改 HTTP 状态而丢失业务错误。

PATCH 空值必须用显式“字段是否提供”语义区分“未修改”和“清空”，复用当前 Form 的 provided 标记或专用 patch DTO，不能再仅靠 BeanUtils 忽略 null。

## 10. Java 项目落地

新增服务：

- `LedgerIdentityService`：业务身份映射与验证绑定。
- `LedgerBookService` / `LedgerMemberService` / `LedgerInviteService`。
- `BookAccessService`：统一授权与 capabilities。
- `LedgerAccountingService`：账户分录、余额、冲正、幂等与版本处理。
- `LedgerBudgetService` / `LedgerActivityService` / `LedgerNotificationService`。
- `LedgerFileAccessService`：归属校验、签名 URL、迁移旧凭证。
- `LedgerChangeService`：每本 revision 与 outbox。

改造点：

1. `LedgerRecordServiceImpl`：账户归属从“相同 userId”改为“相同 ledgerId + 当前人有写能力”；分类、付款人、版本一起校验。
2. `LedgerTransferServiceImpl`：移除家庭账户必须同一个人的限制，保留同账本与币种一致限制。个人到家庭的跨账本转账首版拒绝。
3. `LedgerAccountServiceImpl`：家庭查询精确限定 ledgerId，取消 family 查询中混入 ledger_id=0；账户负责人离开不删除账户；余额改动走分录。
4. `LedgerCategoryServiceImpl` / `LedgerAccountTypeServiceImpl`：家庭共享一套主数据，模板复制和树移动都按账本隔离；权限依成员角色。
5. `LedgerUserInitServiceImpl`：拆出可复用的 `copyTemplateToBook`；新用户先有个人 book；家庭创建另复制一次，后续系统模板更新不覆盖家庭自定义。
6. `LedgerDashboardServiceImpl`：新增账本专属查询，SQL 按账本、月份聚合；不能加载所有平台用户与数据后在内存中筛选。
7. 心愿、金库、链接、AI：把 ledgerId 作为必需上下文，统一检查传入的关联 ID。
8. 异步 AI：任务接收时校验，生成草稿时再次检查创建者资格；被移除则标记取消/失败，不允许采纳。
9. 预算越线通知：事务 outbox 去重，按月/预算/阈值记录已发状态；用户关闭提醒只影响本人。
10. 日志中不输出 token、图片签名查询串、原始邀请 token 或家庭详细账单请求全文。

新增表继续通过 PostgreSQL 迁移维护，并在实体使用与现有 ledger 模块一致的 `@Ignore`，避免 AutoTable 启动时覆盖复合约束、部分索引和触发器。

## 11. Vue 项目落地

新增目录建议：

```text
src/modules/ledger/stores/book.ts
src/modules/ledger/components/book-switcher.vue
src/modules/ledger/components/book-badge.vue
src/modules/ledger/views/book/book-list.vue
src/modules/ledger/views/book/book-settings.vue
src/modules/ledger/views/book/book-members.vue
src/modules/ledger/views/book/book-invite.vue
src/modules/ledger/views/book/book-activity.vue
src/modules/ledger/views/budget/book-budget.vue
src/modules/ledger/views/settlement/member-advance.vue
```

`book store` 保存：我的账本列表、当前 ledgerId、当前成员身份/capabilities、revision、切换序号 generation。服务端的 last_ledger_id 只用来恢复偏好，不作为授权依据。

所有列表、详情弹窗、创建表单、AI、账户下拉和统计都通过 `BookService` 获取当前范围。移除账户页面硬编码 `ledgerId=1` 及其他默认 0 写入。

切换顺序：

1. 处理未保存表单：提示保存草稿/放弃/取消切换。
2. 取消旧请求或记录 generation，关闭旧详情弹窗，重置分类/账户下拉、页码、统计、上传凭证。
3. 更新当前账本，再读取新 capabilities 与数据。
4. 旧账本请求即使晚返回，也不得覆盖当前账本 store。

首页增加家庭总览，使用业务接口明确指定 ledgerId；现有平台管理总览独立放在运营入口。家庭成员的表格包含“记录人/付款人”，筛选提供“全部/我记录/我付款/指定成员”，离开成员仍可查询历史。

只读成员无写入口；已归档账本显示只读提示。编辑接口返回版本冲突时展示新旧金额/备注，允许刷新后重新编辑，不能自动覆盖。

主题继续使用用户已确定的图标前景 `#006C3E`、背景 `#E6F0EC`。用账本名称/封面/家庭标识区分个人与家庭，不依赖颜色单独表达归属。

## 12. Uni 移动端落地

先完成三项必要基础：

1. 接通登录、注册、refresh token、统一业务身份和退出清理，配置正确 HTTPS 后端地址；保留“本地体验”独立状态。
2. 将 `services/ledger.uts` 拆成展示 store、API repository、本地缓存 repository；本地示例数据不再作为登录后的真实余额。
3. Transaction/Account/Category 以稳定服务端 ID 关联，不再按账户名、分类名找对象；昵称相同或账户改名不得破坏历史。

新增页面建议：

```text
pkg/book/index.uvue              账本列表/切换
pkg/book/create.uvue             创建家庭
pkg/book/detail.uvue             家庭设置
pkg/book/members.uvue            成员管理
pkg/book/invite.uvue             邀请分享
pkg/book/join.uvue               邀请确认
pkg/book/activity.uvue           家庭动态
pkg/book/advance.uvue            垫付与报销
services/book.uts                当前账本与权限
services/ledger-api.uts          业务 API
services/ledger-cache.uts        缓存隔离与版本
```

改造入口：

- 首页/账单页顶部账本切换器，记账面板固定显示当前账本名。
- 个人中心“账本管理”改为真实账本列表及邀请入口。
- 记一笔、AI 识别、分类、账户、预算和心愿均使用当前账本 API。
- 草稿创建时固定 ledgerId。切换账本后不能把 A 的图片和草稿静默保存到 B。
- 所有缓存键至少包含 `{businessUserId}:{ledgerId}:{schemaVersion}`，退出账号/退出家庭/被移除时清理对应数据。
- 金额本地运算使用整数分且进行范围检查，或可验证的定点实现；不直接用浮点连加作为余额真值。
- 生成 UUID 作为每次逻辑提交的幂等键；超时重试复用原 key，不另生成。

### 12.1 离线与同步策略

首版：可查看缓存；离线编辑保存为草稿，标注“未提交”，不更新正式余额。联网后重新检查成员、账户和分类状态，再人工确认提交。

首版同步触发：前台恢复、切换账本、写入成功后刷新，前台每 30 秒轻量拉取 revision。移动端后台不承诺持续轮询；用户手动下拉刷新始终可用。

后续增加增量同步：服务端按每账本提交顺序分配 revision（专门 revision 行加锁，在业务事务结束前分配）；事件带同一 revision 内的序号。不要直接用自增 outbox ID 或 updated_at 当无遗漏同步游标，因为事务提交可能乱序。

事件清理后游标过期返回 `RESYNC_REQUIRED`，先取服务端一致性快照再续增量。删除和成员移除有 tombstone/权限事件。SSE/WebSocket 用于失效通知，丢失通知仍由 revision 拉取修复；首版不依赖推送平台来保证账务正确。

## 13. 文件与隐私

COS 中家庭流水凭证使用私有对象。数据库保存 object_key/fileId，不保存永不过期公共 URL 作为授权结果。

下载顺序：请求业务文件 → 检查账本有效成员、实体可见性和草稿所有者 → 签发短有效期 URL（例如 5 分钟）。已发出的短链接在有效期内可能继续可用，移除成员不能保证瞬间失效；需要更强控制时走鉴权代理下载。

系统图标、公共壁纸与家庭小票分 bucket/prefix 及访问策略。仅修改对象路径前缀不会自动将文件变为私有，迁移时需核对 bucket/object ACL、CDN 缓存和旧公开链接。

AI 供应商获取图片也使用受限临时地址或受控上传；原始识别内容只给草稿创建者及必要系统处理。正式采纳后，只共享本次关联的账单凭证。

禁止允许客户端填写任意外部 URL 后直接由服务器抓取为家庭文件；保留现有链接解析能力时需统一 SSRF 防护与来源校验。

## 14. 个人账本兼容与迁移

### 14.1 先盘点，禁止直接 UPDATE 全表 ledger_id=1

盘点至少包含：旧 user_id 的身份来源；用户是否存在；旧 ledgerId=0/1/其他值分布；每笔流水与账户/分类是否跨旧账本；账户是否跨旧账本使用；有无同名不同 ID 分类；当前余额与存量流水不一致的情况；历史附件是否公开。

现有正数 ledger_id 可能只是页面固定值，不能当作已经存在的账本主键。迁移映射键应包含确认过的业务用户及旧范围，例如 `(legacy_identity_source, legacy_user_id, legacy_ledger_id)`。

### 14.2 推荐迁移步骤

1. 数据备份；生成只读盘点报告与未归属/冲突清单。
2. 新增身份、账本、成员、映射表及临时 v2 归属列，不破坏原字段。
3. 每位已确认业务用户建立个人账本；原来只有 0/1 占位的用户默认归入同一本个人账本。确实存在多本的数据保留多本，逐本核验。
4. 账户优先归本，再根据账户与记录关系迁移流水；分类和类型需要跨多个真实账本时复制并建立 old→new ID 映射。
5. 同一旧账户被多个真账本引用时，不能复制 current_balance 到每本。明确保留一个真实账户，其他账本按迁移策略重建历史/基线并人工核对；无法确认则暂停该用户迁移。
6. 为每个账户保存迁移基线分录和切点；核对迁移前后余额、账单数量、分币种月合计、附件数量、心愿已存金额。
7. 业务接口双读对比，旧接口通过服务端身份映射导向该用户默认个人账本。旧接口拒绝家庭账本 ID，避免绕过新角色校验。
8. 对所有账本业务入口切换统一授权，然后启用家庭创建功能；新增记录只写新语义字段。
9. 回填并验证外键/索引，先 `NOT VALID` 再 `VALIDATE CONSTRAINT` 降低长锁风险；删除旧兼容列放到后续独立版本。

旧 created_by 信息不足时显示“历史记录”，不把账户归属人冒充实际记录人；payer 只能标记为已确认的人或未知，不能凭猜测补齐。

### 14.3 回滚

家庭功能开关关闭后，家庭账本转只读，保留全部已提交数据；个人客户端继续通过兼容入口访问。迁移切换前可按备份回滚；已有家庭真实写入后不能直接恢复旧数据库覆盖新账单。

部署次序：扩展表结构 → 兼容后端 → 数据回填/对账 → Vue 与 Uni → 小范围启用 → 正式开放 → 后续收紧约束。所有迁移脚本应有前置检查、版本记录、幂等性说明和回滚边界。

## 15. 实施阶段与可验收结果

以下为一名熟悉项目的工程师全职实施的粗估，不是固定交付承诺。实际时间受移动端接入程度、旧数据冲突和发布渠道影响。

| 阶段 | 工作 | 可验收结果 | 粗估 |
| --- | --- | --- | --- |
| P0 | 身份/数据盘点，确定成员与账务规则，迁移演练 | 身份映射、数据对账报告、接口契约 | 3–5 人日 |
| P1 | 业务身份、book/member/invite、统一授权、个人兼容 | A 建家庭，B 接受邀请，C 无法访问；个人数据仍隔离 | 5–8 人日 |
| P2 | 流水/账户/分类/转账改造，分录、幂等、版本 | 多人共同记账、防重、冲正与回滚通过 | 6–9 人日 |
| P3 | Vue 家庭工作区、角色按钮、统计、预算、成员管理 | Web 完整家庭闭环 | 4–6 人日 |
| P4 | Uni 认证、API repository、账本切换与分本缓存 | 真机/目标端可以加入家庭、记账、看更新 | 7–11 人日 |
| P5 | 垫付报销、共同心愿、文件隐私、动态/通知 | 边界完整，不泄露个人资产，账务核对一致 | 5–8 人日 |
| P6 | 三端联调、并发测试、迁移回滚演练、灰度 | 满足下述验收清单并完成发布 | 4–6 人日 |

合计约 34–53 人日。前后端与移动端并行可压缩日历时间，身份/权限/账务三项前置设计仍必须先统一。

推荐首个可试用里程碑为 P0–P4：个人兼容、家庭邀请、权限、共同账户记账、转账、账本统计、基础预算与联网同步。垫付报销和共同心愿可在正式发布前补齐，不应以“表面显示多人”代替 P2 的账务和权限。

人工验收建议用三个独立登录身份和一个非成员身份，从真实 Web、目标移动端各操作一次；自动验收覆盖服务层、PostgreSQL 事务/并发、API 权限和客户端切换竞态。本文只做方案与源码核对，没有启动服务、执行测试或变更数据库。

## 16. 必须通过的验收

### 权限与隐私

- 家庭 A 的成员不能通过改 ledgerId、recordId、accountId、wishId、fileId 访问家庭 B。
- 加入家庭后个人账单、个人余额、个人未采纳草稿仍不可见。
- viewer 调用写接口失败；editor 只能改自己的账；admin 不能提权或移除 owner。
- 列表、详情、统计、批删、导出、下载签名、异步 AI 全部覆盖相同权限检查。
- 被移除后现有 token 不能继续请求；邀请者权限被撤销后邀请不可用。
- 后台部门角色不自动授予家庭读写权限；用户绑定验证不能因 ID/昵称相同而误合并。

### 并发与账务

- 同一提交双击、断网重试、两端重试只产生一笔流水和一次余额变化。
- 同时编辑相同 version 的账单，只有一人成功，另一人得到冲突。
- 两个成员同时记账，余额与分录总和一致；账户互转反向并发不死锁。
- 创建流水后模拟审计/分录/采纳失败，业务流水与余额整体回滚。
- 新增、改金额、改账户、改方向、删除、报销逐项对账。
- 家庭公共账户 1,000，个人垫付 100 后净资产 900；报销 100 后净资产仍 900，消费合计仍 100。
- 预算按账本时区处理跨日/月边界；不得混算多币种；退款规则有统一预期。

### 三端与生命周期

- A 邀请 B；B 在移动端接受；A 在 Web 看见成员并记录一笔；B 刷新看见相同流水、余额、付款人。
- 快速切换个人/家庭后，旧请求晚返回不会覆盖新账本页面。
- 离线家庭草稿显示未提交，不误增正式余额；成员被移除后联网提交必须失败。
- owner 转让、邀请重复接受、移除与记账并发、账本归档都无越权及重复数据。
- 改分类或账户名称不破坏 ID 引用；离开成员历史昵称可识别。
- 旧个人数据迁移前后按用户/账本/币种对账一致，任何未确认归属不能被自动公开。

## 17. 推荐现在采用的决策

采用“独立账本数据 + 统一业务身份 + 账本成员授权 + 服务端账户分录”作为基础。沿用当前技术栈和组件风格，先完成个人账本云端接通及家庭共同记账闭环。

首版选择：全本共享可见、四角色、单次有效期邀请、联网写入、单本单结算币种、跨账本不自动同步、使用成员垫付账户记录私人付款、退出前处理待报销、归档代替立即删除。

这些默认值让功能边界清晰，并为后续 AA 分摊、审批、周期记账、自动同步和更精细文件权限留下扩展点。
