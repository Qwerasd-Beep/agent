<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createCase } from '../api'

const router = useRouter()
const error = ref('')
const busy = ref(false)
const form = reactive({
  title: '',
  disputeType: 'CONTRACT',
  facts: {
    userRole: '', counterparty: '', timeline: '', objective: '',
    amount: '', importantDate: '', knownDeadline: '', existingEvidence: '',
  },
})

async function submit() {
  busy.value = true
  error.value = ''
  try {
    const created = await createCase({
      title: form.title,
      disputeType: form.disputeType,
      facts: Object.fromEntries(Object.entries(form.facts).filter(([, value]) => value)),
    })
    await router.push(`/cases/${created.id}`)
  } catch (exception) {
    error.value = exception.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="panel narrow">
    <h1>新建案件</h1>
    <form class="form-grid" @submit.prevent="submit">
      <label>案件名称<input v-model="form.title" required maxlength="160" /></label>
      <label>争议类型
        <select v-model="form.disputeType">
          <option value="CONTRACT">合同</option><option value="LABOR">劳动</option>
          <option value="MARRIAGE_FAMILY">婚姻家庭</option><option value="CONSUMER">消费</option>
          <option value="PROPERTY">房产</option><option value="TORT">侵权</option>
          <option value="DEBT">债务</option><option value="OTHER_CIVIL">其他民事</option>
        </select>
      </label>
      <label>您的身份/角色<input v-model="form.facts.userRole" /></label>
      <label>对方身份<input v-model="form.facts.counterparty" /></label>
      <label class="wide">事实与时间线<textarea v-model="form.facts.timeline" rows="7" /></label>
      <label class="wide">希望达到的结果<textarea v-model="form.facts.objective" rows="3" /></label>
      <label>争议金额<input v-model="form.facts.amount" /></label>
      <label>关键日期<input v-model="form.facts.importantDate" type="date" /></label>
      <label class="wide">已知期限或开庭时间<textarea v-model="form.facts.knownDeadline" rows="2" /></label>
      <label class="wide">现有证据<textarea v-model="form.facts.existingEvidence" rows="3" /></label>
      <p v-if="error" class="error wide">{{ error }}</p>
      <div class="actions wide">
        <RouterLink class="button" to="/cases">取消</RouterLink>
        <button class="primary" :disabled="busy">{{ busy ? '创建中…' : '创建案件' }}</button>
      </div>
    </form>
  </section>
</template>
