# 注册短信与发送记录

## 功能

- `/register` 的获取验证码调用 `POST /admin/base/open/registerSmsCode`，输入 `{ "phone": "手机号" }`。
- 校验大陆手机号、未注册状态，原子占用60秒限流键；验证码为6位随机数字，5分钟有效，注册成功后删除。
- 发送成功返回 `expireSeconds`、`retryAfterSeconds`、`requestId`；前端按重试时间倒计时。通道关闭、配置缺失或服务商拒绝时返回失败，不回传明文验证码，不再模拟成功。
- 注册与登录的既有逻辑保持，未新增自动发送邮件流程。已有SMTP文本、HTML、验证码发送统一记录，移动端旧短信工具也接入统一短信通道。

## 发送记录

表 `base_sys_send_record` 统一记录短信与邮件，含渠道、业务场景、接收人、主题摘要、服务商、状态、请求ID、脱敏失败原因、发起用户、有效期、开始/完成时间和耗时。不存明文验证码、邮件正文、服务商响应正文及密钥。

发送前独立事务记录 `sending`，服务商受理后记录 `success`，失败记录 `failed`。服务商已受理不代表终端送达；进程在发送中退出时可能留下 `sending`，不自动重发以避免重复发送。

`POST /admin/base/sys/sendRecord/page` 支持 `page`、`size`、`channel`、`status`、`keyWord`。页面位于“系统管理 → 监控管理 → 发送记录”，地址 `/sys/send-record`，权限为 `base:sys:sendRecord:page`。仅授予原请求日志可见角色及超级管理员，不向注册用户默认开放。

## 配置与部署

执行 `src/main/resources/db/postgresql/base_sys_send_record.sql` 创建表并追加菜单权限。脚本可重复执行，不依赖额外版本表。新库初始化菜单已同步至 `hpwtop/data/menu/menu.json`。

短信继续使用 `hpwtop.sms.enabled` 和 `hpwtop.sms.spug.url`，兼容 Spug `/send/`、`/sms/`。只有配置的短信模板与服务商额度有效，真实发送才能成功。邮件沿用 `spring.mail.*` 与 `hpwtop.mail.enabled`。注册相关请求加入通用日志排除项，避免密码及验证码写入请求日志。

需要用户手动重启后端，并重新登录刷新菜单权限。按项目约定，本次不运行测试、构建、浏览器/API/数据库功能验收，不实际发送测试短信或邮件。

本次已将建表及菜单脚本执行到当前开发数据库；未执行功能测试。首次手动验收前重启后端并重新登录，发送记录菜单依赖更新后的权限缓存。
