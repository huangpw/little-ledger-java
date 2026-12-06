package com.hpwtop.modules.ledger.service.impl;

import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.request.PageResult;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.base.mapper.sys.BaseSysUserMapper;
import com.hpwtop.modules.ledger.mapper.LedgerReminderMapper;
import com.hpwtop.modules.user.mapper.UserInfoMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerReminderEntity;
import com.hpwtop.modules.ledger.model.form.LedgerReminderForm;
import com.hpwtop.modules.ledger.model.form.LedgerReminderQueryForm;
import com.hpwtop.modules.ledger.service.LedgerReminderService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.util.UpdateEntity;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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
public class LedgerReminderServiceImpl implements LedgerReminderService {
    private static final long DEFAULT_LEDGER_ID = 0L;
    private static final LocalTime DEFAULT_REMIND_TIME = LocalTime.of(21, 30);
    private static final LocalTime DEFAULT_WEEKEND_REMIND_TIME = LocalTime.of(22, 0);
    private static final String DEFAULT_TIMEZONE = "Asia/Shanghai";
    private static final String DEFAULT_REPEAT_MODE = "daily";
    private static final String DEFAULT_REPEAT_DAYS = "1,2,3,4,5,6,7";
    private static final String DEFAULT_SOUND_CODE = "water_drop";
    private static final String DEFAULT_NOTIFY_TITLE = "今天有值得记录的美好生活吗?";
    private static final String DEFAULT_NOTIFY_CONTENT = "轻触开启，用 10 秒记下今日的咖啡与微风。";

    private static final Set<String> REPEAT_MODES = Set.of("daily", "workdays", "weekends", "custom");
    private static final Set<String> SOUND_CODES = Set.of(
        "water_drop", "spring_stone", "forest_breeze", "vibrate_only");

    private final LedgerReminderMapper mapper;
    private final DataScopeHelper dataScopeHelper;
    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;
    @Autowired(required = false)
    private BaseSysUserMapper sysUserMapper;
    @Autowired(required = false)
    private UserInfoMapper userInfoMapper;

    @Override
    @Transactional
    public Long add(Long operatorId, LedgerReminderForm form) {
        requireUser(operatorId);
        if (form == null) {
            throw new HpwtopException("请求参数不能为空", 400);
        }

        LedgerReminderEntity entity = validatedChanges(form);
        boolean admin = isAdminUser();
        long ownerUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : operatorId;
        dataScopeHelper.assertCanAccessUser(operatorId, ownerUserId);
        long ledgerId = entity.getLedgerId() != null ? entity.getLedgerId() : DEFAULT_LEDGER_ID;

        ensureUniqueUserLedger(ownerUserId, ledgerId, null);

        if (entity.getIsEnabled() == null) {
            entity.setIsEnabled(true);
        }
        if (entity.getRemindTime() == null) {
            entity.setRemindTime(DEFAULT_REMIND_TIME);
        }
        if (!StringUtils.hasText(entity.getTimezone())) {
            entity.setTimezone(DEFAULT_TIMEZONE);
        }
        String repeatMode = StringUtils.hasText(entity.getRepeatMode())
            ? entity.getRepeatMode()
            : DEFAULT_REPEAT_MODE;
        entity.setRepeatMode(repeatMode);
        entity.setRepeatDays(resolveRepeatDays(repeatMode, entity.getRepeatDays()));

        if (entity.getSmartSkipRecorded() == null) {
            entity.setSmartSkipRecorded(true);
        }
        if (entity.getWeekendLightMode() == null) {
            entity.setWeekendLightMode(true);
        }
        if (entity.getWeekendRemindTime() == null) {
            entity.setWeekendRemindTime(DEFAULT_WEEKEND_REMIND_TIME);
        }
        if (!StringUtils.hasText(entity.getSoundCode())) {
            entity.setSoundCode(DEFAULT_SOUND_CODE);
        }
        if (entity.getHapticEnabled() == null) {
            entity.setHapticEnabled(true);
        }
        if (!StringUtils.hasText(entity.getNotifyTitle())) {
            entity.setNotifyTitle(DEFAULT_NOTIFY_TITLE);
        }
        if (!StringUtils.hasText(entity.getNotifyContent())) {
            entity.setNotifyContent(DEFAULT_NOTIFY_CONTENT);
        }
        if (entity.getFollowSleepFocus() == null) {
            entity.setFollowSleepFocus(true);
        }
        if (entity.getVacationEnabled() == null) {
            entity.setVacationEnabled(false);
        }
        if (!Boolean.TRUE.equals(entity.getVacationEnabled())) {
            entity.setVacationStartDate(null);
            entity.setVacationEndDate(null);
        }
        validateVacationDates(entity.getVacationStartDate(), entity.getVacationEndDate());

        entity.setId(null);
        entity.setUserId(ownerUserId);
        entity.setLedgerId(ledgerId);
        entity.setIsDeleted(false);
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        mapper.insertSelective(entity);
        return entity.getId();
    }

