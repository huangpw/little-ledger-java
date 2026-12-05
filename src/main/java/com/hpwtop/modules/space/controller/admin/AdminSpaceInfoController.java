package com.hpwtop.modules.space.controller.admin;

import cn.hutool.core.convert.Convert;
import cn.hutool.json.JSONObject;
import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.base.BaseController;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.space.entity.SpaceInfoEntity;
import com.hpwtop.modules.space.service.SpaceInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import static com.hpwtop.modules.space.entity.table.SpaceInfoEntityTableDef.SPACE_INFO_ENTITY;

/**
 * 文件空间信息（含壁纸灵感库）
 */
@Tag(name = "文件空间信息", description = "文件空间信息")
@HpwtopRestController(api = { "add", "delete", "update", "page", "list", "info" })
public class AdminSpaceInfoController extends BaseController<SpaceInfoService, SpaceInfoEntity> {

    @Override
    protected void init(HttpServletRequest request, JSONObject requestParams) {
        // classifyId 与 keyWord 由 SpaceInfoServiceImpl 处理（支持父分类联动查子分类与标题/原名模糊搜索）
        setPageOption(createOp().fieldEq(SPACE_INFO_ENTITY.TYPE));
        setListOption(createOp().fieldEq(SPACE_INFO_ENTITY.TYPE));
    }

    @Operation(summary = "批量移动分类", description = "将选中的文件批量移动到目标分类")
    @PostMapping("/move")
    public R<Integer> move(@RequestBody Map<String, Object> params) {
        List<Long> ids = getIds(params);
        Integer classifyId = Convert.toInt(params.get("classifyId"), null);
        return R.ok(service.moveClassify(ids, classifyId));
    }
}
