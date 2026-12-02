<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../api'

const route = useRoute()
const router = useRouter()
const username = ref('')
const password = ref('')
const error = ref('')
const busy = ref(false)

async function submit() {
  busy.value = true
  error.value = ''
  try {
    await login(username.value, password.value)
    await router.push(String(route.query.redirect || '/cases'))
  } catch (exception) {
    error.value = exception.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="auth-card">
    <h1>法律助手</h1>
    <p class="muted">内部试用版 · 基于权威法规资料提供咨询辅助</p>
    <form @submit.prevent="submit">
      <label>用户名<input v-model="username" autocomplete="username" required /></label>
      <label>密码<input v-model="password" type="password" autocomplete="current-password" required /></label>
      <p v-if="error" class="error">{{ error }}</p>
      <button class="primary" :disabled="busy">{{ busy ? '登录中…' : '登录' }}</button>
    </form>
    <p class="notice">本系统不提供正式法律意见，紧急或诉讼事项请联系执业律师。</p>
  </section>
</template>
