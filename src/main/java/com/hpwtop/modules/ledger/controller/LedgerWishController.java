package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.enums.Apis;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.request.R;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishDeleteForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishLinkParseForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishQueryForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishDetailVO;
import com.hpwtop.modules.ledger.model.vo.LedgerWishLinkParseResult;
import com.hpwtop.modules.ledger.model.vo.LedgerWishSummary;
import com.hpwtop.modules.ledger.service.LedgerWishLinkParseService;
import com.hpwtop.modules.ledger.service.LedgerWishService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "心愿管理")
@HpwtopRestController(value = "/ledger/wish",
    api = {Apis.ADD, Apis.UPDATE, Apis.DELETE, Apis.INFO, Apis.LIST, Apis.PAGE})
@RequiredArgsConstructor
public class LedgerWishController {
    private final LedgerWishService service;
    private final LedgerWishLinkParseService linkParseService;
    private final JdbcTemplate jdbcTemplate;

    @Operation(summary = "新增心愿")
    @PostMapping("/add")
    public R<Map<String, Long>> add(@RequestBody LedgerWishForm form) {
        return R.ok(Map.of("id", service.add(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "修改心愿")
    @PostMapping("/update")
    public R<Void> update(@RequestBody LedgerWishForm form) {
        service.update(HpwtopSecurityUtil.getCurrentUserId(), form);
        return R.ok();
    }

    @Operation(summary = "保存心愿及多平台商品链接与比价")
    @PostMapping("/save-with-links")
    public R<Map<String, Long>> saveWithLinks(@RequestBody LedgerWishForm form) {
        return R.ok(Map.of("id", service.saveWithLinks(HpwtopSecurityUtil.getCurrentUserId(), form)));
    }

    @Operation(summary = "批量删除心愿")
    @PostMapping("/delete")
    public R<Void> delete(@RequestBody LedgerWishDeleteForm form) {
        service.delete(HpwtopSecurityUtil.getCurrentUserId(), form == null ? null : form.ids());
        return R.ok();
    }

    @Operation(summary = "查询心愿详情")
    @GetMapping("/info")
    public R<LedgerWishEntity> info(@RequestParam("id") Long id) {
        return R.ok(service.info(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询心愿详情及多平台商品链接与比价明细")
    @GetMapping("/info-with-links")
    public R<LedgerWishDetailVO> infoWithLinks(@RequestParam("id") Long id) {
        return R.ok(service.infoWithLinks(HpwtopSecurityUtil.getCurrentUserId(), id));
    }

    @Operation(summary = "查询心愿列表")
    @PostMapping("/list")
    public R<List<LedgerWishEntity>> list(@RequestBody(required = false) LedgerWishQueryForm form) {
        return R.ok(service.list(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "分页查询心愿")
    @PostMapping("/page")
    public R<PageResult<LedgerWishEntity>> page(@RequestBody(required = false) LedgerWishQueryForm form) {
        return R.ok(service.page(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "统计心愿各状态数量及金额汇总")
    @PostMapping("/summary")
    public R<LedgerWishSummary> summary(@RequestBody(required = false) LedgerWishQueryForm form) {
        return R.ok(service.summary(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "商品链接或分享口令一键智能识别解析")
    @PostMapping("/parse-link")
    public R<LedgerWishLinkParseResult> parseLink(@RequestBody LedgerWishLinkParseForm form) {
        return R.ok(linkParseService.parse(HpwtopSecurityUtil.getCurrentUserId(), form));
    }

    @Operation(summary = "查询文件管理中编码为 wallpaper 的下级所有分类与壁纸图片")
    @GetMapping("/wallpapers")
    public R<Map<String, Object>> wallpapers() {
        HpwtopSecurityUtil.getCurrentUserId();
        List<Map<String, Object>> categoryRows = jdbcTemplate.queryForList(
            "WITH RECURSIVE wp_tree AS (" +
            "  SELECT id, parent_id, name, code, 0 AS depth FROM space_type WHERE lower(coalesce(code, '')) = 'wallpaper'" +
            "  UNION ALL" +
            "  SELECT st.id, st.parent_id, st.name, st.code, wt.depth + 1" +
            "  FROM space_type st JOIN wp_tree wt ON st.parent_id = wt.id" +
            ") " +
            "SELECT t.id, t.parent_id AS \"parentId\", t.name, t.code, " +
            "  (SELECT count(*) FROM space_info si WHERE si.classify_id = t.id AND coalesce(si.url, '') <> '') AS count " +
            "FROM wp_tree t WHERE t.depth > 0 ORDER BY t.depth ASC, t.id ASC"
        );

        List<Map<String, Object>> itemRows = jdbcTemplate.queryForList(
            "WITH RECURSIVE wp_tree AS (" +
            "  SELECT id, parent_id, name, code, 0 AS depth FROM space_type WHERE lower(coalesce(code, '')) = 'wallpaper'" +
            "  UNION ALL" +
            "  SELECT st.id, st.parent_id, st.name, st.code, wt.depth + 1" +
            "  FROM space_type st JOIN wp_tree wt ON st.parent_id = wt.id" +
            ") " +
            "SELECT si.id, si.classify_id AS \"classifyId\", t.name AS \"classifyName\", " +
            "  coalesce(nullif(si.title, ''), si.name, '') AS title, si.name, si.url, si.type " +
            "FROM space_info si JOIN wp_tree t ON si.classify_id = t.id " +
            "WHERE t.depth > 0 AND coalesce(si.url, '') <> '' " +
            "ORDER BY coalesce(si.order_num, 0) ASC, si.id DESC"
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("categories", categoryRows != null ? categoryRows : new ArrayList<>());
        result.put("items", itemRows != null ? itemRows : new ArrayList<>());
        return R.ok(result);
    }
}
