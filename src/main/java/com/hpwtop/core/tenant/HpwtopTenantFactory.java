package com.hpwtop.core.tenant;

import com.hpwtop.core.util.TenantUtil;
import com.mybatisflex.core.tenant.TenantFactory;

public class HpwtopTenantFactory implements TenantFactory {
    public Object[] getTenantIds(){
        Long tenantId = TenantUtil.getTenantId();
        if (tenantId == null) {
            return null;
        }
        return new Object[]{tenantId};
    }
}
