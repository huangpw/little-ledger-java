package com.hpwtop.modules.ledger.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hpwtop.modules.ledger.mapper.LedgerAccountTypeMapper;
import com.hpwtop.modules.ledger.model.entity.LedgerAccountTypeEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeForm;
import com.hpwtop.modules.ledger.model.form.LedgerAccountTypeQueryForm;
import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.mybatis.FlexConfiguration;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class LedgerAccountTypeServiceImplTest {
    @BeforeAll
    static void initializeMapperMetadata() {
        if (FlexGlobalConfig.getDefaultConfig().getConfiguration() == null) {
            FlexConfiguration configuration = new FlexConfiguration();
            configuration.setEnvironment(new Environment("account-type-test",
                new JdbcTransactionFactory(), mock(DataSource.class)));
            FlexGlobalConfig.getDefaultConfig().setConfiguration(configuration);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @NullSource
    void createsWithRequestedSystemPresetFlag(Boolean isSystem) {
        LedgerAccountTypeMapper mapper = mock(LedgerAccountTypeMapper.class);
        LedgerAccountTypeServiceImpl service = new LedgerAccountTypeServiceImpl(mapper);
        LedgerAccountTypeForm form = new LedgerAccountTypeForm();
        form.setTypeCode("TEST_ACCOUNT");
        form.setTypeName("测试账户");
        form.setParentId(0L);
        form.setIsSystem(isSystem);
        form.setIsPinned(isSystem);

        service.add(form, 1L);

        ArgumentCaptor<LedgerAccountTypeEntity> saved = ArgumentCaptor.forClass(LedgerAccountTypeEntity.class);
        verify(mapper).insertSelective(saved.capture());
        assertEquals(Boolean.TRUE.equals(isSystem), saved.getValue().getIsSystem());
        assertEquals(Boolean.TRUE.equals(isSystem), saved.getValue().getIsPinned());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @NullSource
    void updatesSystemPresetFlagWithoutOverridingAnOmittedValue(Boolean isSystem) {
        LedgerAccountTypeMapper mapper = mock(LedgerAccountTypeMapper.class);
        LedgerAccountTypeServiceImpl service = new LedgerAccountTypeServiceImpl(mapper);
        LedgerAccountTypeEntity current = new LedgerAccountTypeEntity();
        current.setId(10L);
        current.setParentId(0L);
        current.setIsSystem(true);
        when(mapper.selectOneByQuery(any())).thenReturn(current);
        LedgerAccountTypeForm form = new LedgerAccountTypeForm();
        form.setId(10L);
        form.setIsSystem(isSystem);
        form.setIsPinned(isSystem);

        service.update(form, 1L);

        ArgumentCaptor<LedgerAccountTypeEntity> saved = ArgumentCaptor.forClass(LedgerAccountTypeEntity.class);
        verify(mapper).update(saved.capture(), eq(true));
        assertEquals(isSystem, saved.getValue().getIsSystem());
        assertEquals(isSystem, saved.getValue().getIsPinned());
    }

    @Test
    void listsPinnedTypesBeforeSortOrderAndUserSelectedSort() {
        for (String order : new String[]{null, "sortOrder", "updatedAt"}) {
            LedgerAccountTypeMapper mapper = mock(LedgerAccountTypeMapper.class);
            LedgerAccountTypeServiceImpl service = new LedgerAccountTypeServiceImpl(mapper);
            LedgerAccountTypeQueryForm form = new LedgerAccountTypeQueryForm();
            form.setOrder(order);
            form.setSort("asc");

            service.list(form);

            ArgumentCaptor<QueryWrapper> query = ArgumentCaptor.forClass(QueryWrapper.class);
            verify(mapper).selectListByQuery(query.capture());
            String sql = query.getValue().toSQL().toLowerCase();
            int orderStart = sql.indexOf("order by");
            String ordering = sql.substring(orderStart);
            assertTrue(ordering.indexOf("is_pinned") < ordering.indexOf(
                "updatedAt".equals(order) ? "updated_at" : "sort_order"));
            assertTrue(ordering.matches("(?s).*is_pinned[^,]*desc.*"));
        }
    }
}
