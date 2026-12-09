<script setup lang="ts">
defineProps<{
  overdue: number
  today: number
  week: number
}>()

const emit = defineEmits<{ open: [range: 'overdue' | 'today' | 'week'] }>()
</script>

<template>
  <section class="action-strip" aria-label="跟进提醒">
    <div class="action-heading">
      <span class="action-dot" :class="{ alert: overdue > 0 }" aria-hidden="true">!</span>
      <div><b>跟进提醒</b><small>先处理逾期和今天到期的下一步</small></div>
    </div>
    <button type="button" class="action-item" :class="{ urgent: overdue > 0 }" @click="emit('open', 'overdue')">
      <strong>{{ overdue }}</strong><span>条已逾期</span><em>处理 →</em>
    </button>
    <button type="button" class="action-item" :class="{ due: today > 0 }" @click="emit('open', 'today')">
      <strong>{{ today }}</strong><span>条今天跟进</span><em>查看 →</em>
    </button>
    <button type="button" class="action-item" @click="emit('open', 'week')">
      <strong>{{ week }}</strong><span>条 7 天内</span><em>安排 →</em>
    </button>
  </section>
</template>
