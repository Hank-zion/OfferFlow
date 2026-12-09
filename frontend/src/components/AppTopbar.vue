<script setup lang="ts">
defineProps<{
  title: string
  subtitle: string
  season: string
  connectionText: string
  connectionState: 'online' | 'offline' | 'demo' | 'expired'
  username: string
  apiConnected: boolean
  hasSavedSession: boolean
}>()

const emit = defineEmits<{
  retry: []
  logout: []
  login: []
  create: []
}>()
</script>

<template>
  <header class="topbar">
    <div>
      <p class="eyebrow">
        {{ season }}
        <span class="connection" :class="connectionState">● {{ connectionText }}</span>
      </p>
      <h1>{{ title }}</h1>
      <p class="subtitle">{{ subtitle }}</p>
    </div>
    <div class="top-actions">
      <button v-if="username && !apiConnected" type="button" class="secondary" @click="emit('retry')">
        重试同步
      </button>
      <button v-if="username" type="button" class="user-button" @click="emit('logout')">
        退出 {{ username }}
      </button>
      <button v-else-if="hasSavedSession" type="button" class="secondary" @click="emit('retry')">
        重试连接
      </button>
      <button v-else type="button" class="secondary" @click="emit('login')">登录 / 注册</button>
      <button type="button" class="primary" @click="emit('create')">＋ 新增投递</button>
    </div>
  </header>
</template>
