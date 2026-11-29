package com.hpwtop.modules.base.service.sys;

import com.hpwtop.modules.base.dto.sys.CodeContentDto;

import java.util.List;

public interface BaseCodingService {
    List<String> getModuleTree();

    void createCode(List<CodeContentDto> codes);
}
