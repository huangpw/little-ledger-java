package com.hpwtop.modules.ledger.model.form;

import java.util.List;
import lombok.Data;

@Data
public class LedgerWishLinkParseForm {
    /** 所属账本ID，由服务端验证归属。 */
    private Long ledgerId;

    /** 商品链接或完整分享口令文案（必填）。 */
    private String rawText;
    /** 可选心愿分类列表（格式如 digital_3c=数码3C），为空时后端自动从字典库 wish_category 读取。 */
    private List<String> categoryOptions;
    /** 可选心愿标签列表（格式如 DIGITAL_UPGRADE=数码升级），为空时后端自动从字典库 wish_tag 读取。 */
    private List<String> wishTagOptions;
    /** 是否将解析到的封面图转存至腾讯云 COS（默认 true）。 */
    private Boolean saveCoverToCos;
}
