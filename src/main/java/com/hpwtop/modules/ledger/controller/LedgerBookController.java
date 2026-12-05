package com.hpwtop.modules.ledger.controller;

import com.hpwtop.core.annotation.HpwtopRestController;
import com.hpwtop.core.request.R;
import com.hpwtop.modules.ledger.service.LedgerBookService;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@HpwtopRestController(value = "/ledger/book")
@RequiredArgsConstructor
public class LedgerBookController {
  private final LedgerBookService service;

  @GetMapping("/books")
  public R<Object> books() { return ok(service.books()); }

  @GetMapping("/books/presets")
  public R<Object> presets() { return ok(service.presets()); }

  @GetMapping("/books/management")
  public R<Object> management(
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "all") String status,
      @RequestParam(defaultValue = "all") String role,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ok(service.management(keyword, status, role, page, size));
  }

  @PostMapping("/books")
  public R<Object> create(@RequestBody Map<String, Object> body) { return ok(service.create(body)); }

  @GetMapping("/books/{book}/members")
  public R<Object> members(@PathVariable long book) { return ok(service.members(book)); }

  @PostMapping("/books/{book}/actions/{action}")
  public R<Object> action(
      @PathVariable long book,
      @PathVariable String action,
      @RequestBody(required = false) Map<String, Object> body) {
    return ok(service.action(book, action, body == null ? Map.of() : body, null));
  }

  private R<Object> ok(Object value) { return R.ok(safe(value)); }

  private Object safe(Object value) {
    if (value instanceof Long || value instanceof BigDecimal) return value.toString();
    if (value instanceof Map<?, ?> map) {
      Map<String, Object> out = new LinkedHashMap<>();
      map.forEach((k, v) -> out.put(k.toString(), safe(v)));
      return out;
    }
    if (value instanceof List<?> list) return list.stream().map(this::safe).toList();
    return value;
  }
}
