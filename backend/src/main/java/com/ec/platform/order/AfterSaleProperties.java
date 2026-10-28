package com.ec.platform.order;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "ec.after-sale")
public class AfterSaleProperties {

    /** 售后审核超时（分钟），生产 2880（48 小时），dev 演示 2 分钟。 */
    private long reviewDeadlineMinutes = 2880;

    /** 待买家退货超时（分钟），生产 10080（7 天），dev 演示 3 分钟。 */
    private long returnDeadlineMinutes = 10080;

    /** 商家收货确认超时（分钟），生产 10080（7 天），dev 演示 3 分钟。 */
    private long receiptDeadlineMinutes = 10080;

    /** 换货补发提醒（分钟），生产 2880（48 小时），dev 演示 2 分钟。 */
    private long reshipRemindMinutes = 2880;
}
