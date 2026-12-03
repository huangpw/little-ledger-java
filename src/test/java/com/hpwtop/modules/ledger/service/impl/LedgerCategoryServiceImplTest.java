package com.hpwtop.modules.ledger.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import cn.hutool.extra.spring.SpringUtil;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.modules.ledger.mapper.LedgerCategoryMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerCategoryEntity;
import com.hpwtop.modules.ledger.model.form.LedgerCategoryForm;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.mybatis.FlexConfiguration;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.context.support.GenericApplicationContext;

class LedgerCategoryServiceImplTest {
    private LedgerCategoryMapper mapper;
    private DataScopeHelper scope;
    private LedgerCategoryServiceImpl service;
    private MockedStatic<HpwtopSecurityUtil> security;

    @BeforeAll
    static void initializeDependencies() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.registerBean(HpwtopCache.class, () -> mock(HpwtopCache.class));
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        if (FlexGlobalConfig.getDefaultConfig().getConfiguration() == null) {
            FlexConfiguration configuration = new FlexConfiguration();
            configuration.setEnvironment(new Environment("category-test",
                new JdbcTransactionFactory(), mock(DataSource.class)));
            FlexGlobalConfig.getDefaultConfig().setConfiguration(configuration);
        }
    }

    @BeforeEach
    void setUp() {
        security = mockStatic(HpwtopSecurityUtil.class);
        security.when(HpwtopSecurityUtil::getCurrentUserType).thenReturn(UserTypeEnum.ADMIN);
        mapper = mock(LedgerCategoryMapper.class);
        scope = mock(DataScopeHelper.class);
        when(scope.isAllDataScope()).thenReturn(true);
        service = new LedgerCategoryServiceImpl(mapper, scope);
    }

    @AfterEach
    void closeSecurityMock() {
        security.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @NullSource
    void createsWithRequestedPresetFlag(Boolean isSystem) {
        LedgerCategoryForm form = new LedgerCategoryForm();
        form.setCategoryName("测试分类");
        form.setDirection(1);
        form.setIsSystem(isSystem);

        service.add(1L, form);

        ArgumentCaptor<LedgerCategoryEntity> saved = ArgumentCaptor.forClass(LedgerCategoryEntity.class);
        verify(mapper).insertSelective(saved.capture());
        assertEquals(Boolean.TRUE.equals(isSystem), saved.getValue().getIsSystem());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @NullSource
    void updatesPresetFlagAndLeavesOmittedValueUnchanged(Boolean isSystem) {
        stubCurrentCategory(isSystem == null || !isSystem);
        LedgerCategoryForm form = new LedgerCategoryForm();
        form.setId(10L);
        form.setIsSystem(isSystem);

        service.update(1L, form);

        ArgumentCaptor<LedgerCategoryEntity> saved = ArgumentCaptor.forClass(LedgerCategoryEntity.class);
        verify(mapper).updateByQuery(saved.capture(), eq(true), any());
        assertEquals(isSystem, saved.getValue().getIsSystem());
    }

    @Test
    void restrictedAdminCannotCreatePreset() {
        when(scope.isAllDataScope()).thenReturn(false);
        LedgerCategoryForm form = new LedgerCategoryForm();
        form.setCategoryName("测试分类");
        form.setIsSystem(true);

        assertThrows(HpwtopException.class, () -> service.add(1L, form));
        verify(mapper, never()).insertSelective(any(LedgerCategoryEntity.class));
    }

    @Test
    void restrictedAdminCannotPromoteCategoryToPreset() {
        stubCurrentCategory(false);
        when(scope.isAllDataScope()).thenReturn(false);
        LedgerCategoryForm form = new LedgerCategoryForm();
        form.setId(10L);
        form.setIsSystem(true);

        assertThrows(HpwtopException.class, () -> service.update(1L, form));
        verify(mapper, never()).updateByQuery(any(LedgerCategoryEntity.class), eq(true), any());
    }

    private void stubCurrentCategory(boolean isSystem) {
        LedgerCategoryEntity current = new LedgerCategoryEntity();
        current.setId(10L);
        current.setUserId(0L);
        current.setLedgerId(0L);
        current.setParentId(0L);
        current.setDirection(1);
        current.setIsSystem(isSystem);
        when(mapper.selectOneByQuery(any())).thenReturn(current);
    }
}
