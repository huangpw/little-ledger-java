package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerBadgeUserQueryForm {
    private Integer page;
    private Integer size;
    private String order;
    private String sort;
    private String keyWord;

    private Long ledgerId;
    private Long userId;
    private Long badgeId;
    private String badgeCategory;
    private Boolean isUnlocked;
    private Boolean isWorn;
    private String grantSource;
}
