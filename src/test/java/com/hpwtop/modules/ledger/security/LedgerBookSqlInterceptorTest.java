package com.hpwtop.modules.ledger.security;

import static org.junit.jupiter.api.Assertions.*;

import com.hpwtop.core.enums.LedgerBookTypeEnum;
import org.junit.jupiter.api.Test;

class LedgerBookSqlInterceptorTest {
  private LedgerBookScope.Scope scope(LedgerBookTypeEnum type) {
    return new LedgerBookScope.Scope(12, 7, "ADMIN", type, "owner", "active");
  }

  @Test
  void personalScopeRequiresOwnerAndBookEvenForUnfilteredQueries() {
    String sql =
        LedgerBookSqlInterceptor.rewrite(
            "SELECT * FROM \"ledger_record\" WHERE id=?", scope(LedgerBookTypeEnum.PERSONAL));
    assertTrue(sql.contains("ledger_id=12 AND user_id=7 AND user_type='ADMIN'"));
    assertTrue(sql.contains(") \"ledger_record\" WHERE"));
  }

  @Test
  void familySharedDataUsesBookAndPrivateDraftsStillUseAuthor() {
    String sql =
        LedgerBookSqlInterceptor.rewrite(
            "SELECT r.id FROM ledger_record r JOIN ledger_record_ai_log d ON d.record_id=r.id WHERE"
                + " r.id=?",
            scope(LedgerBookTypeEnum.FAMILY));
    assertTrue(sql.contains("FROM ledger_record WHERE ledger_id=12) r"));
    assertTrue(
        sql.contains(
            "FROM ledger_record_ai_log WHERE ledger_id=12 AND user_id=7 AND user_type='ADMIN') d"));
  }

  @Test
  void writesCannotEscapeBookWithOrPredicate() {
    String sql =
        LedgerBookSqlInterceptor.rewrite(
            "UPDATE ledger_record SET remark=? WHERE id=? OR user_id=?",
            scope(LedgerBookTypeEnum.PERSONAL));
    assertTrue(sql.contains("WHERE ( id=? OR user_id=?) AND (ledger_id=12 AND user_id=7"));
  }

  @Test
  void writingSystemTemplatesNeverAllowedFromPersonalBook() {
    String sql =
        LedgerBookSqlInterceptor.rewrite(
            "UPDATE ledger_category SET category_name=? WHERE id=?",
            scope(LedgerBookTypeEnum.PERSONAL));
    assertTrue(sql.contains("is_system=false"));
    assertFalse(sql.contains(" OR "));
  }
}
