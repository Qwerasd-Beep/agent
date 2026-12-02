<script setup>
import { useRouter } from 'vue-router'
import { logout } from './api'

const router = useRouter()

async function signOut() {
  try {
    await logout()
  } finally {
    await router.push('/login')
  }
}
</script>

<template>
  <header class="topbar">
    <RouterLink class="brand" to="/cases">法律助手</RouterLink>
    <nav>
      <RouterLink to="/cases">我的案件</RouterLink>
      <button class="link-button" type="button" @click="signOut">退出</button>
    </nav>
  </header>
  <main>
    <RouterView />
  </main>
</template>
