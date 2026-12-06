package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerWishAiRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordRecognizeForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishAiRecordSummary;
import java.util.List;

public interface LedgerWishAiRecordService {
    Long add(Long operatorId, LedgerWishAiRecordForm form);

    void update(Long operatorId, LedgerWishAiRecordForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerWishAiRecordEntity info(Long operatorId, Long id);

    List<LedgerWishAiRecordEntity> list(Long operatorId, LedgerWishAiRecordQueryForm form);

    PageResult<LedgerWishAiRecordEntity> page(Long operatorId, LedgerWishAiRecordQueryForm form);

    LedgerWishAiRecordSummary summary(Long operatorId, LedgerWishAiRecordQueryForm form);

    /**
     * 根据上传的多张图片调用多模态 AI 综合解析为一份商品结构化数据。
     */
    LedgerWishAiRecordEntity recognize(Long operatorId, LedgerWishAiRecordRecognizeForm form);

    /**
     * 采纳 AI 识物草稿并同步创建心愿商品，返回生成的心愿 ID。
     */
    Long adopt(Long operatorId, Long id);
}
