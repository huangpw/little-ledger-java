package com.hpwtop.modules.ledger.service;

import com.hpwtop.modules.ledger.model.form.LedgerWishLinkParseForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishLinkParseResult;

public interface LedgerWishLinkParseService {
    LedgerWishLinkParseResult parse(Long operatorId, LedgerWishLinkParseForm form);
}
