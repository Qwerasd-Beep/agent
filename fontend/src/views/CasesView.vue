<script setup>
import { onMounted, ref } from 'vue'
import { listCases } from '../api'

const cases = ref([])
const error = ref('')
const loading = ref(true)

const labels = {
  CONTRACT: '合同', LABOR: '劳动', MARRIAGE_FAMILY: '婚姻家庭',
  CONSUMER: '消费', PROPERTY: '房产', TORT: '侵权', DEBT: '债务', OTHER_CIVIL: '其他民事',
}

onMounted(async () => {
  try {
    cases.value = await listCases()
  } catch (exception) {
    error.value = exception.message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <section class="page-head">
    <div>
      <h1>我的案件</h1>
      <p class="muted">每个案件独立保存事实、材料、咨询记录和文书草稿。</p>
    </div>
    <RouterLink class="button primary" to="/cases/new">新建案件</RouterLink>
  </section>
  <p v-if="loading">加载中…</p>
  <p v-if="error" class="error">{{ error }}</p>
  <div v-if="!loading && !cases.length" class="empty">
    暂无案件，先创建第一个法律咨询。
  </div>
  <div class="case-grid">
    <RouterLink v-for="item in cases" :key="item.id" class="case-card" :to="`/cases/${item.id}`">
      <span class="tag">{{ labels[item.disputeType] || item.disputeType }}</span>
      <h3>{{ item.title }}</h3>
      <p>{{ item.status }}</p>
    </RouterLink>
  </div>
</template>
