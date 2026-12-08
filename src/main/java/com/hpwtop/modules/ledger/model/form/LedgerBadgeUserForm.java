package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;

@Data
public class LedgerBadgeUserForm {
    private Long id;
    private Long ledgerId;
    private Long userId;
    private Long badgeId;
    private BigDecimal currentValue;
    private BigDecimal targetValue;
    private Integer progressPercent;
    private Boolean isUnlocked;
    private OffsetDateTime unlockedAt;
    private Boolean isWorn;
    private String grantSource;
    private String remark;
}
