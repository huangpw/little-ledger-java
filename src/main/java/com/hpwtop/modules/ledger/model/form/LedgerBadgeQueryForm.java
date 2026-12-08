package com.hpwtop.modules.ledger.model.form;

import lombok.Data;

@Data
public class LedgerBadgeQueryForm {
    private Integer page;
    private Integer size;
    private String order;
    private String sort;
    private String keyWord;

    private String category;
    private Integer tier;
    private String ruleCode;
    private String platformScope;
    private Integer status;
    private Boolean isSystem;
}
