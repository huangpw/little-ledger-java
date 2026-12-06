package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

@Data
@Ignore // PostgreSQL 脚本维护部分索引、约束和触发器。
@Table(value = "ledger_reminder", comment = "记账提醒配置表")
public class LedgerReminderEntity {
    /** 登录用户域：ADMIN或APP，与userId一起区分真实归属。 */
    private String userType;

    /** 主键ID。 */
    @Id(keyType = KeyType.Auto)
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 所属账本ID（0为全局）。 */
    private Long ledgerId;

    /** 每日记账提醒总开关。 */
    private Boolean isEnabled;
    /** 提醒时间（HH:MM:SS）。 */
    private LocalTime remindTime;
    /** 用户时区。 */
    private String timezone;

    /** 重复模式（daily/workdays/weekends/custom）。 */
    private String repeatMode;
    /** 生效星期列表（1=周一~7=周日，逗号分隔）。 */
    private String repeatDays;

    /** 智能防漏记检测（当日已记账则跳过推送）。 */
    private Boolean smartSkipRecorded;
    /** 周末轻量模式（周六日顺延至 weekend_remind_time）。 */
    private Boolean weekendLightMode;
    /** 周末轻量模式提醒时间（默认 22:00）。 */
    private LocalTime weekendRemindTime;

    /** 提示音编码（water_drop/spring_stone/forest_breeze/vibrate_only）。 */
    private String soundCode;
    /** 轻柔触感震动反馈开关。 */
    private Boolean hapticEnabled;

    /** 通知标题。 */
    private String notifyTitle;
    /** 通知正文。 */
    private String notifyContent;

    /** 是否跟随系统睡眠/勿扰专注模式。 */
    private Boolean followSleepFocus;
    /** 休假免打扰开关。 */
    private Boolean vacationEnabled;
    /** 休假开始日期。 */
    private LocalDate vacationStartDate;
    /** 休假结束日期。 */
    private LocalDate vacationEndDate;

    /** 最近已推送日期（防重）。 */
    private LocalDate lastNotifiedDate;
    /** 最近已推送时间。 */
    private OffsetDateTime lastNotifiedAt;

    /** 逻辑删除标记（true 表示已删除）。 */
    private Boolean isDeleted;
    /** 创建操作人 ID。 */
    private Long createdBy;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最后更新操作人 ID。 */
    private Long updatedBy;
    /** 最后更新时间。 */
    private OffsetDateTime updatedAt;

    /** 所属账本简称（非持久化字段，按 ledgerId 回填）。 */
    @Column(ignore = true)
    private String ledgerShortName;

    /** 所属用户名称（非持久化字段，按 userId 回填）。 */
    @Column(ignore = true)
    private String userName;
}
