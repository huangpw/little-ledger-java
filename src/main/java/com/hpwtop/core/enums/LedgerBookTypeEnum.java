package com.hpwtop.core.enums;

/** 账本业务类型：类型由服务端读取账本记录确定，不能由客户端权限参数决定。 */
public enum LedgerBookTypeEnum {
  PERSONAL("personal", "个人生活账本"),
  FAMILY("family", "家庭生活账本");

  private final String code;
  private final String label;

  LedgerBookTypeEnum(String code, String label) {
    this.code = code;
    this.label = label;
  }

  public String getCode() {
    return code;
  }

  public String getLabel() {
    return label;
  }

  public static LedgerBookTypeEnum fromCode(String code) {
    for (var value : values()) if (value.code.equals(code)) return value;
    throw new IllegalArgumentException("不支持的账本类型：" + code);
  }
}
