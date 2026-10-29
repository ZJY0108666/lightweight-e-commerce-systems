# M5 彩排记录

> 日期：2026-10-29 ｜ 环境：MySQL 9.6（8081）、Vite（5173）、Edge 156（Playwright `channel:msedge`）
> 说明：两次彩排均从**干净 MySQL seed** 开始，执行 `start.bat` 启动三端环境，再顺序跑 `smoke:m1`、`smoke:m2`、`smoke:m3`。脚本覆盖消费者购物/支付、商家发货、三种售后、评价/回复/举报/隐藏、账号/分类/商品治理、站内消息、库存与后台页面；**21 个 OK 步骤/轮**。

## 彩排 1

| 项目 | 结果 |
|---|---|
| 重置 | `db/schema.sql` + `db/seed.sql`，rc=0 |
| 一键启动 | `start.bat`，rc=0，**11 秒**就绪（8081 health + 5173 首页） |
| 第一轮全流程 | `smoke:m1` + `smoke:m2` + `smoke:m3`，rc=0，**37 秒** |
| 结果 | 21 个 OK；无失败 |

关键输出：

```text
OK guest can browse; add-to-cart redirects to login
OK consumer paid order ...
OK merchant shipped order
OK consumer confirmed receipt; order completed
OK only-refund UI flow -> refunded
OK return-refund UI flow -> refunded
OK exchange UI flow -> completed
OK consumer review submitted
OK product reviews visible
OK merchant replied
OK report submitted
OK admin hid review via report
OK hidden review not visible
OK reporter message received
OK admin disabled and restored account
OK admin created category
OK admin read-only pages
OK merchant created product
OK merchant adjusted stock
OK merchant messages
```

## 彩排 2

| 项目 | 结果 |
|---|---|
| 重置 | `db/schema.sql` + `db/seed.sql`，rc=0 |
| 一键启动 | `start.bat`，rc=0，**13 秒**就绪 |
| 第二轮全流程 | `smoke:m1` + `smoke:m2` + `smoke:m3`，rc=0，**38 秒** |
| 结果 | 21 个 OK；无失败 |

## 人工演示前建议

- 自动彩排验证的是功能与三端联动，**不代替 15—20 分钟人工讲稿**；按 `docs/m5/demo-script.md` 完整走一遍并计时，重点练习角色切换和售后/评价的讲解。
- 现场使用 InPrivate 或两个浏览器避免 Session 串角色。
- 彩排/冒烟会写入测试数据；正式演示前执行：

```bat
stop.bat
deploy\reset-demo-mysql.bat
start.bat
```

- 现场若网络/服务异常，打开 `docs/m5/offline.html` 用截图兜底。
