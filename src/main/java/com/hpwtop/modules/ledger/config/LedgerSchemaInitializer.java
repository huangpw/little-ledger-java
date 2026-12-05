package com.hpwtop.modules.ledger.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 记账模块启动期表结构幂等守护：
 * 确保标有 @Ignore 的核心账本表（ledger_book / ledger_account_type / ledger_category）
 * 已补齐新增列（如 system_preset_id），避免未手动执行升级 SQL 时查询报错 1001。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class LedgerSchemaInitializer implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        ensureSystemPresetIdColumns();
    }

    private void ensureSystemPresetIdColumns() {
        try {
            jdbc.execute("ALTER TABLE public.ledger_book ADD COLUMN IF NOT EXISTS system_preset_id BIGINT");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_ledger_book_system_preset_id "
                + "ON public.ledger_book (system_preset_id) WHERE system_preset_id IS NOT NULL");

            jdbc.execute("ALTER TABLE public.ledger_account_type ADD COLUMN IF NOT EXISTS system_preset_id BIGINT");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_ledger_account_type_ledger_preset "
                + "ON public.ledger_account_type (ledger_id, system_preset_id) "
                + "WHERE is_deleted = FALSE AND system_preset_id IS NOT NULL");

            jdbc.execute("ALTER TABLE public.ledger_category ADD COLUMN IF NOT EXISTS system_preset_id BIGINT");
            jdbc.execute("CREATE INDEX IF NOT EXISTS idx_ledger_category_ledger_preset "
                + "ON public.ledger_category (ledger_id, system_preset_id) "
                + "WHERE is_deleted = FALSE AND system_preset_id IS NOT NULL");

            jdbc.update(
                "UPDATE public.ledger_book "
                    + "SET short_name = COALESCE("
                    + "    NULLIF(LEFT(REGEXP_REPLACE(COALESCE(name, ''), '[^\\u4e00-\\u9fa5]', '', 'g'), 2), ''), "
                    + "    LEFT(BTRIM(COALESCE(name, '')), 2)"
                    + "), updated_at = NOW() "
                    + "WHERE COALESCE(BTRIM(short_name), '') = '' AND COALESCE(BTRIM(name), '') <> ''");
            log.info("LedgerSchemaInitializer: 已确认 ledger_book / ledger_account_type / ledger_category 字段与 short_name 就绪");
        } catch (Exception e) {
            log.warn("LedgerSchemaInitializer: 自动补齐 system_preset_id 字段失败，请手动执行 ledger_system_preset_id_upgrade.sql: {}", e.getMessage());
        }
    }
}