    @Override
    @Transactional
    public void update(Long operatorId, LedgerReminderForm form) {
        requireUser(operatorId);
        if (form == null || form.getId() == null || form.getId() <= 0) {
            throw new HpwtopException("记账提醒 ID 无效", 400);
        }

        LedgerReminderEntity changes = validatedChanges(form);
        boolean admin = isAdminUser();
        LedgerReminderEntity current = findReminderForAccess(changes.getId(), operatorId, admin);

        long targetUserId = (admin && form.getUserId() != null && form.getUserId() > 0)
            ? form.getUserId()
            : current.getUserId();
        dataScopeHelper.assertCanAccessUser(operatorId, targetUserId);
        long targetLedgerId = changes.getLedgerId() != null ? changes.getLedgerId() : current.getLedgerId();
        ensureUniqueUserLedger(targetUserId, targetLedgerId, current.getId());

        if (changes.getRepeatMode() != null || changes.getRepeatDays() != null) {
            String effectiveMode = StringUtils.hasText(changes.getRepeatMode())
                ? changes.getRepeatMode()
                : (StringUtils.hasText(current.getRepeatMode()) ? current.getRepeatMode() : DEFAULT_REPEAT_MODE);
            changes.setRepeatMode(effectiveMode);
            changes.setRepeatDays(resolveRepeatDays(
                effectiveMode,
                changes.getRepeatDays() != null ? changes.getRepeatDays() : current.getRepeatDays()));
        }

        boolean nextVacationEnabled = changes.getVacationEnabled() != null
            ? changes.getVacationEnabled()
            : Boolean.TRUE.equals(current.getVacationEnabled());
        LocalDate nextStart = changes.getVacationStartDate() != null
            ? changes.getVacationStartDate()
            : current.getVacationStartDate();
        LocalDate nextEnd = changes.getVacationEndDate() != null
            ? changes.getVacationEndDate()
            : current.getVacationEndDate();
        if (nextVacationEnabled) {
            validateVacationDates(nextStart, nextEnd);
        }

        changes.setUserId(admin && form.getUserId() != null && form.getUserId() > 0 ? targetUserId : null);
        changes.setUpdatedBy(operatorId);

        LedgerReminderEntity patch = UpdateEntity.ofNotNull(changes);
        if (changes.getVacationEnabled() != null && !changes.getVacationEnabled()) {
            patch.setVacationStartDate(null);
            patch.setVacationEndDate(null);
        }
        mapper.updateByQuery(patch, true, activeReminders().eq(LedgerReminderEntity::getId, current.getId()));
    }

    @Override
    @Transactional
    public void delete(Long operatorId, List<Long> ids) {
        requireUser(operatorId);
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new HpwtopException("ids 必须包含有效的记账提醒 ID", 400);
        }
        Set<Long> targetIds = new HashSet<>(ids);
        QueryWrapper targetQuery = scopedReminders(operatorId).in(LedgerReminderEntity::getId, targetIds);

        List<LedgerReminderEntity> targets = mapper.selectListByQuery(targetQuery);
        if (targets.size() != targetIds.size()) {
            throw new HpwtopException("部分记账提醒配置不存在", 404);
        }

