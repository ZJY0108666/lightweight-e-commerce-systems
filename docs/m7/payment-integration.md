# 真实支付接入设计（M7）

> 当前实现仍是**本地模拟支付**：`POST /api/orders/{orderNo}/pay { result: SUCCESS|FAILURE }` 直接推进订单状态，不产生真实资金。
> 本文只描述接入真实支付的设计，不代表已经接入。

## 1. 资金流与资质

- 钱直接进入**商家自己的**微信支付商户号/支付宝商户账户；平台不代收、不沉淀资金、不做二清。
- 需要商家提供：营业执照/主体资质、微信支付商户号或支付宝应用、API 密钥/证书、已备案的 HTTPS 域名。
- 小程序支付还需要小程序 appid；H5 微信内支付需要公众号/JSAPI 配置；H5 站外支付需要相应的 WAP/Page 产品权限。
- 没有上述资质时，不要接真实资金；继续使用模拟支付或到店支付。

## 2. 代码接入点（现有）

- `Payment` 实体与 `PaymentStatus`：记录支付流水、渠道、金额、时间。
- `OrderService.pay`：当前模拟成功/失败；真实支付应拆成“发起支付”和“支付回调确认”两步。
- `PaymentView.vue`：当前两个模拟按钮；真实支付改为选择支付方式、跳转/拉起支付、轮询/回调后展示结果。
- `OrderStateMachine`：支付成功仍走 `PENDING_PAYMENT -> PENDING_SHIPMENT`；不修改状态机。
- 售后/退款：`AfterSaleService.completeRefund` 当前模拟完成；真实退款需调用渠道退款接口并以退款回调为准。

## 3. PaymentProvider 抽象（建议）

```java
public interface PaymentProvider {
    String name();                         // WECHAT / ALIPAY / MOCK
    PaymentIntent create(Order order, PaymentChannel channel, String clientIp);
    PaymentCallbackResult verifyAndParse(String body, Map<String, String> headers);
    RefundResult refund(Order order, long amountCents, String reason);
    RefundCallbackResult verifyRefund(String body, Map<String, String> headers);
    PaymentQueryResult query(String paymentNo);
}

record PaymentIntent(String paymentNo, String channel, String payUrl,
                     Map<String, String> jsapiParams, long amountCents, long expiresAt) {}
```

- 默认 `MockPaymentProvider` 保持课程演示和现有测试不变。
- `WeChatPayV3Provider`：API v3 签名、平台证书/公钥、JSAPI/Native/H5 下单、回调验签、退款。
- `AlipayProvider`：RSA2 签名、WAP/Page 支付、异步通知验签、退款。
- 通过配置选择：`ec.payment.provider=mock|wechat|alipay`，未配置时必须是 mock。

## 4. 支付生命周期

1. 消费者提交订单（PENDING_PAYMENT）。
2. 前端请求 `POST /api/payments/{orderNo}/intent`，后端按渠道创建支付单，记录 `Payment`（PENDING）。
3. 前端跳转支付页/拉起 JSAPI；支付页不直接把订单改为已支付。
4. 渠道异步回调 `POST /api/payments/callback/{provider}`：
   - 验签、校验商户号/appid、金额、订单号、支付单号、状态；
   - 幂等处理：同一支付单重复回调只处理一次；
   - 成功后 `Payment -> SUCCESS`，`Order -> PENDING_SHIPMENT`，发站内消息；
   - 回调必须快速返回渠道要求的成功响应，避免重复通知。
5. 前端轮询 `GET /api/orders/{orderNo}` 或 `GET /api/payments/{paymentNo}` 获取最终状态。
6. 退款：售后审核通过后调用渠道退款，记录退款流水；以退款回调/查询结果为准，回补库存与订单状态。
7. 对账：每日拉取渠道账单，与本地 Payment/Refund 核对；异常进入人工处理。

## 5. 安全与一致性

- 回调验签必须使用渠道平台公钥/证书，不能信任请求体。
- 金额以分为单位，服务端按订单快照校验，禁止前端传金额。
- 支付单、订单、退款均使用唯一业务号 + 幂等键；数据库唯一约束防重复。
- 回调接口限流、IP/签名校验、重放保护；日志记录原始回调（脱敏）。
- 退款金额累计不得超过订单实付金额；退款失败可重试，状态不可跳变。
- 不在平台侧保存银行卡/支付密码；只保存渠道返回的支付单号和必要字段。

## 6. 配置建议

```yaml
ec:
  payment:
    provider: mock            # mock | wechat | alipay
    notify-url: https://your-domain/api/payments/callback/wechat
    wechat:
      app-id: ${WX_APP_ID:}
      mch-id: ${WX_MCH_ID:}
      api-v3-key: ${WX_API_V3_KEY:}
      merchant-serial-no: ${WX_MERCHANT_SERIAL:}
      private-key-path: ${WX_PRIVATE_KEY_PATH:}
      platform-cert-path: ${WX_PLATFORM_CERT_PATH:}
    alipay:
      app-id: ${ALIPAY_APP_ID:}
      private-key: ${ALIPAY_PRIVATE_KEY:}
      alipay-public-key: ${ALIPAY_PUBLIC_KEY:}
```

密钥只从环境变量/密钥管理读取，不提交仓库、不下发前端。

## 7. 分阶段实施

| 阶段 | 内容 | 前置 |
|---|---|---|
| A | PaymentProvider 接口 + Mock 实现，把现有模拟支付收口 | 无 |
| B | 支付宝沙箱 WAP 支付 + 回调 + 退款 | 支付宝沙箱 appid/密钥 |
| C | 微信支付 v3 JSAPI/Native + 回调 + 退款 | 商户号、appid、证书/密钥、HTTPS 域名 |
| D | 对账、退款重试、异常告警、运营后台 | 生产商户资质 |

课程演示保持 A；没有商户资质时不要做 C/D 的真实扣款测试。
