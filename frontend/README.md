# 前端代码导航

Vue 3 + TypeScript + Vite + Pinia + Vue Router + Element Plus。入口：`src/main.ts`。

## 目录

| 路径 | 内容 |
|---|---|
| `src/router/index.ts` | 全部路由；消费者多店路径 `/shops/:shopId/...` |
| `src/layouts/` | 消费者 / 商家 / 管理员三种布局 |
| `src/views/shop/` | 店铺列表、店铺主页、商品、今日菜单、购物车、结算、订单、售后、个人中心 |
| `src/views/merchant/` | 经营概览、商品、库存、菜单、订阅、订单、售后、评价、顾客、AI、店铺设置 |
| `src/views/admin/` | 账号、店铺、分类商品、订单售后、评价举报、数据日志 |
| `src/api/` | 每个后端业务一个 API 封装 |
| `src/components/` | 公共组件 |
| `src/stores/` | 登录/购物车状态 |
| `src/utils/` | 路由辅助、格式化、标签/时段工具 |
| `e2e/` | 冒烟、布局、按钮/交互/边界/旅程审计脚本 |

## 运行与测试

```bash
npm install
npm run dev          # 5173，默认代理 8080；MySQL 模式用 EC_API_TARGET=http://127.0.0.1:8081
npm run build
npm run test:unit
npm run smoke:m1     # 需要后端 + 前端 dev server
npm run layout:check
```
