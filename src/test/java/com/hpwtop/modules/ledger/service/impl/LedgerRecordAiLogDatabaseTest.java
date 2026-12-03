package com.hpwtop.modules.ledger.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.hutool.extra.spring.SpringUtil;
import com.hpwtop.core.cache.HpwtopCache;
import com.hpwtop.core.ai.AiModelService;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.security.DataScopeContext;
import com.hpwtop.core.security.DataScopeHelper;
import com.hpwtop.core.util.HpwtopSecurityUtil;
import com.hpwtop.core.util.SpringContextUtils;
import com.hpwtop.modules.ledger.mapper.*;
import com.hpwtop.modules.ledger.model.entity.LedgerRecordAiLogEntity;
import com.hpwtop.modules.ledger.model.form.LedgerRecordAiLogForm;
import com.hpwtop.modules.ledger.service.LedgerRecordAiLogService;
import com.hpwtop.modules.ledger.service.LedgerRecordService;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.mybatisflex.core.mybatis.FlexConfiguration;
import com.mybatisflex.core.datasource.FlexDataSource;
import com.mybatisflex.spring.FlexSqlSessionFactoryBean;
import com.mybatisflex.spring.FlexTransactionManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import javax.sql.DataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.MockedStatic;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

/** Opt-in PostgreSQL checks: LEDGER_DB_TEST_URL, LEDGER_DB_TEST_USER, LEDGER_DB_TEST_PASSWORD. */
@SpringJUnitConfig(LedgerRecordAiLogDatabaseTest.Config.class)
@TestPropertySource(properties = {"spring.cache.type=caffeine", "hpwtop.cacheName=ai-test"})
@EnabledIfEnvironmentVariable(named = "LEDGER_DB_TEST_URL", matches = "jdbc:postgresql:.*")
class LedgerRecordAiLogDatabaseTest {
    @Autowired ApplicationContext context;
    @Autowired DataSource dataSource;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired LedgerRecordAiLogService service;
    @Autowired LedgerRecordAiLogMapper mapper;
    private JdbcTemplate jdbc;
    private MockedStatic<HpwtopSecurityUtil> security;

    @BeforeEach
    void setUp() {
        new SpringUtil().setApplicationContext(context);
        new SpringContextUtils().setApplicationContext(context);
        security = mockStatic(HpwtopSecurityUtil.class);
        security.when(HpwtopSecurityUtil::getCurrentUserType).thenReturn(UserTypeEnum.ADMIN);
        jdbc = new JdbcTemplate(dataSource);
    }

    @AfterEach
    void tearDown() {
        reset(mapper);
        security.close();
    }

    private Map<String, Object> fixtureAccount() {
        return jdbc.queryForMap("""
            SELECT a.id AS account_id, a.user_id, a.ledger_id, a.currency_code,
                   c.id AS category_id, c.direction, c.include_in_total AS category_include
            FROM ledger_account a JOIN ledger_category c ON c.user_id IN (0, a.user_id)
            WHERE a.is_deleted = FALSE AND a.status = 1 AND c.is_deleted = FALSE
              AND c.status = 1 AND c.is_selectable = TRUE
            ORDER BY a.id, c.id LIMIT 1
            """);
    }

    private Long createDraft(Map<String, Object> fixture, Boolean include) {
        LedgerRecordAiLogForm form = new LedgerRecordAiLogForm();
        form.setUserId(((Number) fixture.get("user_id")).longValue());
        form.setLedgerId(((Number) fixture.get("ledger_id")).longValue());
        form.setImageUrl("https://example.com/ai-adoption-test.jpg");
        form.setDirection(((Number) fixture.get("direction")).intValue());
        form.setRecognizedAmount(new BigDecimal("0.01"));
        form.setCurrencyCode((String) fixture.get("currency_code"));
        form.setMatchedCategoryId(((Number) fixture.get("category_id")).longValue());
        form.setMatchedAccountId(((Number) fixture.get("account_id")).longValue());
        form.setRecognizedDate(LocalDate.of(2026, 12, 3));
        form.setRecognizeStatus(1);
        form.setIncludeInTotal(include);
        return service.add(1L, form);
    }

