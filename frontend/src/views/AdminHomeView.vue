<script setup lang="ts">
import RoleHome from '../components/RoleHome.vue'
</script>

<template>
  <RoleHome
    title="管理工作台"
    subtitle="查看全量数据并执行治理动作，但不修改订单金额、订单状态、售后状态或评价原文。"
    :next="[
      '消费者 / 商家账号管理',
      '分类与商品监管',
      '全量订单 / 售后只读查看',
      '评价审核、举报处理与操作日志',
    ]"
  />
</template>
