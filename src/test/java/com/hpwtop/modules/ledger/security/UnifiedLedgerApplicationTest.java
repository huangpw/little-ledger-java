package com.hpwtop.modules.ledger.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.alibaba.fastjson2.JSON;
import com.hpwtop.core.enums.UserTypeEnum;
import com.hpwtop.core.exception.HpwtopExceptionHandler;
import com.hpwtop.core.request.RequestParamsFilter;
import com.hpwtop.core.security.jwt.JwtUser;
import com.hpwtop.modules.ledger.controller.LedgerAccountController;
import com.hpwtop.modules.ledger.controller.LedgerRecordController;
import com.hpwtop.modules.ledger.service.LedgerBookService;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Run only against a disposable complete database clone. Verifies real mapper interceptors and AOP.
 */
@SpringBootTest(
    properties = {
      "auto-table.enable=false",
      "hpwtop.initData=false",
      "logging.level.com.hpwtop=ERROR",
      "spring.quartz.auto-startup=false"
    })
@EnabledIfEnvironmentVariable(named = "UNIFIED_DB_TEST_URL", matches = ".*unify_verify.*")
class UnifiedLedgerApplicationTest {
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry props) {
    props.add("spring.datasource.url", () -> System.getenv("UNIFIED_DB_TEST_URL"));
  }

  @Autowired JdbcTemplate jdbc;
  @Autowired LedgerBookService books;
  @Autowired LedgerAccountController accounts;
  @Autowired LedgerRecordController records;
  @Autowired LedgerBookRequestFilter bookFilter;
  @Autowired com.hpwtop.modules.ledger.service.LedgerUserInitService userInit;
  MockMvc mvc;
  long owner, other, book, account;

  void login(long user) {
    var p = new JwtUser(user, "unified-test", "", List.of(), true);
    p.setUserTypeEnum(UserTypeEnum.ADMIN);
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(p, "", List.of()));
  }

  @BeforeEach
  void prepare() {
    owner =
        jdbc.queryForObject(
            "INSERT INTO base_sys_user(username,name,nick_name,status,password)"
                + " VALUES(?,'unified','unified',1,'test-only') RETURNING id",
            Long.class,
            "unified-" + UUID.randomUUID());
    other =
        jdbc.queryForObject(
            "INSERT INTO base_sys_user(username,name,nick_name,status,password)"
                + " VALUES(?,'other','other',1,'test-only') RETURNING id",
            Long.class,
            "unified-" + UUID.randomUUID());
    login(owner);
    var result = (Map<?, ?>) books.books();
    book = ((Number) ((Map<?, ?>) result.get("personal")).get("id")).longValue();
    long type =
        jdbc.queryForObject(
            "SELECT id FROM ledger_account_type WHERE is_selectable=true LIMIT 1", Long.class);
    mvc =
        MockMvcBuilders.standaloneSetup(accounts, records)
            .setControllerAdvice(new HpwtopExceptionHandler())
            .addFilters(new RequestParamsFilter(), bookFilter)
            .build();
  }

  Map<String, Object> request(String url, String body, long ledger) throws Exception {
    String json =
        mvc.perform(
                post(url)
                    .header("X-Ledger-Id", ledger)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
            .andReturn()
            .getResponse()
            .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    return JSON.parseObject(json);
  }

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
    LedgerBookScope.clear();
  }

  @Test
  void legacyAccountAddsUseVerifiedBookAndUserAndReadsCannotEscape() throws Exception {
    long type =
        jdbc.queryForObject(
            "SELECT id FROM ledger_account_type WHERE is_selectable=true LIMIT 1", Long.class);
    var add =
        request(
            "/ledger/account/add",
            JSON.toJSONString(
                Map.of(
                    "accountName",
                    "统一接口账户",
                    "accountTypeId",
                    type,
                    "initialBalance",
                    "100.00",
                    "userId",
                    other,
                    "ledgerId",
                    1)),
            book);
    assertEquals(1000, ((Number) add.get("code")).intValue(), add.toString());
    long id = ((Number) ((Map<?, ?>) add.get("data")).get("id")).longValue();
    var row = jdbc.queryForMap("SELECT * FROM ledger_account WHERE id=?", id);
    assertEquals(book, ((Number) row.get("ledger_id")).longValue());
    assertEquals(owner, ((Number) row.get("user_id")).longValue());
    var mine = request("/ledger/account/list", "{}", book);
    assertTrue(mine.toString().contains("统一接口账户"), mine.toString());
    login(other);
    var denied = request("/ledger/account/list", "{}", book);
    assertEquals(403, ((Number) denied.get("code")).intValue(), denied.toString());
    login(other);
    var result = (Map<?, ?>) books.books();
    long otherBook = ((Number) ((Map<?, ?>) result.get("personal")).get("id")).longValue();
    var others = request("/ledger/account/list", "{}", otherBook);
    assertFalse(others.toString().contains("统一接口账户"), others.toString());
  }

  @Test
  void newUserInitializationAssignsRealPersonalBookWithoutLogin() {
    SecurityContextHolder.clearContext();
    userInit.initDefaultLedgerDataForNewUser(other, owner);
    userInit.initDefaultLedgerDataForNewUser(other, owner);
    var initialized = jdbc.queryForMap("SELECT b.id FROM ledger_book b WHERE b.owner_type='ADMIN' AND b.owner_id=?"
        + " AND b.book_type='personal'", other);
    long initializedBook = ((Number) initialized.get("id")).longValue();
    assertTrue(jdbc.queryForObject("SELECT count(*) FROM ledger_category WHERE user_id=?"
        + " AND user_type='ADMIN' AND ledger_id=?", Integer.class, other, initializedBook) > 0);
    assertTrue(jdbc.queryForObject("SELECT count(*) FROM ledger_account_type WHERE user_id=?"
        + " AND user_type='ADMIN' AND ledger_id=?", Integer.class, other, initializedBook) > 0);
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM ledger_category WHERE user_id=?"
        + " AND ledger_id=0", Integer.class, other));
  }

  @Test
  void legacyRecordsUseOriginalTablesAndKeepBalancesConsistent() throws Exception {
    long type = jdbc.queryForObject(
        "SELECT id FROM ledger_account_type WHERE is_selectable=true LIMIT 1", Long.class);
    var addedAccount = request("/ledger/account/add", JSON.toJSONString(Map.of(
        "accountName", "旧入口联通验证", "accountTypeId", type, "initialBalance", "100")), book);
    assertEquals(1000, ((Number) addedAccount.get("code")).intValue(), addedAccount.toString());
    long accountId = ((Number) ((Map<?, ?>) addedAccount.get("data")).get("id")).longValue();
    long category = jdbc.queryForObject("SELECT id FROM ledger_category WHERE ledger_id=?"
        + " AND direction=1 AND is_selectable=true LIMIT 1", Long.class, book);
    var addedRecord = request("/ledger/record/add", JSON.toJSONString(Map.of(
        "accountId", accountId, "categoryId", category, "direction", 1,
        "amount", "12.34", "recordTime", "2026-12-05T12:00:00+08:00", "remark", "原接口新增可见")), book);
    assertEquals(1000, ((Number) addedRecord.get("code")).intValue(), addedRecord.toString());
    long recordId = ((Number) ((Map<?, ?>) addedRecord.get("data")).get("id")).longValue();
    var row = jdbc.queryForMap("SELECT * FROM ledger_record WHERE id=?", recordId);
    assertEquals(owner, ((Number)row.get("user_id")).longValue());
    assertTrue(request("/ledger/record/list", "{}", book).toString().contains("原接口新增可见"));
    assertEquals(new java.math.BigDecimal("87.66"), jdbc.queryForObject(
        "SELECT current_balance FROM ledger_account WHERE id=?",
        java.math.BigDecimal.class, accountId));
    var removed = request("/ledger/record/delete", JSON.toJSONString(Map.of("ids", List.of(recordId))), book);
    assertEquals(1000, ((Number) removed.get("code")).intValue(), removed.toString());
    assertEquals(new java.math.BigDecimal("100.00"), jdbc.queryForObject(
        "SELECT current_balance FROM ledger_account WHERE id=?",
        java.math.BigDecimal.class, accountId));
  }

  @Test
  void familyUsesOriginalRecordApiAndDirectSystemMembership() throws Exception {
    login(owner);
    long family=((Number)((Map<?,?>)books.create(Map.of("name","简化家庭"))).get("id")).longValue();
    books.action(family,"member-add",Map.of("userId",other,"role","editor"),null);
    login(other);
    assertEquals(403,((Number)request("/ledger/account/list","{}",family).get("code")).intValue());
    login(owner);
    books.action(family,"member-review",Map.of("userId",other,"approvalStatus","approved"),null);
    long type=jdbc.queryForObject("SELECT id FROM ledger_account_type WHERE is_selectable=true LIMIT 1",Long.class);
    var a=request("/ledger/account/add",JSON.toJSONString(Map.of("accountName","共享账户","accountTypeId",type,"initialBalance","100")),family);
    assertEquals(1000,((Number)a.get("code")).intValue(),a.toString());
    long account=((Number)((Map<?,?>)a.get("data")).get("id")).longValue();
    long cat=jdbc.queryForObject("SELECT id FROM ledger_category WHERE ledger_id=? AND direction=1 LIMIT 1",Long.class,family);
    long ownerRecord;
    var ownRecord=request("/ledger/record/add",JSON.toJSONString(Map.of("accountId",account,"categoryId",cat,"amount","1.00","direction",1)),family);
    assertEquals(1000,((Number)ownRecord.get("code")).intValue(),ownRecord.toString());
    ownerRecord=((Number)((Map<?,?>)ownRecord.get("data")).get("id")).longValue();
    login(other);
    assertEquals(403,((Number)request("/ledger/record/delete",JSON.toJSONString(Map.of("ids",List.of(ownerRecord))),family).get("code")).intValue());
    assertTrue(request("/ledger/account/list","{}",family).toString().contains("共享账户"));
    var r=request("/ledger/record/add",JSON.toJSONString(Map.of("accountId",account,"categoryId",cat,"amount","12.34","direction",1)),family);
    assertEquals(1000,((Number)r.get("code")).intValue(),r.toString());
    long record=((Number)((Map<?,?>)r.get("data")).get("id")).longValue();
    assertEquals(other,jdbc.queryForObject("SELECT user_id FROM ledger_record WHERE id=?",Long.class,record));
    login(owner);
    assertTrue(request("/ledger/record/list","{}",family).toString().contains(record+""));
    books.action(family,"member-role",Map.of("userId",other,"role","viewer"),null);
    login(other);
    assertEquals(403,((Number)request("/ledger/record/delete",JSON.toJSONString(Map.of("ids",List.of(record))),family).get("code")).intValue());
    login(owner);
    books.action(family,"member-remove",Map.of("userId",other),null);
    login(other);
    assertEquals(403,((Number)request("/ledger/record/list","{}",family).get("code")).intValue());
  }

  @Test
  void firstMemberIsGuardianAndOnlyGuardianCanApprove() {
    long family=((Number)((Map<?,?>)books.create(Map.of("name","审批验证"))).get("id")).longValue();
    var first=jdbc.queryForMap("SELECT * FROM ledger_family_member WHERE ledger_id=?",family);
    assertEquals(true,first.get("is_guardian"));
    assertEquals("approved",first.get("approval_status"));
    login(other);
    books.action(family,"apply",Map.of(),null);
    assertThrows(com.hpwtop.core.exception.HpwtopException.class,()->books.members(family));
    login(owner);
    books.action(family,"member-review",Map.of("userId",other,"approvalStatus","rejected"),null);
    login(other);
    books.action(family,"apply",Map.of(),null);
    login(owner);
    books.action(family,"member-review",Map.of("userId",other,"approvalStatus","approved"),null);
    books.action(family,"member-role",Map.of("userId",other,"role","admin"),null);
    login(other);
    assertThrows(com.hpwtop.core.exception.HpwtopException.class,()->books.action(family,"member-review",Map.of("userId",owner,"approvalStatus","approved"),null));
    login(owner);
    books.action(family,"ownership",Map.of("userId",other),null);
    assertEquals(other,jdbc.queryForObject("SELECT user_id FROM ledger_family_member WHERE ledger_id=? AND is_guardian",Long.class,family));
  }

  @Test
  void sqlScopeEnforcedOnRealMapperDetailAndUpdates() throws Exception {
    long type =
        jdbc.queryForObject(
            "SELECT id FROM ledger_account_type WHERE is_selectable=true LIMIT 1", Long.class);
    var add =
        request(
            "/ledger/account/add",
            JSON.toJSONString(
                Map.of("accountName", "不可跨账本修改", "accountTypeId", type, "initialBalance", "0")),
            book);
    assertEquals(1000, ((Number) add.get("code")).intValue(), add.toString());
    long id = ((Number) ((Map<?, ?>) add.get("data")).get("id")).longValue();
    login(other);
    var result = (Map<?, ?>) books.books();
    long otherBook = ((Number) ((Map<?, ?>) result.get("personal")).get("id")).longValue();
    var update =
        request(
            "/ledger/account/update",
            JSON.toJSONString(Map.of("id", id, "accountName", "越权修改")),
            otherBook);
    assertNotEquals(1000, ((Number) update.get("code")).intValue(), update.toString());
    assertEquals(
        "不可跨账本修改",
        jdbc.queryForObject(
            "SELECT account_name FROM ledger_account WHERE id=?", String.class, id));
  }
}
