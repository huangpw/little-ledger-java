package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerBadgeUserEntity;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeEvaluateForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserForm;
import com.hpwtop.modules.ledger.model.form.LedgerBadgeUserQueryForm;
import java.util.List;
import java.util.Map;

public interface LedgerBadgeUserService {
    Long add(Long operatorId, LedgerBadgeUserForm form);

    void update(Long operatorId, LedgerBadgeUserForm form);

    void delete(Long operatorId, List<Long> ids);

    LedgerBadgeUserEntity info(Long operatorId, Long id);

    List<LedgerBadgeUserEntity> list(Long operatorId, LedgerBadgeUserQueryForm form);

    PageResult<LedgerBadgeUserEntity> page(Long operatorId, LedgerBadgeUserQueryForm form);

    /**
     * 按当前数据库真实业务数据实时评估并更新指定用户的全部启用徽章进度与点亮状态。
     */
    Map<String, Object> evaluate(Long operatorId, LedgerBadgeEvaluateForm form);

    /**
     * 切换指定用户徽章的佩戴状态（同一用户同一账本下仅保留 1 枚佩戴中）。
     */
    void wear(Long operatorId, Long id, Boolean worn);
}
