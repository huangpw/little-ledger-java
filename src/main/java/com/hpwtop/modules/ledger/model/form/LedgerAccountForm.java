package com.hpwtop.modules.ledger.model.form;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;

@Data
public class LedgerAccountForm {
    /** 主键 ID，修改时必填。 */
    @Schema(description = "修改时必填")
    private Long id;
    /** 所属用户 ID（仅后台管理员新增时可指定，留空默认当前用户）。 */
    @Schema(description = "所属用户 ID（仅后台管理员新增时可指定，留空默认当前用户）")
    private Long userId;
    /** 所属账本 ID，未传时由服务端解析个人账本。 */
    @Schema(description = "所属账本 ID，未传时由服务端解析个人账本")
    private Long ledgerId;
    /** 可选的账户类型明细 ID，新增时必填。 */
    @Schema(description = "可选的账户类型明细 ID，新增时必填")
    private Long accountTypeId;
    /** 账户名称，新增时必填。 */
    @Schema(description = "账户名称，新增时必填")
    private String accountName;
    /** 所属机构或银行名称。 */
    private String institutionName;
    /** 副标题/账户说明。 */
    private String subtitle;
    /** 卡号或账号末四位。 */
    private String cardLastFour;
    /** 展示标签（如主薪资卡、常用）。 */
    private String badgeText;
    /** 余额下方辅助提示文案。 */
    private String statusHint;

    /** 币种代码（默认CNY）。 */
    private String currencyCode;
    /** 初始余额。 */
    private BigDecimal initialBalance;
    /** 当前余额（负债/已用额度可为负数）。 */
    private BigDecimal currentBalance;
    /** 日收益，传 null 可清空。 */
    @Schema(description = "日收益，传 null 可清空")
    private BigDecimal dailyProfit;
    /** 是否计入净资产总额。 */
    private Boolean includeInNetWorth;
    /** 信用总额度。 */
    private BigDecimal creditLimit;
    /** 账单日，传 null 可清空。 */
    @Schema(description = "账单日，传 null 可清空")
    private Integer billDay;
    /** 还款日，传 null 可清空。 */
    @Schema(description = "还款日，传 null 可清空")
    private Integer repayDay;

    /** 自定义图标（空则继承类型图标）。 */
    private String icon;
    /** 账户主题色（HEX）。 */
    private String themeColor;
    /** 是否为默认记账账户。 */
    private Boolean isDefault;
    /** 备注信息。 */
    private String remark;
    /** 排序（升序）。 */
    private Integer sortOrder;
    /** 状态（1=启用，0=停用/归档）。 */
    private Integer status;

    /** 请求是否显式传入 dailyProfit（区分未传值与传 null 清空）。 */
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private boolean dailyProfitProvided;
    /** 请求是否显式传入 billDay（区分未传值与传 null 清空）。 */
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private boolean billDayProvided;
    /** 请求是否显式传入 repayDay（区分未传值与传 null 清空）。 */
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private boolean repayDayProvided;

    @JsonSetter("dailyProfit")
    public void setDailyProfit(BigDecimal dailyProfit) {
        this.dailyProfit = dailyProfit;
        this.dailyProfitProvided = true;
    }

    @JsonSetter("billDay")
    public void setBillDay(Integer billDay) {
        this.billDay = billDay;
        this.billDayProvided = true;
    }

    @JsonSetter("repayDay")
    public void setRepayDay(Integer repayDay) {
        this.repayDay = repayDay;
        this.repayDayProvided = true;
    }
}