        LedgerReminderEntity changes = new LedgerReminderEntity();
        changes.setIsDeleted(true);
        changes.setUpdatedBy(operatorId);
        mapper.updateByQuery(changes, true, targetQuery);
    }

    @Override
    public LedgerReminderEntity info(Long operatorId, Long id) {
        requireUser(operatorId);
        if (id == null || id <= 0) {
            throw new HpwtopException("记账提醒 ID 无效", 400);
        }
        LedgerReminderEntity entity = findReminderForAccess(id, operatorId, isAdminUser());
        populateDetails(List.of(entity));
        return entity;
    }

    @Override
    public List<LedgerReminderEntity> list(Long operatorId, LedgerReminderQueryForm form) {
        List<LedgerReminderEntity> records = mapper.selectListByQuery(listQuery(operatorId, form));
        populateDetails(records);
        return records;
    }

    @Override
    public PageResult<LedgerReminderEntity> page(Long operatorId, LedgerReminderQueryForm form) {
        int page = form == null || form.getPage() == null ? 1 : form.getPage();
        int size = form == null || form.getSize() == null ? 20 : form.getSize();
        if (page < 1 || size < 1) {
            throw new HpwtopException("页码和每页条数必须大于 0", 400);
        }
        Page<LedgerReminderEntity> result = mapper.paginate(page, size, listQuery(operatorId, form));
        populateDetails(result.getRecords());
        return PageResult.of(result);
    }

    private void populateDetails(List<LedgerReminderEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> ledgerIds = new HashSet<>();
        for (LedgerReminderEntity item : records) {
            if (item.getUserId() != null && item.getUserId() > 0) {
                userIds.add(item.getUserId());
            }
            if (item.getLedgerId() != null && item.getLedgerId() > 0) {
                ledgerIds.add(item.getLedgerId());
            }
        }
        Map<Long, String> userNameMap = LedgerBookLookup.resolveUserNames(sysUserMapper, userInfoMapper, userIds);
        Map<Long, String> shortNameMap = LedgerBookLookup.resolveShortNames(jdbcTemplate, ledgerIds);
        for (LedgerReminderEntity item : records) {
            if (item.getUserId() != null) {
                item.setUserName(userNameMap.get(item.getUserId()));
            }
            if (item.getLedgerId() != null) {
                item.setLedgerShortName(shortNameMap.get(item.getLedgerId()));
            }
        }
    }

    private void ensureUniqueUserLedger(Long userId, Long ledgerId, Long excludeId) {
        QueryWrapper query = activeReminders()
            .eq(LedgerReminderEntity::getUserId, userId)
            .eq(LedgerReminderEntity::getLedgerId, ledgerId);
        if (excludeId != null) {
            query.ne(LedgerReminderEntity::getId, excludeId);
        }
        if (mapper.selectCountByQuery(query) > 0) {
            throw new HpwtopException("该用户在此账本下已存在记账提醒配置", 409);
        }
    }

    private LedgerReminderEntity findReminderForAccess(Long id, Long operatorId, boolean admin) {
        QueryWrapper query = scopedReminders(operatorId).eq(LedgerReminderEntity::getId, id);
        LedgerReminderEntity entity = mapper.selectOneByQuery(query);
        if (entity == null) {
            throw new HpwtopException("记账提醒配置不存在", 404);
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

    private QueryWrapper activeReminders() {
        return QueryWrapper.create().eq(LedgerReminderEntity::getIsDeleted, false);
    }

    private QueryWrapper scopedReminders(Long userId) {
        requireUser(userId);
        QueryWrapper query = activeReminders();
        dataScopeHelper.applyUserScope(query, userId, LedgerReminderEntity::getUserId, LedgerReminderEntity::getId);
        return query;
    }

    private QueryWrapper listQuery(Long operatorId, LedgerReminderQueryForm form) {
        requireUser(operatorId);
        boolean admin = isAdminUser();
        QueryWrapper query = scopedReminders(operatorId);

        if (form != null) {
            if (admin && form.getUserId() != null) {
                if (form.getUserId() <= 0) {
                    throw new HpwtopException("用户 ID 无效", 400);
                }
                query.eq(LedgerReminderEntity::getUserId, form.getUserId());
            }
            validateLedgerId(form.getLedgerId());
            validateRepeatMode(form.getRepeatMode());
            validateSoundCode(form.getSoundCode());

            query.eq(LedgerReminderEntity::getLedgerId, form.getLedgerId(), form.getLedgerId() != null)
                .eq(LedgerReminderEntity::getIsEnabled, form.getIsEnabled(), form.getIsEnabled() != null)
                .eq(LedgerReminderEntity::getRepeatMode,
                    StringUtils.hasText(form.getRepeatMode()) ? form.getRepeatMode().strip() : null,
                    StringUtils.hasText(form.getRepeatMode()))
                .eq(LedgerReminderEntity::getSoundCode,
                    StringUtils.hasText(form.getSoundCode()) ? form.getSoundCode().strip() : null,
                    StringUtils.hasText(form.getSoundCode()))
                .eq(LedgerReminderEntity::getVacationEnabled, form.getVacationEnabled(),
                    form.getVacationEnabled() != null);

            if (StringUtils.hasText(form.getKeyWord())) {
                String kw = form.getKeyWord().strip();
                query.and(w -> {
                    w.like(LedgerReminderEntity::getNotifyTitle, kw)
                        .or(LedgerReminderEntity::getNotifyContent).like(kw)
                        .or(LedgerReminderEntity::getTimezone).like(kw);
                });
            }
        }
        applyOrder(query, form);
        return query;
    }

    private void applyOrder(QueryWrapper query, LedgerReminderQueryForm form) {
        if (form != null && StringUtils.hasText(form.getOrder())) {
            boolean asc = !"desc".equalsIgnoreCase(form.getSort());
            switch (form.getOrder()) {
                case "userId" -> query.orderBy(LedgerReminderEntity::getUserId, asc);
                case "ledgerId" -> query.orderBy(LedgerReminderEntity::getLedgerId, asc);
                case "remindTime" -> query.orderBy(LedgerReminderEntity::getRemindTime, asc);
                case "isEnabled" -> query.orderBy(LedgerReminderEntity::getIsEnabled, asc);
                case "lastNotifiedAt" -> query.orderBy(LedgerReminderEntity::getLastNotifiedAt, asc);
                case "createdAt" -> query.orderBy(LedgerReminderEntity::getCreatedAt, asc);
                case "updatedAt" -> query.orderBy(LedgerReminderEntity::getUpdatedAt, asc);
                case "id" -> query.orderBy(LedgerReminderEntity::getId, asc);
                default -> query.orderBy(LedgerReminderEntity::getUpdatedAt, false);
            }
            query.orderBy(LedgerReminderEntity::getId, false);
            return;
        }
        query.orderBy(LedgerReminderEntity::getUpdatedAt, false)
            .orderBy(LedgerReminderEntity::getId, false);
    }

    private LedgerReminderEntity validatedChanges(LedgerReminderForm form) {
        LedgerReminderEntity changes = new LedgerReminderEntity();
        BeanUtils.copyProperties(form, changes);
        validateLedgerId(changes.getLedgerId());
        validateRepeatMode(changes.getRepeatMode());
        validateSoundCode(changes.getSoundCode());

        if (changes.getRepeatMode() != null) {
            changes.setRepeatMode(StringUtils.hasText(changes.getRepeatMode())
                ? changes.getRepeatMode().strip() : null);
        }
        if (changes.getSoundCode() != null) {
            changes.setSoundCode(StringUtils.hasText(changes.getSoundCode())
                ? changes.getSoundCode().strip() : null);
        }
        if (changes.getTimezone() != null) {
            String tz = changes.getTimezone().strip();
            validateLength(tz, 64, "用户时区");
            changes.setTimezone(tz.isEmpty() ? null : tz);
        }
        if (changes.getNotifyTitle() != null) {
            String title = changes.getNotifyTitle().strip();
            validateLength(title, 64, "通知标题");
            changes.setNotifyTitle(title.isEmpty() ? null : title);
        }
        if (changes.getNotifyContent() != null) {
            String content = changes.getNotifyContent().strip();
            validateLength(content, 200, "通知正文");
            changes.setNotifyContent(content.isEmpty() ? null : content);
        }
        validateVacationDates(changes.getVacationStartDate(), changes.getVacationEndDate());
        return changes;
    }

    private String resolveRepeatDays(String repeatMode, String rawDays) {
        return switch (repeatMode) {
            case "daily" -> DEFAULT_REPEAT_DAYS;
            case "workdays" -> "1,2,3,4,5";
            case "weekends" -> "6,7";
            case "custom" -> normalizeCustomDays(rawDays);
            default -> throw new HpwtopException("重复模式无效", 400);
        };
    }

    private String normalizeCustomDays(String rawDays) {
        if (!StringUtils.hasText(rawDays)) {
            throw new HpwtopException("自定义重复周期时必须至少选择一天", 400);
        }
        TreeSet<Integer> days = new TreeSet<>();
        for (String part : rawDays.split(",")) {
            String token = part.strip();
            if (token.isEmpty()) {
                continue;
            }
            int day;
            try {
                day = Integer.parseInt(token);
            } catch (NumberFormatException ex) {
                throw new HpwtopException("生效星期必须为 1~7 的数字（逗号分隔）", 400);
            }
            if (day < 1 || day > 7) {
                throw new HpwtopException("生效星期范围必须为 1（周一）~ 7（周日）", 400);
            }
            days.add(day);
        }
        if (days.isEmpty()) {
            throw new HpwtopException("自定义重复周期时必须至少选择一天", 400);
        }
        return days.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private void validateVacationDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new HpwtopException("休假结束日期不能早于开始日期", 400);
        }
    }

    private void validateLedgerId(Long ledgerId) {
        if (ledgerId != null && ledgerId < DEFAULT_LEDGER_ID) {
            throw new HpwtopException("账本 ID 无效", 400);
        }
    }

    private void validateRepeatMode(String repeatMode) {
        if (StringUtils.hasText(repeatMode) && !REPEAT_MODES.contains(repeatMode.strip())) {
            throw new HpwtopException("重复模式必须为 daily、workdays、weekends 或 custom", 400);
        }
    }

    private void validateSoundCode(String soundCode) {
        if (StringUtils.hasText(soundCode) && !SOUND_CODES.contains(soundCode.strip())) {
            throw new HpwtopException(
                "提示音必须为 water_drop、spring_stone、forest_breeze 或 vibrate_only", 400);
        }
    }

    private void validateLength(String value, int maxLength, String label) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new HpwtopException(label + "不能超过 " + maxLength + " 个字符", 400);
        }
    }
}
