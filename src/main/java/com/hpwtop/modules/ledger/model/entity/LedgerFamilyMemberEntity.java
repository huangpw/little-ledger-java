package com.hpwtop.modules.ledger.model.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.OffsetDateTime;
import lombok.Data;
import org.dromara.autotable.annotation.Ignore;

/** 账本与系统用户的成员关系，财务数据仍存储在统一业务表。 */
@Data
@Ignore
@Table(value = "ledger_family_member", comment = "家庭账本成员表")
public class LedgerFamilyMemberEntity {
  /** 成员关系主键ID。 */
  @Id(keyType = KeyType.Auto)
  private Long id;
  /** 关联账本ID，对应ledger_book.id。 */
  private Long ledgerId;
  /** 系统用户ID，对应base_sys_user.id；家庭成员必须有值。 */
  private Long userId;
  /** 成员角色：owner、admin、editor、viewer。 */
  private String role;
  /** 成员状态：active、left、removed。 */
  private String status;
  /** 审批状态：pending待审批、approved已通过、rejected已拒绝。 */
  private String approvalStatus;
  /** 是否家长及唯一审批人。 */
  private Boolean isGuardian;
  /** 审批人，对应base_sys_user.id。 */
  private Long approvedBy;
  /** 审批时间。 */
  private OffsetDateTime approvedAt;
  /** 加入账本时间。 */
  private OffsetDateTime joinedAt;
  /** 退出或被移除时间。 */
  private OffsetDateTime leftAt;
}
