package com.hpwtop.modules.dict.controller.admin;

import static com.hpwtop.modules.dict.entity.table.DictTypeEntityTableDef.DICT_TYPE_ENTITY;

import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.base.BaseController;
import com.hpwtop.core.request.CrudOption;
import com.hpwtop.core.util.I18nUtil;
import com.hpwtop.modules.dict.entity.DictTypeEntity;
import com.hpwtop.modules.dict.service.DictTypeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 字典类型
 */
@Tag(name = "字典类型", description = "字典类型")
@HpwtopRestController(api = {"add", "delete", "update", "page", "list", "info"})
public class AdminDictTypeController extends BaseController<DictTypeService, DictTypeEntity> {

    @Override
    protected void init(HttpServletRequest request, JSONObject requestParams) {
        setPageOption(
            createOp().select(DICT_TYPE_ENTITY.ID, DICT_TYPE_ENTITY.KEY, DICT_TYPE_ENTITY.NAME).transformValue(o -> {
                DictTypeEntity entity = (DictTypeEntity) o;
                entity.setName(I18nUtil.getI18nDictType(entity.getName()));
            }));
        CrudOption<DictTypeEntity> transform = createOp().transformValue(o -> {
            DictTypeEntity entity = (DictTypeEntity) o;
            entity.setName(I18nUtil.getI18nDictType(entity.getName()));
        });
        setPageOption(transform);
        setInfoOption(transform);
    }
}
