<script setup lang="ts">
import { ref } from 'vue'
import BaseModal from './BaseModal.vue'

defineProps<{ busy: boolean; error: string }>()

const emit = defineEmits<{
  submit: [payload: { mode: 'login' | 'register'; username: string; email: string; password: string }]
  reset: []
  close: []
}>()

const mode = ref<'login' | 'register'>('login')
const form = ref({ username: '', email: '', password: '' })

function toggleMode() {
  mode.value = mode.value === 'login' ? 'register' : 'login'
  emit('reset')
}

function submit() {
  emit('submit', {
    mode: mode.value,
    username: form.value.username.trim(),
    email: form.value.email.trim(),
    password: form.value.password,
  })
}
</script>

<template>
  <BaseModal labelled-by="auth-modal-title" @close="emit('close')">
    <form @submit.prevent="submit">
      <header>
        <div>
          <p class="eyebrow">{{ mode === 'login' ? '欢迎回来' : '创建账号' }}</p>
          <h2 id="auth-modal-title">{{ mode === 'login' ? '登录 OfferFlow' : '注册 OfferFlow' }}</h2>
        </div>
        <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
      </header>

      <label>
        用户名
        <input
          v-model="form.username"
          required
          minlength="3"
          maxlength="50"
          autocomplete="username"
          placeholder="你的用户名"
        />
      </label>
      <label v-if="mode === 'register'">
        邮箱
        <input v-model="form.email" required type="email" maxlength="120" placeholder="you@example.com" />
      </label>
      <label>
        密码
        <input
          v-model="form.password"
          required
          minlength="8"
          maxlength="72"
          type="password"
          :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
          placeholder="至少 8 位"
        />
      </label>

      <p v-if="error" class="form-error" role="alert">{{ error }}</p>

      <footer>
        <button type="button" class="text-button" @click="toggleMode">
          {{ mode === 'login' ? '创建新账号' : '已有账号，直接登录' }}
        </button>
        <button class="primary" type="submit" :disabled="busy">
          {{ busy ? '处理中…' : mode === 'login' ? '登录' : '注册并登录' }}
        </button>
      </footer>
    </form>
  </BaseModal>
</template>