    @Test
    void persistsDefaultsOverridesReceiptAndOnlyOneBalanceChange() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            Map<String, Object> fixture = fixtureAccount();
            Long accountId = ((Number) fixture.get("account_id")).longValue();
            BigDecimal before = jdbc.queryForObject("SELECT current_balance FROM ledger_account WHERE id=?",
                BigDecimal.class, accountId);
            for (Boolean include : new Boolean[]{null, false, true}) {
                Long draftId = createDraft(fixture, include);
                Long recordId = service.adopt(1L, draftId);
                assertEquals(recordId, service.adopt(1L, draftId));
                Map<String, Object> record = jdbc.queryForMap("SELECT * FROM ledger_record WHERE id=?", recordId);
                assertEquals("ai_ocr", record.get("source_type"));
                assertEquals(include == null ? fixture.get("category_include") : include, record.get("include_in_total"));
                assertTrue(record.get("attachment_urls").toString().contains("ai-adoption-test.jpg"));
                assertEquals(LocalDate.of(2026, 12, 3), ((java.sql.Date) record.get("record_date")).toLocalDate());
                assertEquals(recordId, jdbc.queryForObject("SELECT record_id FROM ledger_record_ai_log WHERE id=?",
                    Long.class, draftId));
                assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT is_adopted FROM ledger_record_ai_log WHERE id=?",
                    Boolean.class, draftId));
            }
            BigDecimal delta = new BigDecimal("0.03");
            if (((Number) fixture.get("direction")).intValue() == 1) delta = delta.negate();
            assertEquals(0, before.add(delta).compareTo(jdbc.queryForObject(
                "SELECT current_balance FROM ledger_account WHERE id=?", BigDecimal.class, accountId)));
            Long resetDraft = createDraft(fixture, true);
            LedgerRecordAiLogForm reset = new LedgerRecordAiLogForm();
            reset.setId(resetDraft);
            reset.setIncludeInTotal(null);
            reset.setMatchedCategoryId(((Number) fixture.get("category_id")).longValue());
            reset.setMatchedAccountId(accountId);
            service.update(1L, reset);
            assertNull(jdbc.queryForObject("SELECT include_in_total FROM ledger_record_ai_log WHERE id=?",
                Boolean.class, resetDraft));
            status.setRollbackOnly();
        });
    }

    @Test
    void rollsBackRecordAndBalanceWhenAdoptionUpdateFails() {
        Map<String, Object> fixture = fixtureAccount();
        Long accountId = ((Number) fixture.get("account_id")).longValue();
        Long draftId = createDraft(fixture, null);
        BigDecimal before = jdbc.queryForObject("SELECT current_balance FROM ledger_account WHERE id=?",
            BigDecimal.class, accountId);
        Long countBefore = jdbc.queryForObject("SELECT count(*) FROM ledger_record", Long.class);
        doThrow(new IllegalStateException("test: fail after creating record"))
            .when(mapper).updateByQuery(any(LedgerRecordAiLogEntity.class), eq(true), any());
        try {
            assertThrows(IllegalStateException.class, () -> service.adopt(1L, draftId));
            assertEquals(before, jdbc.queryForObject("SELECT current_balance FROM ledger_account WHERE id=?",
                BigDecimal.class, accountId));
            assertEquals(countBefore, jdbc.queryForObject("SELECT count(*) FROM ledger_record", Long.class));
            assertNull(jdbc.queryForObject("SELECT record_id FROM ledger_record_ai_log WHERE id=?", Long.class, draftId));
            assertFalse(jdbc.queryForObject("SELECT is_adopted FROM ledger_record_ai_log WHERE id=?", Boolean.class, draftId));
        } finally {
            jdbc.update("DELETE FROM ledger_record_ai_log WHERE id=?", draftId);
        }
    }

    @TestConfiguration
    @EnableTransactionManagement
    static class Config {
        @Bean DataSource dataSource() {
            return new FlexDataSource("ai-test", new DriverManagerDataSource(System.getenv("LEDGER_DB_TEST_URL"),
                System.getenv("LEDGER_DB_TEST_USER"), System.getenv("LEDGER_DB_TEST_PASSWORD")));
        }
        @Bean PlatformTransactionManager transactionManager(DataSource ds) {
            return new FlexTransactionManager();
        }
        @Bean HpwtopCache cache() { return new HpwtopCache(new ConcurrentMapCacheManager("ai-test")); }
        @Bean SqlSessionFactory sqlSessionFactory(DataSource ds) throws Exception {
            FlexSqlSessionFactoryBean factory = new FlexSqlSessionFactoryBean();
            factory.setDataSource(ds);
            factory.setConfiguration(new FlexConfiguration());
            factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/ledger/*.xml"));
            return factory.getObject();
        }
        @Bean SqlSessionTemplate sqlSessionTemplate(SqlSessionFactory factory) { return new SqlSessionTemplate(factory); }
        @Bean LedgerRecordAiLogMapper aiMapper(SqlSessionTemplate template) { return spy(template.getMapper(LedgerRecordAiLogMapper.class)); }
        @Bean LedgerRecordMapper recordMapper(SqlSessionTemplate template) { return template.getMapper(LedgerRecordMapper.class); }
        @Bean LedgerAccountMapper accountMapper(SqlSessionTemplate template) { return template.getMapper(LedgerAccountMapper.class); }
        @Bean LedgerCategoryMapper categoryMapper(SqlSessionTemplate template) { return template.getMapper(LedgerCategoryMapper.class); }
        @Bean DataScopeHelper dataScopeHelper() {
            DataScopeHelper helper = mock(DataScopeHelper.class);
            when(helper.currentScope(any())).thenReturn(DataScopeContext.all(1L));
            when(helper.canAccessUser(any(), any())).thenReturn(true);
            when(helper.isAllDataScope()).thenReturn(true);
            return helper;
        }
        @Bean LedgerRecordService recordService(LedgerRecordMapper records, LedgerAccountMapper accounts,
            LedgerCategoryMapper categories, DataScopeHelper scope) {
            return new LedgerRecordServiceImpl(records, accounts, categories, scope);
        }
        @Bean LedgerRecordAiLogService aiService(LedgerRecordAiLogMapper ai, LedgerCategoryMapper categories,
            LedgerAccountMapper accounts, LedgerRecordMapper records, LedgerRecordService service,
            DataScopeHelper scope) {
            return new LedgerRecordAiLogServiceImpl(ai, categories, accounts, records, service,
                mock(LedgerAiPromptMapper.class), mock(AiModelService.class), mock(SpaceInfoService.class), scope);
        }
    }
}
