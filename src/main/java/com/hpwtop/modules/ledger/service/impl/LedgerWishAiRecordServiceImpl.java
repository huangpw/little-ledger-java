package com.hpwtop.modules.ledger.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.hpwtop.core.ai.AiChatRequest;
import com.hpwtop.core.ai.AiChatResponse;
import com.hpwtop.core.ai.AiModelService;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerAiPromptMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishAiRecordMapper;
import com.hpwtop.modules.ledger.mapper.LedgerWishMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishAiRecordEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerWishEntity;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishAiRecordRecognizeForm;
import com.hpwtop.modules.ledger.model.form.LedgerWishForm;
import com.hpwtop.modules.ledger.model.vo.LedgerWishAiRecordSummary;
import com.hpwtop.modules.ledger.service.LedgerWishAiRecordService;
import com.hpwtop.modules.ledger.service.LedgerWishService;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerWishAiRecordServiceImpl implements LedgerWishAiRecordService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final String DEFAULT_PROMPT_CODE = "wish_item_recognize";
    private static final String AI_SPACE_TYPE = "AI";
    private static final String DEFAULT_WISH_CATEGORIES = "digital_3c(数码3C)、life_quality(品质生活)、home_improve(居家改善)、travel(旅行度假)、fashion(美妆服饰)、sports(运动户外)、learning(学习成长)、other(其他)";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<Integer> RECOGNIZE_STATUSES = Set.of(0, 1, 2);
    private static final Set<Integer> WISH_STATUSES = Set.of(1, 2, 3, 4, 5, 6);

    private final LedgerWishAiRecordMapper mapper;
    private final LedgerWishMapper wishMapper;
    private final LedgerWishService wishService;
    private final LedgerAiPromptMapper aiPromptMapper;
    private final AiModelService aiModelService;
    private final SpaceInfoService spaceInfoService;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerWishAiRecordForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerWishAiRecordEntity entity = validatedChanges(form);
        boolean admin = isAdminUser();
        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);

        if (entity.getWishId() != null) {
            ensureWishExists(entity.getWishId(), ownerUserId, admin);
        }

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(DEFAULT_LEDGER_ID);
        }
        if (entity.getImageUrls() == null) {
            entity.setImageUrls(new ArrayList<>());
        }
        if (entity.getImageCount() == null || entity.getImageCount() < 1) {
            entity.setImageCount(Math.max(1, entity.getImageUrls().size()));
        }
        if (entity.getRecognizedName() == null) {
            entity.setRecognizedName("");
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode("CNY");
        }
        if (entity.getRecognizedCategory() == null) {
            entity.setRecognizedCategory("");
        }
        if (entity.getRecognizedTags() == null) {
            entity.setRecognizedTags(new ArrayList<>());
        }
        if (entity.getBrand() == null) {
            entity.setBrand("");
        }
        if (entity.getModelSpec() == null) {
            entity.setModelSpec("");
        }
        if (entity.getRecognizedRemark() == null) {
            entity.setRecognizedRemark("");
        }
        if (entity.getRecognizeStatus() == null) {
            entity.setRecognizeStatus(0);
        }
        if (entity.getModelName() == null) {
            entity.setModelName("");
        }
        if (entity.getRawResponse() == null) {
            entity.setRawResponse(new LinkedHashMap<>());
        }
        if (entity.getErrorMsg() == null) {
            entity.setErrorMsg("");
        }
        if (entity.getIsAdopted() == null) {
            entity.setIsAdopted(entity.getWishId() != null);
        }

        entity.setId(null);
        UserTypeEnum currentUserType = HpwtopSecurityUtil.getCurrentUserType();
        entity.setUserType(currentUserType != null ? currentUserType.name() : UserTypeEnum.ADMIN.name());
        entity.setUserId(ownerUserId);
        entity.setIsDeleted(false);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerWishAiRecordForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("AI 识物记录 ID 无效", 400);
        }

        boolean admin = isAdminUser();
        LedgerWishAiRecordEntity current = findRecordForAccess(form.getId(), operatorId, admin);
        if (Boolean.TRUE.equals(current.getIsAdopted()) || current.getWishId() != null) {
            throw new HpwtopException("已采纳的 AI 识物记录不能修改，请修改对应的心愿商品", 400);
        }
        LedgerWishAiRecordEntity changes = validatedChanges(form);

        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : current.getUserId();
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);

        if (changes.getWishId() != null) {
            ensureWishExists(changes.getWishId(), ownerUserId, admin);
        }
        if (changes.getImageUrls() != null && (changes.getImageCount() == null || changes.getImageCount() < 1)) {
            changes.setImageCount(Math.max(1, changes.getImageUrls().size()));
        }

        changes.setId(null);
        changes.setUserId(admin && form.getUserId() != null && form.getUserId() > 0 ? ownerUserId : null);

        LedgerWishAiRecordEntity patch = UpdateEntity.ofNotNull(changes);
        if (form.getRecognizedAmount() == null && current.getRecognizedAmount() != null) {
            patch.setRecognizedAmount(null);
        }
        if (form.getConfidence() == null && current.getConfidence() != null) {
            patch.setConfidence(null);
        }
        if (form.getCostMs() == null && current.getCostMs() != null) {
            patch.setCostMs(null);
        }
        if (form.getTotalTokens() == null && current.getTotalTokens() != null) {
            patch.setTotalTokens(null);
        }
        if (form.getWishId() == null && current.getWishId() != null) {
            patch.setWishId(null);
        }
        mapper.updateByQuery(patch, true, activeRecords().eq(LedgerWishAiRecordEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的 AI 识物记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedRecords(operatorId).in(LedgerWishAiRecordEntity::getId, targetIds);

        List<LedgerWishAiRecordEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分 AI 识物记录不存在", 404);
        }

        LedgerWishAiRecordEntity changes = new LedgerWishAiRecordEntity();
        changes.setIsDeleted(true);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerWishAiRecordEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("AI 识物记录 ID 无效", 400);
        }
        LedgerWishAiRecordEntity entity = findRecordForAccess(id, operatorId, isAdminUser());
        populateWishDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerWishAiRecordEntity> list(Long operatorId, LedgerWishAiRecordQueryForm form) {
        List<LedgerWishAiRecordEntity> records = mapper.selectListByQuery(listQuery(operatorId, form, true));
        populateWishDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerWishAiRecordEntity> page(Long operatorId, LedgerWishAiRecordQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerWishAiRecordEntity> result = mapper.paginate(page, size, listQuery(operatorId, form, true));
        populateWishDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public LedgerWishAiRecordSummary summary(Long operatorId, LedgerWishAiRecordQueryForm form) {
        List<LedgerWishAiRecordEntity> allMatched = mapper.selectListByQuery(listQuery(operatorId, form, false));
        populateWishDetails(allMatched);

        long needCount = 0;
        long comparingCount = 0;
        long inProgressCount = 0;
        long fundedCount = 0;
        long achievedCount = 0;
        long cancelledCount = 0;
        long adoptedCount = 0;
        long successCount = 0;

        Integer filterWishStatus = form != null ? form.getWishStatus() : null;
        for (LedgerWishAiRecordEntity item : allMatched) {
            Integer st = item.getWishStatus();
            if (st != null) {
                switch (st) {
                    case 1 -> needCount++;
                    case 2 -> comparingCount++;
                    case 3 -> inProgressCount++;
                    case 4 -> fundedCount++;
                    case 5 -> achievedCount++;
                    case 6 -> cancelledCount++;
                    default -> {
                    }
                }
            }
            if (filterWishStatus == null || filterWishStatus.equals(st)) {
                if (Boolean.TRUE.equals(item.getIsAdopted())) {
                    adoptedCount++;
                }
                if (Integer.valueOf(1).equals(item.getRecognizeStatus())) {
                    successCount++;
                }
            }
        }
        return new LedgerWishAiRecordSummary(
            allMatched.size(),
            needCount,
            comparingCount,
            inProgressCount,
            fundedCount,
            achievedCount,
            cancelledCount,
            adoptedCount,
            successCount);
    }

    private void populateWishDetails(List<LedgerWishAiRecordEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> wishIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerWishAiRecordEntity item : records) {
            if (item.getWishId() != null) {
                wishIds.add(item.getWishId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, LedgerWishEntity> wishMap = new HashMap<>();
        if (!wishIds.isEmpty()) {
            for (LedgerWishEntity w : wishMapper.selectListByIds(wishIds)) {
                wishMap.put(w.getId(), w);
            }
        }
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerWishAiRecordEntity item : records) {
            LedgerWishEntity wish = wishMap.get(item.getWishId());
            if (wish != null) {
                item.setWishName(wish.getWishName());
                item.setWishStatus(wish.getStatus());
            }
            if (item.getLedgerId() != null) {
                item.setLedgerShortName(shortNameMap.get(item.getLedgerId()));
            }
        }
    }

    private LedgerWishAiRecordEntity findRecordForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedRecords(operatorId).eq(LedgerWishAiRecordEntity::getId, id);
        LedgerWishAiRecordEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("AI 识物记录不存在", 404);
        }
        return entity;
    }

    private void ensureWishExists(Long wishId, Long ownerUserId, boolean admin) {
        QueryWrapper query = QueryWrapper.create()
            .eq(LedgerWishEntity::getId, wishId)
            .eq(LedgerWishEntity::getIsDeleted, false);
        dataScopeHelper.applyUserScope(query, ownerUserId, LedgerWishEntity::getUserId, LedgerWishEntity::getId);
        if (wishMapper.selectCountByQuery(query) == 0) {
            throw new HpwtopException("关联心愿商品不存在", 404);
        }
    }

    private boolean isAdminUser() {
        return HpwtopSecurityUtil.getCurrentUserType() == UserTypeEnum.ADMIN;
    }

    private void requireUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new HpwtopException("未登录", 401);
        }
    }

    private QueryWrapper activeRecords() {
        return QueryWrapper.create().eq(LedgerWishAiRecordEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedRecords(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeRecords();
        dataScopeHelper.applyUserScope(query, userId, LedgerWishAiRecordEntity::getUserId, LedgerWishAiRecordEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerWishAiRecordQueryForm form, boolean applyWishStatusFilter) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedRecords(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerWishAiRecordEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateRecognizeStatus(form.getRecognizeStatus());
            validateWishStatus(form.getWishStatus());

            query.eq(LedgerWishAiRecordEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerWishAiRecordEntity::getRecognizedCategory,
                    StringUtils.hasText(form.getRecognizedCategory()) ? form.getRecognizedCategory().strip() : null,
                    StringUtils.hasText(form.getRecognizedCategory()))
                .eq(LedgerWishAiRecordEntity::getRecognizeStatus, form.getRecognizeStatus(),
                    form.getRecognizeStatus() != null)
                .eq(LedgerWishAiRecordEntity::getIsAdopted, form.getIsAdopted(), form.getIsAdopted() != null)
                .eq(LedgerWishAiRecordEntity::getWishId, form.getWishId(), form.getWishId() != null);

            if (applyWishStatusFilter && form.getWishStatus() != null) {
                List<LedgerWishEntity> statusWishes = wishMapper.selectListByQuery(QueryWrapper.create()
                    .eq(LedgerWishEntity::getIsDeleted, false)
                    .eq(LedgerWishEntity::getStatus, form.getWishStatus()));
                Set<Long> statusWishIds = new HashSet<>();
                for (LedgerWishEntity w : statusWishes) {
                    if (w.getId() != null) {
                        statusWishIds.add(w.getId());
                    }
                }
                if (statusWishIds.isEmpty()) {
                    query.eq(LedgerWishAiRecordEntity::getId, -1L);
                } else {
                    query.in(LedgerWishAiRecordEntity::getWishId, statusWishIds);
                }
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerWishAiRecordEntity::getRecognizedName, kw)
                        .or(LedgerWishAiRecordEntity::getBrand).like(kw)
                        .or(LedgerWishAiRecordEntity::getModelSpec).like(kw)
                        .or(LedgerWishAiRecordEntity::getModelName).like(kw)
                        .or(LedgerWishAiRecordEntity::getRecognizedRemark).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerWishAiRecordQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "recognizedAmount" -> query.orderBy(LedgerWishAiRecordEntity::getRecognizedAmount, asc);
                case "confidence" -> query.orderBy(LedgerWishAiRecordEntity::getConfidence, asc);
                case "recognizeStatus" -> query.orderBy(LedgerWishAiRecordEntity::getRecognizeStatus, asc);
                case "costMs" -> query.orderBy(LedgerWishAiRecordEntity::getCostMs, asc);
                case "totalTokens" -> query.orderBy(LedgerWishAiRecordEntity::getTotalTokens, asc);
                case "createdAt" -> query.orderBy(LedgerWishAiRecordEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerWishAiRecordEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerWishAiRecordEntity::getId, asc);
                default -> query.orderBy(LedgerWishAiRecordEntity::getCreatedAt, false);
            }
            query.orderBy(LedgerWishAiRecordEntity::getId, false);
            return;
        }
        query.orderBy(LedgerWishAiRecordEntity::getCreatedAt, false)
            .orderBy(LedgerWishAiRecordEntity::getId, false);
    }

    private LedgerWishAiRecordEntity validatedChanges(LedgerWishAiRecordForm form) {
        LedgerWishAiRecordEntity changes = new LedgerWishAiRecordEntity();
        BeanUtils.copyProperties(form, changes);

        validateLedgerId(changes.getLedgerId());
        validateRecognizeStatus(changes.getRecognizeStatus());

        if (changes.getImageUrls() != null) {
            List<String> cleaned = new ArrayList<>();
            for (String url : changes.getImageUrls()) {
                if (StringUtils.hasText(url)) {
                    cleaned.add(url.strip());
                }
            }
            changes.setImageUrls(cleaned);
            if (!cleaned.isEmpty()) {
                changes.setImageCount(cleaned.size());
            }
        }
        if (changes.getImageCount() != null && changes.getImageCount() < 1) {
            throw new HpwtopException("上传图片张数必须大于等于 1", 400);
        }
        if (changes.getRecognizedName() != null) {
            String name = changes.getRecognizedName().strip();
            validateLength(name, 100, "识别商品名称");
            changes.setRecognizedName(name);
        }
        if (changes.getRecognizedAmount() != null) {
            validateAmount(changes.getRecognizedAmount(), "识别参考金额");
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            validateLength(currency, 8, "币种代码");
            changes.setCurrencyCode(currency.isEmpty() ? null : currency);
        }
        if (changes.getRecognizedCategory() != null) {
            String cat = changes.getRecognizedCategory().strip();
            validateLength(cat, 32, "识别心愿分类");
            changes.setRecognizedCategory(cat);
        }
        if (changes.getRecognizedTags() != null) {
            List<String> cleaned = new ArrayList<>();
            for (String tag : changes.getRecognizedTags()) {
                if (StringUtils.hasText(tag)) {
                    cleaned.add(tag.strip());
                }
            }
            changes.setRecognizedTags(cleaned);
        }
        if (changes.getBrand() != null) {
            String brand = changes.getBrand().strip();
            validateLength(brand, 64, "识别品牌");
            changes.setBrand(brand);
        }
        if (changes.getModelSpec() != null) {
            String spec = changes.getModelSpec().strip();
            validateLength(spec, 128, "识别型号规格");
            changes.setModelSpec(spec);
        }
        if (changes.getRecognizedRemark() != null) {
            String remark = changes.getRecognizedRemark().strip();
            validateLength(remark, 255, "综合备注摘要");
            changes.setRecognizedRemark(remark);
        }
        if (changes.getConfidence() != null) {
            if (changes.getConfidence().signum() < 0
                || changes.getConfidence().compareTo(BigDecimal.ONE) > 0) {
                throw new HpwtopException("置信度必须在 0 ~ 1 之间", 400);
            }
        }
        if (changes.getModelName() != null) {
            String model = changes.getModelName().strip();
            validateLength(model, 64, "视觉模型名称");
            changes.setModelName(model);
        }
        if (changes.getErrorMsg() != null) {
            String err = changes.getErrorMsg().strip();
            validateLength(err, 500, "错误信息");
            changes.setErrorMsg(err);
        }
        if (changes.getCostMs() != null && changes.getCostMs() < 0) {
            throw new HpwtopException("识别耗时不能为负数", 400);
        }
        if (changes.getTotalTokens() != null && changes.getTotalTokens() < 0) {
            throw new HpwtopException("消耗 Token 数不能为负数", 400);
        }
        if (changes.getWishId() != null && changes.getWishId() <= 0) {
            throw new HpwtopException("关联心愿 ID 无效", 400);
        }
        return changes;
    }

    private void validateAmount(BigDecimal value, String label) {
        if (value.signum() < 0 || value.compareTo(MAX_AMOUNT) > 0 || value.stripTrailingZeros().scale() > 2) {
            throw new HpwtopException(label + "不能为负数，精确到分，且整数部分不能超过 12 位", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateRecognizeStatus(Integer status) {
        if (status != null && !RECOGNIZE_STATUSES.contains(status)) {
            throw new HpwtopException("识别状态必须为 0（识别中）、1（成功）或 2（失败）", 400);
        }
    }

    private void validateWishStatus(Integer wishStatus) {
        if (wishStatus != null && !WISH_STATUSES.contains(wishStatus)) {
            throw new HpwtopException("心愿状态必须为 1~6", 400);
        }
    }

    @Override
    @Transactional
    public LedgerWishAiRecordEntity recognize(Long operatorId, LedgerWishAiRecordRecognizeForm form) {
        requireUser(operatorId);
        if (form == null || form.getImageUrls() == null || form.getImageUrls().isEmpty()) {
            throw new HpwtopException("请先上传至少一张物品图片", 400);
        }
        List<String> cleanUrls = form.getImageUrls().stream()
            .filter(StringUtils::hasText)
            .map(String::strip)
            .distinct()
            .limit(9)
            .toList();
        if (cleanUrls.isEmpty()) {
            throw new HpwtopException("请先上传至少一张有效图片", 400);
        }
        for (String url : cleanUrls) {
            validateLength(url, 500, "图片 URL");
        }

        long ledgerId = form.getLedgerId() != null && form.getLedgerId() >= 0 ? form.getLedgerId() : DEFAULT_LEDGER_ID;
        String promptCode = StringUtils.hasText(form.getPromptCode())
            ? form.getPromptCode().strip()
            : DEFAULT_PROMPT_CODE;

        try {
            Integer aiClassifyId = spaceInfoService.ensureSpaceTypeByName(AI_SPACE_TYPE);
            for (String url : cleanUrls) {
                spaceInfoService.recordUploadedFile(url, url, null, "image/jpeg", 0L, null, aiClassifyId);
            }
        } catch (Exception ignored) {
        }

        LedgerAiPromptEntity prompt = aiPromptMapper.selectOneByQuery(QueryWrapper.create()
            .eq(LedgerAiPromptEntity::getPromptCode, promptCode)
            .eq(LedgerAiPromptEntity::getIsDeleted, false)
            .eq(LedgerAiPromptEntity::getStatus, 1));

        String systemPrompt = prompt != null && StringUtils.hasText(prompt.getSystemPrompt())
            ? prompt.getSystemPrompt()
            : "你是「拾账记」心愿清单的资深商品多模态识物专家。用户会上传同一件商品的一张或多张图片，请你综合所有图片中的信息，合并提炼为唯一一份结构化商品数据，仅返回合法 JSON 对象：recognizedName(商品名称<=64字)、recognizedAmount(参考金额数字或null)、currencyCode(币种如CNY)、recognizedCategory(心愿分类编码)、brand(品牌<=64字)、modelSpec(型号规格<=128字)、recognizedTags(3~5个中文标签数组)、recognizedRemark(综合备注摘要<=255字)、confidence(0~1小数)。";
        String userPromptTemplate = prompt != null && StringUtils.hasText(prompt.getUserPrompt())
            ? prompt.getUserPrompt()
            : "请综合分析我上传的这 {{imageCount}} 张商品图片，将其合并识别为同一件心愿商品的完整信息。可选心愿分类编码及名称：{{categories}}。请严格按系统要求仅返回单个 JSON 对象。";
        BigDecimal temperature = prompt != null && prompt.getTemperature() != null
            ? prompt.getTemperature()
            : new BigDecimal("0.20");
        String configuredModel = StringUtils.hasText(form.getModelName())
            ? form.getModelName().strip()
            : (prompt != null && StringUtils.hasText(prompt.getModelName()) ? prompt.getModelName().strip() : null);

        String userPrompt = userPromptTemplate
            .replace("{{imageCount}}", String.valueOf(cleanUrls.size()))
            .replace("{{categories}}", DEFAULT_WISH_CATEGORIES);

        LedgerWishAiRecordEntity result = new LedgerWishAiRecordEntity();
        UserTypeEnum currentUserType = HpwtopSecurityUtil.getCurrentUserType();
        result.setUserType(currentUserType != null ? currentUserType.name() : UserTypeEnum.ADMIN.name());
        result.setUserId(operatorId);
        result.setLedgerId(ledgerId);
        result.setImageUrls(cleanUrls);
        result.setImageCount(cleanUrls.size());
        result.setCurrencyCode("CNY");
        result.setRecognizedName("");
        result.setRecognizedCategory("");
        result.setRecognizedTags(new ArrayList<>());
        result.setBrand("");
        result.setModelSpec("");
        result.setRecognizedRemark("");
        result.setModelName(configuredModel != null ? truncate(configuredModel, 64) : "");
        result.setRawResponse(new LinkedHashMap<>());
        result.setErrorMsg("");
        result.setIsAdopted(false);

        long startMs = System.currentTimeMillis();
        try {
            AiChatResponse response = aiModelService.chat(AiChatRequest.builder()
                .model(configuredModel)
                .systemPrompt(systemPrompt)
                .userPrompt(userPrompt)
                .imageUrls(cleanUrls)
                .temperature(temperature)
                .jsonObjectMode(true)
                .build());

            result.setModelName(StringUtils.hasText(response.getModel()) ? truncate(response.getModel(), 64) : "");
            result.setCostMs(response.getCostMs() != null ? response.getCostMs() : (int) (System.currentTimeMillis() - startMs));
            result.setTotalTokens(response.getTotalTokens());
            if (response.getRawResponse() != null) {
                result.setRawResponse(new LinkedHashMap<>(response.getRawResponse()));
            }

            JSONObject parsed = parseAiJsonContent(response.getContent());
            if (parsed != null) {
                String name = parsed.getString("recognizedName");
                if (StringUtils.hasText(name)) {
                    result.setRecognizedName(truncate(name.strip(), 64));
                }
                BigDecimal amount = parsePositiveAmount(parsed.get("recognizedAmount"));
                if (amount != null) {
                    result.setRecognizedAmount(amount);
                }
                String currency = parsed.getString("currencyCode");
                if (StringUtils.hasText(currency)) {
                    result.setCurrencyCode(truncate(currency.strip().toUpperCase(Locale.ROOT), 8));
                }
                String category = parsed.getString("recognizedCategory");
                if (StringUtils.hasText(category)) {
                    result.setRecognizedCategory(truncate(category.strip(), 32));
                }
                String brand = parsed.getString("brand");
                if (StringUtils.hasText(brand)) {
                    result.setBrand(truncate(brand.strip(), 64));
                }
                String modelSpec = parsed.getString("modelSpec");
                if (StringUtils.hasText(modelSpec)) {
                    result.setModelSpec(truncate(modelSpec.strip(), 128));
                }
                JSONArray tagsArr = parsed.getJSONArray("recognizedTags");
                if (tagsArr != null) {
                    List<String> tags = new ArrayList<>();
                    for (Object item : tagsArr) {
                        if (item != null && StringUtils.hasText(item.toString())) {
                            String tag = truncate(item.toString().strip(), 32);
                            if (!tags.contains(tag)) {
                                tags.add(tag);
                            }
                        }
                    }
                    result.setRecognizedTags(tags);
                }
                String remark = parsed.getString("recognizedRemark");
                if (StringUtils.hasText(remark)) {
                    result.setRecognizedRemark(truncate(remark.strip(), 255));
                }
                BigDecimal confidence = parseConfidence(parsed.get("confidence"));
                if (confidence != null) {
                    result.setConfidence(confidence);
                }
                LinkedHashMap<String, Object> raw = new LinkedHashMap<>(result.getRawResponse());
                raw.put("parsed", parsed);
                result.setRawResponse(raw);
            }
            result.setRecognizeStatus(1);
        } catch (Exception ex) {
            result.setRecognizeStatus(2);
            result.setCostMs((int) (System.currentTimeMillis() - startMs));
            result.setErrorMsg(truncate(StringUtils.hasText(ex.getMessage()) ? ex.getMessage() : "AI 识物解析失败", 255));
        }

        result.setIsDeleted(false);
        if (form.getId() != null && form.getId() > 0) {
            LedgerWishAiRecordEntity existing = findRecordForAccess(form.getId(), operatorId, isAdminUser());
            if (!Boolean.TRUE.equals(existing.getIsAdopted()) && existing.getWishId() == null) {
                result.setId(existing.getId());
                result.setUserId(existing.getUserId());
                LedgerWishAiRecordEntity patch = UpdateEntity.ofNotNull(result);
                mapper.updateByQuery(patch, true, activeRecords().eq(LedgerWishAiRecordEntity::getId, existing.getId()));
            } else {
                result.setId(null);
                mapper.insertSelective(result);
            }
        } else {
            result.setId(null);
            mapper.insertSelective(result);
        }
        populateWishDetails(List.of(result));
        return result;
    }

    @Override
    @Transactional
    public Long adopt(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("AI 识物记录 ID 无效", 400);
        }
        LedgerWishAiRecordEntity draft = findRecordForAccess(id, operatorId, isAdminUser());
        if (draft.getWishId() != null) {
            return draft.getWishId();
        }
        if (Boolean.TRUE.equals(draft.getIsAdopted())) {
            throw new HpwtopException("采纳状态异常：缺少关联心愿，请先核对原心愿", 400);
        }
        if (!Integer.valueOf(1).equals(draft.getRecognizeStatus())) {
            throw new HpwtopException("请先完成识别并核对商品信息", 400);
        }
        if (!StringUtils.hasText(draft.getRecognizedName())) {
            throw new HpwtopException("请填写识别商品名称", 400);
        }
        if (draft.getRecognizedAmount() == null || draft.getRecognizedAmount().signum() <= 0) {
            throw new HpwtopException("请填写大于 0 的参考金额", 400);
        }

        LedgerWishForm wish = new LedgerWishForm();
        wish.setUserId(draft.getUserId());
        wish.setLedgerId(draft.getLedgerId());
        wish.setWishName(truncate(draft.getRecognizedName().strip(), 64));
        wish.setCoverUrl(draft.getImageUrls() != null && !draft.getImageUrls().isEmpty()
            ? truncate(draft.getImageUrls().get(0), 500)
            : "");
        wish.setSourceType("ai_photo");
        wish.setCategoryCode(StringUtils.hasText(draft.getRecognizedCategory())
            ? truncate(draft.getRecognizedCategory().strip(), 32)
            : "digital_3c");
        wish.setWishTag(draft.getRecognizedTags() != null && !draft.getRecognizedTags().isEmpty()
            ? truncate(draft.getRecognizedTags().get(0), 64)
            : "");
        wish.setCurrencyCode(StringUtils.hasText(draft.getCurrencyCode()) ? draft.getCurrencyCode() : "CNY");
        wish.setTargetAmount(draft.getRecognizedAmount());
        String decl = StringUtils.hasText(draft.getRecognizedRemark())
            ? draft.getRecognizedRemark()
            : String.join(" ", java.util.stream.Stream.of(draft.getBrand(), draft.getModelSpec())
                .filter(StringUtils::hasText).toList());
        wish.setDeclaration(truncate(decl, 300));
        wish.setStatus(1);
        Long wishId = wishService.add(operatorId, wish);

        LedgerWishAiRecordEntity adopted = new LedgerWishAiRecordEntity();
        adopted.setWishId(wishId);
        adopted.setIsAdopted(true);
        mapper.updateByQuery(adopted, true, activeRecords().eq(LedgerWishAiRecordEntity::getId, id));
        return wishId;
    }

    private JSONObject parseAiJsonContent(String content) {
        if (!StringUtils.hasText(content)) {
            return null;
        }
        String text = content.strip();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            if (firstNewline > 0) {
                text = text.substring(firstNewline + 1);
            }
            int lastFence = text.lastIndexOf("```");
            if (lastFence > 0) {
                text = text.substring(0, lastFence);
            }
            text = text.strip();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            text = text.substring(start, end + 1);
        }
        try {
            return JSON.parseObject(text);
        } catch (Exception ignored) {
            return null;
        }
    }

    private BigDecimal parsePositiveAmount(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(raw.toString().strip()).setScale(2, RoundingMode.HALF_UP);
            if (val.signum() < 0 || val.compareTo(MAX_AMOUNT) > 0) {
                return null;
            }
            return val;
        } catch (Exception ignored) {
            return null;
        }
    }

    private BigDecimal parseConfidence(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(raw.toString().strip()).setScale(2, RoundingMode.HALF_UP);
            if (val.compareTo(BigDecimal.ZERO) < 0) {
                return BigDecimal.ZERO;
            }
            if (val.compareTo(BigDecimal.ONE) > 0) {
                return BigDecimal.ONE;
            }
            return val;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
