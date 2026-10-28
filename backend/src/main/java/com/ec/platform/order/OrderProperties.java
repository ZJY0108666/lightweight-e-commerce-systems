package com.ec.platform.order;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "ec.order")
public class OrderProperties {

    /** 待支付超时时间（分钟），生产 30，dev 演示 2。 */
    private long payTimeoutMinutes = 30;

    /** 发货后自动确认收货时间（分钟），生产 10080（7 天），dev 演示 3。 */
    private long autoConfirmMinutes = 10080;

    /** 超时扫描间隔（毫秒）。 */
    private long timeoutScanMs = 30000;
}
