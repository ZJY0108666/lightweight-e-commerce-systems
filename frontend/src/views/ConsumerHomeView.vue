<script setup lang="ts">
import RoleHome from '../components/RoleHome.vue'
</script>

<template>
  <RoleHome
    title="消费者工作台"
    subtitle="从浏览商品到确认收货，再到售后与评价，所有动作只作用于本人数据。"
    :next="[
      '商品浏览、搜索与分类',
      '收藏与购物车',
      '收货地址与结算',
      '下单、模拟支付与订单管理',
    ]"
  />
</template>
