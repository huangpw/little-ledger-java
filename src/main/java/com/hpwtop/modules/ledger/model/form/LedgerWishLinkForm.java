package com.hpwtop.modules.ledger.model.form;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Data;

@Data
public class LedgerWishLinkForm {
    /** 所属账本ID，由服务端验证归属。 */
    private Long ledgerId;

    /** 主键ID。 */
    private Long id;
    /** 所属用户ID。 */
    private Long userId;
    /** 关联心愿商品ID。 */
    private Long wishId;

    /** 电商平台编码（字典：shop_platform）。 */
    private String platformCode;
    /** 平台展示名称。 */
    private String platformName;
    /** 商品详情或分享链接。 */
    private String productUrl;
    /** 分享口令原文（如淘口令）。 */
    private String shareText;
    /** 平台商品标题。 */
    private String productTitle;
    /** 店铺名称。 */
    private String shopName;
    /** 规格/型号描述。 */
    private String specDesc;

    /** 币种代码。 */
    private String currencyCode;
    /** 当前/记录到手价。 */
    private BigDecimal price;
    /** 原价/划线价。 */
    private BigDecimal originalPrice;
    /** 历史最低价。 */
    private BigDecimal lowestPrice;
    /** 价格更新时间。 */
    private OffsetDateTime priceUpdatedAt;

    /** 是否为主选购买渠道。 */
    private Boolean isPrimary;
    /** 排序序号（升序）。 */
    private Integer sortOrder;
    /** 状态（1=有效，0=已失效/下架）。 */
    private Integer status;
    /** 备注说明。 */
    private String remark;
}
