<script setup lang="ts">
import { computed } from 'vue'
import type { ViewKey } from '../types'

const props = defineProps<{
  activeView: ViewKey
  username: string
  connectionText: string
  connectionState: 'online' | 'offline' | 'demo' | 'expired'
}>()

const emit = defineEmits<{ navigate: [view: ViewKey] }>()

const items: Array<{ key: ViewKey; icon: string; label: string }> = [
  { key: 'today', icon: '⊙', label: '今日' },
  { key: 'board', icon: '▦', label: '求职看板' },
  { key: 'applications', icon: '◷', label: '投递记录' },
  { key: 'interviews', icon: '◌', label: '面试复盘' },
  { key: 'analytics', icon: '▤', label: '数据分析' },
]

const initial = computed(() => props.username.slice(0, 1) || '林')
</script>

<template>
  <aside class="sidebar">
    <div class="brand">
      <span class="brand-mark" aria-hidden="true">O</span>
      <div class="brand-copy">
        <span>OfferFlow</span>
        <small>求职进度管理</small>
      </div>
    </div>
    <nav aria-label="主导航">
      <button
        v-for="item in items"
        :key="item.key"
        type="button"
        class="nav-item"
        :class="{ active: activeView === item.key }"
        :aria-current="activeView === item.key ? 'page' : undefined"
        @click="emit('navigate', item.key)"
      >
        <span aria-hidden="true">{{ item.icon }}</span><span>{{ item.label }}</span>
      </button>
    </nav>
    <div class="sidebar-bottom">
      <div class="avatar" aria-hidden="true">{{ initial }}</div>
      <div>
        <b>{{ username }}</b>
        <small :class="`state-${connectionState}`">{{ connectionText }}</small>
      </div>
    </div>
  </aside>
</template>
