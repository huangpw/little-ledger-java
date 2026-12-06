package com.hpwtop.modules.ledger.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.hpwtop.core.ai.AiChatRequest;
import com.hpwtop.core.ai.AiChatResponse;
import com.hpwtop.core.ai.AiModelService;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerAccountMapper;
import com.hpwtop.modules.ledger.mapper.LedgerAiPromptMapper;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordAiLogMapper;
import com.hpwtop.modules.ledger.mapper.LedgerRecordMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerAiPromptEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogQueryForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogRecognizeForm;
import com.hpwtop.modules.ledger.model.form.LedgerRecordForm;
import com.hpwtop.modules.ledger.model.vo.LedgerRecordAiLogSummary;
import com.hpwtop.modules.ledger.service.LedgerRecordAiLogService;
import com.hpwtop.modules.ledger.service.LedgerRecordService;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class LedgerRecordAiLogServiceImpl implements LedgerRecordAiLogService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final String DEFAULT_PROMPT_CODE = "bill_ocr";
    private static final String AI_SPACE_TYPE = "AI";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final Set<Integer> DIRECTIONS = Set.of(1, 2);
    private static final Set<Integer> RECOGNIZE_STATUSES = Set.of(0, 1, 2);
    private static final ZoneId RECORD_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter SPACE_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final LedgerRecordAiLogMapper mapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerRecordMapper recordMapper;
    private final LedgerRecordService recordService;
    private final LedgerAiPromptMapper aiPromptMapper;
    private final AiModelService aiModelService;
    private final SpaceInfoService spaceInfoService;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerRecordAiLogForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerRecordAiLogEntity entity = validatedChanges(form, true);
        boolean admin = isAdminUser();
        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        if (admin && form.getUserId() == null && entity.getMatchedAccountId() != null) {
            LedgerAccountEntity account = accountMapper.selectOneById(entity.getMatchedAccountId());
            if (account != null) {
                ownerUserId = account.getUserId();
            }
        }
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);

        validateRelations(entity, ownerUserId, admin);

        if (entity.getLedgerId() == null) {
            entity.setLedgerId(DEFAULT_LEDGER_ID);
        }
        if (entity.getDirection() == null) {
            entity.setDirection(1);
        }
        if (!StringUtils.hasText(entity.getCurrencyCode())) {
            entity.setCurrencyCode("CNY");
        }
        if (entity.getRecognizedCategoryName() == null) {
            entity.setRecognizedCategoryName("");
        }
        if (entity.getRecognizedAccountName() == null) {
            entity.setRecognizedAccountName("");
        }
        if (entity.getRecognizedDate() == null && entity.getRecognizedTime() != null) {
            entity.setRecognizedDate(entity.getRecognizedTime().atZoneSameInstant(RECORD_ZONE).toLocalDate());
        }
        if (entity.getMerchantName() == null) {
            entity.setMerchantName("");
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
            entity.setIsAdopted(entity.getRecordId() != null);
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
    public void update(Long operatorId, LedgerRecordAiLogForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("AI 识图记账记录 ID 无效", 400);
        }

        boolean admin = isAdminUser();
        findRecordForAccess(form.getId(), operatorId, admin);
        mapper.lockRecord(form.getId());
        LedgerRecordAiLogEntity current = findRecordForAccess(form.getId(), operatorId, admin);
        if (Boolean.TRUE.equals(current.getIsAdopted()) || current.getRecordId() != null) {
            throw new HpwtopException("已采纳的识别草稿不能修改，请修改对应的记账流水", 400);
        }
        LedgerRecordAiLogEntity changes = validatedChanges(form, false);

        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : current.getUserId();
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);

        validateRelations(changes, ownerUserId, admin);
        if (changes.getRecognizedTime() != null && changes.getRecognizedDate() == null) {
            changes.setRecognizedDate(changes.getRecognizedTime().atZoneSameInstant(RECORD_ZONE).toLocalDate());
        }

        changes.setId(null);
        changes.setUserId(admin && form.getUserId() != null && form.getUserId() > 0 ? ownerUserId : null);

        LedgerRecordAiLogEntity patch = UpdateEntity.ofNotNull(changes);
        patch.setIncludeInTotal(form.getIncludeInTotal());
        if (form.getRecognizedAmount() == null && current.getRecognizedAmount() != null) {
            patch.setRecognizedAmount(null);
        }
        if (form.getMatchedCategoryId() == null && current.getMatchedCategoryId() != null) {
            patch.setMatchedCategoryId(null);
        }
        if (form.getMatchedAccountId() == null && current.getMatchedAccountId() != null) {
            patch.setMatchedAccountId(null);
        }
        if (changes.getRecognizedDate() == null && current.getRecognizedDate() != null) {
            patch.setRecognizedDate(null);
        }
        if (form.getRecognizedTime() == null && current.getRecognizedTime() != null) {
            patch.setRecognizedTime(null);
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
        if (form.getRecordId() == null && current.getRecordId() != null) {
            patch.setRecordId(null);
        }
        mapper.updateByQuery(patch, true, activeRecords().eq(LedgerRecordAiLogEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public LedgerRecordAiLogEntity recognize(Long operatorId, LedgerRecordAiLogRecognizeForm form) {
        requireUser(operatorId);
        List<String> cleanUrls = new java.util.ArrayList<>();
        if (form != null && form.getImageUrls() != null) {
            for (String u : form.getImageUrls()) {
                if (StringUtils.hasText(u) && !cleanUrls.contains(u.strip())) {
                    cleanUrls.add(u.strip());
                }
            }
        }
        if (form != null && StringUtils.hasText(form.getImageUrl())) {
            String single = form.getImageUrl().strip();
            if (!cleanUrls.contains(single)) {
                cleanUrls.add(0, single);
            }
        }
        if (cleanUrls.isEmpty()) {
            throw new HpwtopException("请先上传小票或账单截图", 400);
        }
        if (cleanUrls.size() > 9) {
            cleanUrls = cleanUrls.subList(0, 9);
        }
        for (String u : cleanUrls) {
            validateLength(u, 500, "图片 URL");
        }
        String imageUrl = cleanUrls.get(0);
        long ledgerId = form.getLedgerId() != null && form.getLedgerId() >= 0 ? form.getLedgerId() : DEFAULT_LEDGER_ID;
        String promptCode = StringUtils.hasText(form.getPromptCode())
            ? form.getPromptCode().strip()
            : DEFAULT_PROMPT_CODE;

        // 确保 space_type = AI 存在并记录到 space_info
        try {
            Integer aiClassifyId = spaceInfoService.ensureSpaceTypeByName(AI_SPACE_TYPE);
            for (String u : cleanUrls) {
                spaceInfoService.recordUploadedFile(u, u, null, "image/jpeg", 0L, null, aiClassifyId);
            }
        } catch (Exception ignored) {
        }

        LedgerAiPromptEntity prompt = aiPromptMapper.selectOneByQuery(QueryWrapper.create()
            .eq(LedgerAiPromptEntity::getPromptCode, promptCode)
            .eq(LedgerAiPromptEntity::getIsDeleted, false)
            .eq(LedgerAiPromptEntity::getStatus, 1));

        String systemPrompt = prompt != null && StringUtils.hasText(prompt.getSystemPrompt())
            ? prompt.getSystemPrompt()
            : "你是专业记账小票与账单截图识别助手。请从图片中提取账单信息，仅返回合法 JSON 对象：direction(1支出/2收入)、amount(数字)、currencyCode(币种如CNY)、categoryName(分类名)、accountName(账户名)、recognizedDate(YYYY-MM-DD)、recognizedTime(YYYY-MM-DD HH:mm:ss)、merchantName(商家名称)、remark(消费摘要)、confidence(0~1小数)。";
        String userPromptTemplate = prompt != null && StringUtils.hasText(prompt.getUserPrompt())
            ? prompt.getUserPrompt()
            : "请识别这张小票或账单截图。可选分类：{{categories}}；可选账户：{{accounts}}。无法确定的字段请返回 null 或空字符串。";
        BigDecimal temperature = prompt != null && prompt.getTemperature() != null
            ? prompt.getTemperature()
            : new BigDecimal("0.10");
        String configuredModel = prompt != null && StringUtils.hasText(prompt.getModelName())
            ? prompt.getModelName().strip()
            : null;

        List<LedgerCategoryEntity> categories = categoryMapper.selectListByQuery(QueryWrapper.create()
            .eq(LedgerCategoryEntity::getIsDeleted, false)
            .eq(LedgerCategoryEntity::getStatus, 1));
        QueryWrapper accountScopeQuery = QueryWrapper.create()
            .eq(LedgerAccountEntity::getIsDeleted, false)
            .eq(LedgerAccountEntity::getStatus, 1);
        dataScopeHelper.applyUserScope(accountScopeQuery, operatorId, LedgerAccountEntity::getUserId, LedgerAccountEntity::getId);
        List<LedgerAccountEntity> accounts = accountMapper.selectListByQuery(accountScopeQuery);

        String categoryNames = categories.stream()
            .filter(c -> Boolean.TRUE.equals(c.getIsSelectable()) && StringUtils.hasText(c.getCategoryName()))
            .map(LedgerCategoryEntity::getCategoryName)
            .distinct()
            .collect(Collectors.joining("、"));
        String accountNames = accounts.stream()
            .filter(a -> StringUtils.hasText(a.getAccountName()))
            .map(LedgerAccountEntity::getAccountName)
            .distinct()
            .collect(Collectors.joining("、"));

        String userPrompt = userPromptTemplate
            .replace("{{categories}}", StringUtils.hasText(categoryNames) ? categoryNames : "餐饮美食、交通出行、购物消费、居家日用、工资薪酬")
            .replace("{{accounts}}", StringUtils.hasText(accountNames) ? accountNames : "微信支付、支付宝、银行卡、现金");

        LedgerRecordAiLogEntity entity = new LedgerRecordAiLogEntity();
        UserTypeEnum currentUserType = HpwtopSecurityUtil.getCurrentUserType();
        entity.setUserType(currentUserType != null ? currentUserType.name() : UserTypeEnum.ADMIN.name());
        entity.setUserId(operatorId);
        entity.setLedgerId(ledgerId);
        entity.setImageUrl(imageUrl);
        entity.setDirection(1);
        entity.setCurrencyCode("CNY");
        entity.setRecognizedCategoryName("");
        entity.setRecognizedAccountName("");
        entity.setMerchantName("");
        entity.setRecognizedRemark("");
        entity.setModelName(configuredModel != null ? configuredModel : "");
        entity.setRawResponse(new LinkedHashMap<>());
        entity.setErrorMsg("");
        entity.setIsAdopted(false);
        entity.setIsDeleted(false);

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

            entity.setModelName(StringUtils.hasText(response.getModel()) ? truncate(response.getModel(), 64) : "");
            entity.setCostMs(response.getCostMs());
            entity.setTotalTokens(response.getTotalTokens());
            if (response.getRawResponse() != null) {
                entity.setRawResponse(new LinkedHashMap<>(response.getRawResponse()));
            }

            JSONObject parsed = parseAiJsonContent(response.getContent());
            if (parsed == null) {
                throw new HpwtopException("AI 返回内容无法解析为合法 JSON", 502);
            }

            Integer dir = parsed.getInteger("direction");
            entity.setDirection(dir != null && DIRECTIONS.contains(dir) ? dir : 1);

            BigDecimal amt = parseAmount(parsed.get("amount") != null ? parsed.get("amount") : parsed.get("recognizedAmount"));
            if (amt != null && amt.signum() >= 0 && amt.compareTo(MAX_AMOUNT) <= 0) {
                entity.setRecognizedAmount(amt.setScale(2, RoundingMode.HALF_UP));
            }

            String currency = firstNonBlank(parsed.getString("currencyCode"), parsed.getString("currency"));
            if (StringUtils.hasText(currency)) {
                entity.setCurrencyCode(truncate(currency.strip().toUpperCase(Locale.ROOT), 8));
            }

            String catName = firstNonBlank(parsed.getString("categoryName"), parsed.getString("recognizedCategoryName"));
            entity.setRecognizedCategoryName(truncate(catName, 64));
            Long matchedCatId = matchCategory(categories, entity.getDirection(), catName);
            entity.setMatchedCategoryId(matchedCatId);

            String acctName = firstNonBlank(parsed.getString("accountName"), parsed.getString("recognizedAccountName"));
            entity.setRecognizedAccountName(truncate(acctName, 64));
            LedgerAccountEntity matchedAcct = matchAccount(accounts, acctName);
            if (matchedAcct != null) {
                entity.setMatchedAccountId(matchedAcct.getId());
                if (com.hpwtop.modules.ledger.security.LedgerBookScope.current() == null && isAdminUser() && matchedAcct.getUserId() != null) {
                    entity.setUserId(matchedAcct.getUserId());
                }
                if (matchedAcct.getLedgerId() != null) {
                    entity.setLedgerId(matchedAcct.getLedgerId());
                }
            }

            String merchant = firstNonBlank(parsed.getString("merchantName"), parsed.getString("merchant"));
            entity.setMerchantName(truncate(merchant, 100));

            String remark = firstNonBlank(parsed.getString("remark"), parsed.getString("recognizedRemark"));
            entity.setRecognizedRemark(truncate(remark, 255));

            OffsetDateTime recTime = parseDateTime(firstNonBlank(parsed.getString("recognizedTime"), parsed.getString("time")));
            LocalDate recDate = parseDate(firstNonBlank(parsed.getString("recognizedDate"), parsed.getString("date")));
            if (recTime != null) {
                entity.setRecognizedTime(recTime);
                entity.setRecognizedDate(recDate != null ? recDate : recTime.atZoneSameInstant(RECORD_ZONE).toLocalDate());
            } else if (recDate != null) {
                entity.setRecognizedDate(recDate);
            }

            BigDecimal conf = parseAmount(parsed.get("confidence"));
            if (conf != null && conf.signum() >= 0 && conf.compareTo(BigDecimal.ONE) <= 0) {
                entity.setConfidence(conf.setScale(4, RoundingMode.HALF_UP));
            }

            entity.setRecognizeStatus(1);
            entity.setErrorMsg("");
        } catch (Exception e) {
            int elapsed = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - startMs);
            if (entity.getCostMs() == null) {
                entity.setCostMs(elapsed);
            }
            entity.setRecognizeStatus(2);
            entity.setErrorMsg(truncate(StringUtils.hasText(e.getMessage()) ? e.getMessage() : e.getClass().getSimpleName(), 500));
        }

        if (form.getId() != null && form.getId() > 0) {
            LedgerRecordAiLogEntity existing = findRecordForAccess(form.getId(), operatorId, isAdminUser());
            if (!Boolean.TRUE.equals(existing.getIsAdopted()) && existing.getRecordId() == null) {
                entity.setId(existing.getId());
                entity.setUserId(existing.getUserId());
                LedgerRecordAiLogEntity patch = UpdateEntity.ofNotNull(entity);
                mapper.updateByQuery(patch, true, activeRecords().eq(LedgerRecordAiLogEntity::getId, existing.getId()));
            } else {
                mapper.insertSelective(entity);
            }
        } else {
            mapper.insertSelective(entity);
        }
        populateDetails(List.of(entity));
        return entity;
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
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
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
        } catch (Exception e) {
            return null;
        }
    }

    private Long matchCategory(List<LedgerCategoryEntity> categories, Integer direction, String name) {
        if (!StringUtils.hasText(name) || categories == null || categories.isEmpty()) {
            return null;
        }
        String kw = name.strip();
        for (LedgerCategoryEntity c : categories) {
            if (Boolean.TRUE.equals(c.getIsSelectable())
                && (direction == null || direction.equals(c.getDirection()))
                && kw.equalsIgnoreCase(c.getCategoryName())) {
                return c.getId();
            }
        }
        for (LedgerCategoryEntity c : categories) {
            if (Boolean.TRUE.equals(c.getIsSelectable())
                && (direction == null || direction.equals(c.getDirection()))
                && StringUtils.hasText(c.getCategoryName())
                && (c.getCategoryName().contains(kw) || kw.contains(c.getCategoryName()))) {
                return c.getId();
            }
        }
        return null;
    }

    private LedgerAccountEntity matchAccount(List<LedgerAccountEntity> accounts, String name) {
        if (!StringUtils.hasText(name) || accounts == null || accounts.isEmpty()) {
            return null;
        }
        String kw = name.strip();
        for (LedgerAccountEntity a : accounts) {
            if (kw.equalsIgnoreCase(a.getAccountName())) {
                return a;
            }
        }
        for (LedgerAccountEntity a : accounts) {
            if (StringUtils.hasText(a.getAccountName())
                && (a.getAccountName().contains(kw) || kw.contains(a.getAccountName()))) {
                return a;
            }
        }
        return null;
    }

    private BigDecimal parseAmount(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            String s = String.valueOf(raw).strip().replaceAll("[¥￥,\\s]", "");
            return s.isEmpty() || "null".equalsIgnoreCase(s) ? null : new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseDate(String raw) {
        if (!StringUtils.hasText(raw) || "null".equalsIgnoreCase(raw.strip())) {
            return null;
        }
        try {
            String s = raw.strip();
            return LocalDate.parse(s.length() >= 10 ? s.substring(0, 10) : s);
        } catch (Exception e) {
            return null;
        }
    }

    private OffsetDateTime parseDateTime(String raw) {
        if (!StringUtils.hasText(raw) || "null".equalsIgnoreCase(raw.strip())) {
            return null;
        }
        String s = raw.strip();
        try {
            return OffsetDateTime.parse(s);
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(s, SPACE_DT).atZone(RECORD_ZONE).toOffsetDateTime();
        } catch (Exception ignored) {
        }
        try {
            return LocalDateTime.parse(s).atZone(RECORD_ZONE).toOffsetDateTime();
        } catch (Exception ignored) {
        }
        return null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String v : values) {
            if (StringUtils.hasText(v) && !"null".equalsIgnoreCase(v.strip())) {
                return v.strip();
            }
        }
        return "";
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }

    @Override
    @Transactional
    public Long adopt(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("AI 识图记账记录 ID 无效", 400);
        }
        boolean admin = isAdminUser();
        findRecordForAccess(id, operatorId, admin);
        mapper.lockRecord(id);
        LedgerRecordAiLogEntity draft = findRecordForAccess(id, operatorId, admin);
        if (draft.getRecordId() != null) {
            return draft.getRecordId();
        }
        if (Boolean.TRUE.equals(draft.getIsAdopted())) {
            throw new HpwtopException("采纳状态异常：缺少关联流水，请先核对原流水", 400);
        }
        if (!Integer.valueOf(1).equals(draft.getRecognizeStatus())) {
            throw new HpwtopException("请先完成识别并核对账单信息", 400);
        }
        LedgerAccountEntity account = draft.getMatchedAccountId() == null ? null
            : accountMapper.selectOneById(draft.getMatchedAccountId());
        if (account == null || Boolean.TRUE.equals(account.getIsDeleted())
            || ((com.hpwtop.modules.ledger.security.LedgerBookScope.current()==null || com.hpwtop.modules.ledger.security.LedgerBookScope.current().personal()) && !draft.getUserId().equals(account.getUserId()))
            || !draft.getLedgerId().equals(account.getLedgerId())) {
            throw new HpwtopException("请选择与草稿所属用户、账本一致的资金账户", 400);
        }

        OffsetDateTime recordTime = draft.getRecognizedTime();
        if (recordTime != null) {
            recordTime = recordTime.atZoneSameInstant(RECORD_ZONE).toOffsetDateTime();
            if (draft.getRecognizedDate() != null
                && !draft.getRecognizedDate().equals(recordTime.toLocalDate())) {
                throw new HpwtopException("账单日期与交易时间不一致，请核对后保存", 400);
            }
        } else if (draft.getRecognizedDate() != null) {
            recordTime = draft.getRecognizedDate().atStartOfDay(RECORD_ZONE).toOffsetDateTime();
        } else {
            throw new HpwtopException("请填写账单日期或交易时间", 400);
        }

        LedgerRecordForm record = new LedgerRecordForm();
        record.setUserId(draft.getUserId());
        record.setLedgerId(draft.getLedgerId());
        record.setDirection(draft.getDirection());
        record.setAmount(draft.getRecognizedAmount());
        record.setCurrencyCode(draft.getCurrencyCode());
        record.setCategoryId(draft.getMatchedCategoryId());
        record.setAccountId(draft.getMatchedAccountId());
        record.setRecordTime(recordTime);
        record.setRecordDate(recordTime.toLocalDate());
        record.setIncludeInTotal(draft.getIncludeInTotal());
        record.setSourceType("ai_ocr");
        String remark = StringUtils.hasText(draft.getRecognizedRemark())
            ? draft.getRecognizedRemark()
            : (StringUtils.hasText(draft.getMerchantName()) ? draft.getMerchantName() : "");
        record.setRemark(remark);
        record.setAttachmentUrls(List.of(draft.getImageUrl()));
        Long recordId = recordService.add(operatorId, record);

        LedgerRecordAiLogEntity adopted = new LedgerRecordAiLogEntity();
        adopted.setRecordId(recordId);
        adopted.setIsAdopted(true);
        mapper.updateByQuery(adopted, true, activeRecords().eq(LedgerRecordAiLogEntity::getId, id));
        return recordId;
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的 AI 识图记账记录 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedRecords(operatorId).in(LedgerRecordAiLogEntity::getId, targetIds);

        List<LedgerRecordAiLogEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分 AI 识图记账记录不存在", 404);
        }

        LedgerRecordAiLogEntity changes = new LedgerRecordAiLogEntity();
        changes.setIsDeleted(true);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerRecordAiLogEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("AI 识图记账记录 ID 无效", 400);
        }
        LedgerRecordAiLogEntity entity = findRecordForAccess(id, operatorId, isAdminUser());
        populateDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerRecordAiLogEntity> list(Long operatorId, LedgerRecordAiLogQueryForm form) {
        List<LedgerRecordAiLogEntity> records = mapper.selectListByQuery(listQuery(operatorId, form, true));
        populateDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerRecordAiLogEntity> page(Long operatorId, LedgerRecordAiLogQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerRecordAiLogEntity> result = mapper.paginate(page, size, listQuery(operatorId, form, true));
        populateDetails(result.getRecords());
        return PageResult.of(result);
    }

    @Override
    public LedgerRecordAiLogSummary summary(Long operatorId, LedgerRecordAiLogQueryForm form) {
        List<LedgerRecordAiLogEntity> allMatched = mapper.selectListByQuery(listQuery(operatorId, form, false));
        long recognizingCount = 0;
        long successCount = 0;
        long failedCount = 0;
        long adoptedCount = 0;

        for (LedgerRecordAiLogEntity item : allMatched) {
            int st = item.getRecognizeStatus() == null ? 0 : item.getRecognizeStatus();
            switch (st) {
                case 0 -> recognizingCount++;
                case 1 -> successCount++;
                case 2 -> failedCount++;
                default -> {
                }
            }
            if (Boolean.TRUE.equals(item.getIsAdopted())) {
                adoptedCount++;
            }
        }
        return new LedgerRecordAiLogSummary(
            allMatched.size(),
            recognizingCount,
            successCount,
            failedCount,
            adoptedCount);
    }

    private void validateRelations(LedgerRecordAiLogEntity entity, Long ownerUserId, boolean admin) {
        if (entity.getMatchedCategoryId() != null) {
            long count = categoryMapper.selectCountByQuery(QueryWrapper.create()
                .eq(LedgerCategoryEntity::getId, entity.getMatchedCategoryId())
                .eq(LedgerCategoryEntity::getIsDeleted, false));
            if (count == 0) {
                throw new HpwtopException("匹配的收支分类不存在", 400);
            }
        }
        if (entity.getMatchedAccountId() != null) {
            QueryWrapper accQuery = QueryWrapper.create()
                .eq(LedgerAccountEntity::getId, entity.getMatchedAccountId())
                .eq(LedgerAccountEntity::getIsDeleted, false);
            accQuery.eq(LedgerAccountEntity::getUserId, ownerUserId);
            if (accountMapper.selectCountByQuery(accQuery) == 0) {
                throw new HpwtopException("匹配的资金账户不存在", 400);
            }
        }
        if (entity.getRecordId() != null) {
            QueryWrapper recQuery = QueryWrapper.create()
                .eq(LedgerRecordEntity::getId, entity.getRecordId())
                .eq(LedgerRecordEntity::getIsDeleted, false);
            if (!admin) {
                recQuery.eq(LedgerRecordEntity::getUserId, ownerUserId);
            }
            if (recordMapper.selectCountByQuery(recQuery) == 0) {
                throw new HpwtopException("关联的记账流水不存在", 400);
            }
        }
    }

    private void populateDetails(List<LedgerRecordAiLogEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> accountIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerRecordAiLogEntity item : records) {
            if (item.getMatchedCategoryId() != null) {
                categoryIds.add(item.getMatchedCategoryId());
            }
            if (item.getMatchedAccountId() != null) {
                accountIds.add(item.getMatchedAccountId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, LedgerCategoryEntity> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (LedgerCategoryEntity cat : categoryMapper.selectListByIds(categoryIds)) {
                categoryMap.put(cat.getId(), cat);
            }
        }
        Map<Long, LedgerAccountEntity> accountMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (LedgerAccountEntity acc : accountMapper.selectListByIds(accountIds)) {
                accountMap.put(acc.getId(), acc);
            }
        }
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerRecordAiLogEntity item : records) {
            LedgerCategoryEntity cat = categoryMap.get(item.getMatchedCategoryId());
            if (cat != null) {
                item.setMatchedCategoryName(cat.getCategoryName());
            }
            LedgerAccountEntity acc = accountMap.get(item.getMatchedAccountId());
            if (acc != null) {
                item.setMatchedAccountName(acc.getAccountName());
                item.setMatchedAccountThemeColor(acc.getThemeColor());
            }
            if (item.getLedgerId() != null) {
                item.setLedgerShortName(shortNameMap.get(item.getLedgerId()));
            }
        }
    }

    private LedgerRecordAiLogEntity findRecordForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedRecords(operatorId).eq(LedgerRecordAiLogEntity::getId, id);
        LedgerRecordAiLogEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("AI 识图记账记录不存在", 404);
        }
        return entity;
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
        return QueryWrapper.create().eq(LedgerRecordAiLogEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedRecords(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeRecords();
        dataScopeHelper.applyUserScope(query, userId, LedgerRecordAiLogEntity::getUserId, LedgerRecordAiLogEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerRecordAiLogQueryForm form, boolean applyTabFilters) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedRecords(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerRecordAiLogEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateDirection(form.getDirection());
            validateRecognizeStatus(form.getRecognizeStatus());

            query.eq(LedgerRecordAiLogEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerRecordAiLogEntity::getDirection, form.getDirection(), form.getDirection() != null)
                .eq(LedgerRecordAiLogEntity::getMatchedCategoryId, form.getMatchedCategoryId(),
                    form.getMatchedCategoryId() != null)
                .eq(LedgerRecordAiLogEntity::getMatchedAccountId, form.getMatchedAccountId(),
                    form.getMatchedAccountId() != null)
                .eq(LedgerRecordAiLogEntity::getRecordId, form.getRecordId(), form.getRecordId() != null);

            if (applyTabFilters) {
                query.eq(LedgerRecordAiLogEntity::getRecognizeStatus, form.getRecognizeStatus(),
                        form.getRecognizeStatus() != null)
                    .eq(LedgerRecordAiLogEntity::getIsAdopted, form.getIsAdopted(), form.getIsAdopted() != null);
            }

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerRecordAiLogEntity::getMerchantName, kw)
                        .or(LedgerRecordAiLogEntity::getRecognizedCategoryName).like(kw)
                        .or(LedgerRecordAiLogEntity::getRecognizedAccountName).like(kw)
                        .or(LedgerRecordAiLogEntity::getRecognizedRemark).like(kw)
                        .or(LedgerRecordAiLogEntity::getModelName).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerRecordAiLogQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "recognizedAmount" -> query.orderBy(LedgerRecordAiLogEntity::getRecognizedAmount, asc);
                case "recognizedDate" -> query.orderBy(LedgerRecordAiLogEntity::getRecognizedDate, asc);
                case "confidence" -> query.orderBy(LedgerRecordAiLogEntity::getConfidence, asc);
                case "recognizeStatus" -> query.orderBy(LedgerRecordAiLogEntity::getRecognizeStatus, asc);
                case "costMs" -> query.orderBy(LedgerRecordAiLogEntity::getCostMs, asc);
                case "createdAt" -> query.orderBy(LedgerRecordAiLogEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerRecordAiLogEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerRecordAiLogEntity::getId, asc);
                default -> query.orderBy(LedgerRecordAiLogEntity::getCreatedAt, false);
            }
            query.orderBy(LedgerRecordAiLogEntity::getId, false);
            return;
        }
        query.orderBy(LedgerRecordAiLogEntity::getCreatedAt, false)
            .orderBy(LedgerRecordAiLogEntity::getId, false);
    }

    private LedgerRecordAiLogEntity validatedChanges(LedgerRecordAiLogForm form, boolean creating) {
        LedgerRecordAiLogEntity changes = new LedgerRecordAiLogEntity();
        BeanUtils.copyProperties(form, changes);

        if (Boolean.TRUE.equals(form.getIsAdopted()) || form.getRecordId() != null) {
            throw new HpwtopException("请通过保存记账操作生成关联流水和采纳状态", 400);
        }
        changes.setIsAdopted(null);
        changes.setRecordId(null);

        validateLedgerId(changes.getLedgerId());
        validateDirection(changes.getDirection());
        validateRecognizeStatus(changes.getRecognizeStatus());

        if (creating && !StringUtils.hasText(changes.getImageUrl())) {
            throw new HpwtopException("账单/小票图片 URL 必填", 400);
        }
        if (changes.getImageUrl() != null) {
            String url = changes.getImageUrl().strip();
            if (url.isEmpty()) {
                throw new HpwtopException("账单/小票图片 URL 不能为空", 400);
            }
            validateLength(url, 500, "图片 URL");
            changes.setImageUrl(url);
        }
        if (changes.getRecognizedAmount() != null) {
            validateAmount(changes.getRecognizedAmount(), "识别金额");
        }
        if (changes.getCurrencyCode() != null) {
            String currency = changes.getCurrencyCode().strip().toUpperCase(Locale.ROOT);
            validateLength(currency, 8, "币种代码");
            changes.setCurrencyCode(currency.isEmpty() ? null : currency);
        }
        if (changes.getRecognizedCategoryName() != null) {
            String name = changes.getRecognizedCategoryName().strip();
            validateLength(name, 64, "识别分类名称");
            changes.setRecognizedCategoryName(name);
        }
        if (changes.getRecognizedAccountName() != null) {
            String name = changes.getRecognizedAccountName().strip();
            validateLength(name, 64, "识别账户名称");
            changes.setRecognizedAccountName(name);
        }
        if (changes.getMerchantName() != null) {
            String name = changes.getMerchantName().strip();
            validateLength(name, 100, "商家名称");
            changes.setMerchantName(name);
        }
        if (changes.getRecognizedRemark() != null) {
            String remark = changes.getRecognizedRemark().strip();
            validateLength(remark, 255, "备注摘要");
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
        if (changes.getMatchedCategoryId() != null && changes.getMatchedCategoryId() <= 0) {
            throw new HpwtopException("匹配分类 ID 无效", 400);
        }
        if (changes.getMatchedAccountId() != null && changes.getMatchedAccountId() <= 0) {
            throw new HpwtopException("匹配账户 ID 无效", 400);
        }
        if (changes.getRecordId() != null && changes.getRecordId() <= 0) {
            throw new HpwtopException("关联记账流水 ID 无效", 400);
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

    private void validateDirection(Integer direction) {
        if (direction != null && !DIRECTIONS.contains(direction)) {
            throw new HpwtopException("收支方向必须为 1（支出）或 2（收入）", 400);
        }
    }

    private void validateRecognizeStatus(Integer status) {
        if (status != null && !RECOGNIZE_STATUSES.contains(status)) {
            throw new HpwtopException("识别状态必须为 0（识别中）、1（成功）或 2（失败）", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
