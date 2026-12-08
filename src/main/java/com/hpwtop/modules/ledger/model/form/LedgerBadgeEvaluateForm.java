package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerBadgeEvaluateForm {
    /** 待评估的目标用户ID（管理员可指定，普通用户默认当前登录用户）。 */
    private Long userId;
    /** 关联账本ID（0表示个人全账本汇总评估，默认0）。 */
    private Long ledgerId;
}
