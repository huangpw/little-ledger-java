# 简化账本与权限

只增加账本主表 `ledger_book` 和家庭成员关系 `ledger_family_member`。账户、分类、流水、转账、心愿、AI记录等沿用原表，通过 `ledger_id` 关联账本。

- 个人账本：`ledger_book.owner_id`、`owner_type` 校验登录用户，业务按 `user_id + user_type + ledger_id` 查询。
- 家庭账本：成员表 `ledger_id → ledger_book.id`、`user_id → base_sys_user.id`；有效成员按 `ledger_id` 读取共享业务数据。
- owner/admin管理成员、账户和分类；editor记账且只改删自己创建的记录；viewer只读。归档账本只读，退出或移除即失去访问。
- AI草稿、提醒保持本人可见。账本类型由 `LedgerBookTypeEnum` 表达，服务端决定实际权限。

所有财务操作使用原接口和原页面。前端统一发送 `X-Ledger-Id`；未传时解析当前用户的个人账本。写入按账本串行，金额和账户余额在原服务事务内更新。

删除 `ledger_book_audit/file/identity/invite/member/notification/ownership/request`，同时移除新增的分录和预算表。没有邀请口令、独立附件仓库或独立审计系统；成员由管理员在账本管理中按系统用户ID添加。历史流水、余额及原表附件字段保留，删除表的数据在执行前完整备份。

已有库升级脚本按历史顺序归档于 `legacy/`；本次执行 `ledger_member_approval.sql`；当前新库结构见 `ledger_book.sql`。旧迁移归档在 `legacy/`，不可在新结构上重跑。移动端未修改。

## 成员审批

成员表新增 `approval_status`（pending/approved/rejected）、`is_guardian`、`approved_by`、`approved_at`。第一位关联家庭账本的成员自动成为家长，审批通过，并担任唯一审批人。后续新增或申请的成员必须经家长审批；待审批和拒绝状态不允许读取账本数据。家长转让后审批权同时转移。

旧成员迁移保留已通过状态，按最早关联时间指定家长。数据库升级执行 `ledger_member_approval.sql`，同时删除 `ledger_budget` 和 `ledger_schema_version`，不再建立版本记录表。

## 2026-12-05：移除旧家庭工作区与手动验收约定

- 删除 `/ledger/family?book=48&tab=records` 所属的整个 `/ledger/family` 前端路由及工作区组件。
- 删除后端 `/ledger/family/**` 兼容映射，统一使用 `/ledger/book/**`。
- 删除旧邀请链接的登录跳转、路由缓存逻辑；账本切换仍进入原有收支记账页面。
- 用户明确要求不自行测试，后续由用户手动测试。未经用户再次明确要求，不运行测试、构建、类型检查、服务重启或浏览器/API/数据库功能验收。
- 本次仅修改代码与文档，没有执行上述测试及验收操作。两端根目录 `AGENTS.md` 同步记录此约定。
