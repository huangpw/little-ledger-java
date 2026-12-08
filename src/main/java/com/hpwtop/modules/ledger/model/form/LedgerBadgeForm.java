package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class LedgerBadgeForm {
    private Long id;
    private String badgeCode;
    private String badgeName;
    private String category;
    private Integer tier;
    private String description;
    private String ruleCode;
    private BigDecimal targetValue;
    private String unit;
    private String platformScope;
    private String icon;
    private String iconColor;
    private String iconBgColor;
    private String rewardText;
    private Integer sortOrder;
    private Boolean isSystem;
    private Integer status;
    private String remark;
}
