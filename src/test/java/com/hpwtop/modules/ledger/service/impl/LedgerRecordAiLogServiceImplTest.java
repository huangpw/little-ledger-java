package com.hpwtop.modules.ledger.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.hutool.extra.spring.SpringUtil;
import com.hpwtop.core.ai.AiModelService;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.*;
import com.hpwtop.modules.ledger.model.entity.*;
import com.hpwtop.modules.ledger.model.form.*;
import com.hpwtop.modules.ledger.service.LedgerRecordService;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.mybatis.FlexConfiguration;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.context.support.GenericApplicationContext;

class LedgerRecordAiLogServiceImplTest {
    private static GenericApplicationContext context;
    private MockedStatic<HpwtopSecurityUtil> security;
    private LedgerRecordAiLogMapper mapper;
    private LedgerAccountMapper accounts;
    private LedgerRecordService records;
    private LedgerRecordAiLogServiceImpl service;
    private LedgerRecordAiLogEntity draft;

    @BeforeAll
    static void initializeSecurityCache() {
        // Lambda queries cache table metadata; initialize type handlers before that cache is built.
        if (FlexGlobalConfig.getDefaultConfig().getConfiguration() == null) {
            FlexConfiguration configuration = new FlexConfiguration();
            configuration.setEnvironment(new Environment("ai-unit-test", new JdbcTransactionFactory(), mock(DataSource.class)));
            FlexGlobalConfig.getDefaultConfig().setConfiguration(configuration);
        }
        context = new GenericApplicationContext();
        context.registerBean(HpwtopCache.class, () -> mock(HpwtopCache.class));
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @AfterAll
    static void closeContext() {
        if (context != null) context.close();
    }

    @BeforeEach
    void setUp() {
        security = mockStatic(HpwtopSecurityUtil.class);
        security.when(HpwtopSecurityUtil::getCurrentUserType).thenReturn(UserTypeEnum.ADMIN);
        mapper = mock(LedgerRecordAiLogMapper.class);
        accounts = mock(LedgerAccountMapper.class);
        records = mock(LedgerRecordService.class);
        DataScopeHelper dataScopeHelper = mock(DataScopeHelper.class);
        when(dataScopeHelper.currentScope(any())).thenReturn(DataScopeContext.all(1L));
        when(dataScopeHelper.canAccessUser(any(), any())).thenReturn(true);
        service = new LedgerRecordAiLogServiceImpl(mapper, mock(LedgerCategoryMapper.class),
            accounts, mock(LedgerRecordMapper.class), records, mock(LedgerAiPromptMapper.class),
            mock(AiModelService.class), mock(SpaceInfoService.class), dataScopeHelper);
        draft = new LedgerRecordAiLogEntity();
        draft.setId(10L);
        draft.setUserId(20L);
        draft.setLedgerId(0L);
        draft.setDirection(1);
        draft.setRecognizedAmount(new BigDecimal("12.50"));
        draft.setCurrencyCode("CNY");
        draft.setMatchedCategoryId(30L);
        draft.setMatchedAccountId(40L);
        draft.setRecognizedDate(LocalDate.of(2026, 12, 3));
        draft.setRecognizedRemark("午餐");
        draft.setImageUrl("https://example.com/receipt.jpg");
        draft.setRecognizeStatus(1);
        draft.setIsAdopted(false);
        when(mapper.selectOneByQuery(any())).thenReturn(draft);
        LedgerAccountEntity account = new LedgerAccountEntity();
        account.setUserId(20L);
        account.setLedgerId(0L);
        account.setIsDeleted(false);
        when(accounts.selectOneById(40L)).thenReturn(account);
        when(records.add(anyLong(), any())).thenReturn(50L);
    }

    @AfterEach
    void closeSecurity() {
        security.close();
    }

    @Test
    void adoptsDraftThroughRecordServiceWithReceiptAndCategoryDefault() {
        assertEquals(50L, service.adopt(1L, 10L));
        ArgumentCaptor<LedgerRecordForm> form = ArgumentCaptor.forClass(LedgerRecordForm.class);
        verify(records).add(eq(1L), form.capture());
        assertEquals(new BigDecimal("12.50"), form.getValue().getAmount());
        assertEquals(20L, form.getValue().getUserId());
        assertEquals(30L, form.getValue().getCategoryId());
        assertEquals(40L, form.getValue().getAccountId());
        assertEquals("ai_ocr", form.getValue().getSourceType());
        assertEquals(List.of(draft.getImageUrl()), form.getValue().getAttachmentUrls());
        assertNull(form.getValue().getIncludeInTotal());
        assertEquals(OffsetDateTime.parse("2026-12-03T00:00:00+08:00"), form.getValue().getRecordTime());
        ArgumentCaptor<LedgerRecordAiLogEntity> update = ArgumentCaptor.forClass(LedgerRecordAiLogEntity.class);
        verify(mapper).updateByQuery(update.capture(), eq(true), any());
        assertEquals(50L, update.getValue().getRecordId());
        assertTrue(update.getValue().getIsAdopted());
        var order = inOrder(mapper, records);
        order.verify(mapper).selectOneByQuery(any());
        order.verify(mapper).lockRecord(10L);
        order.verify(mapper).selectOneByQuery(any());
        order.verify(records).add(eq(1L), any());
        order.verify(mapper).updateByQuery(any(), eq(true), any());
    }

    @Test
    void preservesExplicitFalseAndConvertsUtcTimeToBusinessDate() {
        draft.setIncludeInTotal(false);
        draft.setRecognizedTime(OffsetDateTime.parse("2026-12-02T18:30:00Z"));
        service.adopt(1L, 10L);
        ArgumentCaptor<LedgerRecordForm> form = ArgumentCaptor.forClass(LedgerRecordForm.class);
        verify(records).add(eq(1L), form.capture());
        assertFalse(form.getValue().getIncludeInTotal());
        assertEquals(LocalDate.of(2026, 12, 3), form.getValue().getRecordDate());
        assertEquals(OffsetDateTime.parse("2026-12-03T02:30:00+08:00"), form.getValue().getRecordTime());
    }

    @Test
    void rereadsAfterLockAndReturnsExistingRecordForRepeatedRequests() {
        LedgerRecordAiLogEntity adopted = new LedgerRecordAiLogEntity();
        adopted.setRecordId(99L);
        adopted.setIsAdopted(true);
        when(mapper.selectOneByQuery(any())).thenReturn(draft, adopted);
        assertEquals(99L, service.adopt(1L, 10L));
        verify(mapper).lockRecord(10L);
        verifyNoInteractions(records);
        verify(mapper, never()).updateByQuery(any(), anyBoolean(), any());
    }

    @Test
    void doesNotMarkAdoptedWhenRecordCreationFails() {
        when(records.add(anyLong(), any())).thenThrow(new HpwtopException("资金不足", 400));
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        verify(mapper, never()).updateByQuery(any(), anyBoolean(), any());
    }

    @Test
    void rejectsAnAccountOwnedByAnotherUserEvenForAdmin() {
        LedgerAccountEntity other = new LedgerAccountEntity();
        other.setUserId(999L);
        other.setLedgerId(0L);
        when(accounts.selectOneById(40L)).thenReturn(other);
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        verifyNoInteractions(records);
    }

    @Test
    void rejectsMissingDateAndConflictingDate() {
        draft.setRecognizedDate(null);
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        draft.setRecognizedDate(LocalDate.of(2026, 12, 1));
        draft.setRecognizedTime(OffsetDateTime.parse("2026-12-03T02:30:00+08:00"));
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        verifyNoInteractions(records);
    }

    @Test
    void rejectsUnfinishedRecognitionAndInvalidAdoptedState() {
        draft.setRecognizeStatus(2);
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        draft.setRecognizeStatus(1);
        draft.setIsAdopted(true);
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        verifyNoInteractions(records);
    }

    @Test
    void rejectsAccessBeforeTakingLock() {
        when(mapper.selectOneByQuery(any())).thenReturn(null);
        assertThrows(HpwtopException.class, () -> service.adopt(1L, 10L));
        verify(mapper, never()).lockRecord(anyLong());
        verifyNoInteractions(records);
    }

    @Test
    void rejectsManualAdoptionAndEditsOfAdoptedDraft() {
        LedgerRecordAiLogForm form = new LedgerRecordAiLogForm();
        form.setImageUrl(draft.getImageUrl());
        form.setRecordId(50L);
        assertThrows(HpwtopException.class, () -> service.add(1L, form));
        form.setRecordId(null);
        form.setId(10L);
        draft.setIsAdopted(true);
        draft.setRecordId(50L);
        assertThrows(HpwtopException.class, () -> service.update(1L, form));
        verify(mapper, never()).updateByQuery(any(), anyBoolean(), any());
    }

    @Test
    void canResetIncludeInTotalToCategoryDefault() {
        LedgerRecordAiLogForm form = new LedgerRecordAiLogForm();
        form.setId(10L);
        form.setIncludeInTotal(null);
        service.update(1L, form);
        ArgumentCaptor<LedgerRecordAiLogEntity> patch = ArgumentCaptor.forClass(LedgerRecordAiLogEntity.class);
        verify(mapper).updateByQuery(patch.capture(), eq(true), any());
        assertNull(patch.getValue().getIncludeInTotal());
    }
}
