<script setup lang="ts">
import RoleHome from '../components/RoleHome.vue'
</script>

<template>
  <RoleHome
    title="商家工作台"
    subtitle="管理本店商品与库存、处理订单发货和售后，只允许访问本店数据。"
    :next="[
      '本店订单查看与发货',
      'SPU / SKU 与库存管理',
      '售后审核、确认收货、换货补发',
      '评价回复与经营概览',
    ]"
  />
</template>
