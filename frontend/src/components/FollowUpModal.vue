<script setup lang="ts">
import { computed } from 'vue'
import { followUpAction, followUpLabel, followUpTone } from '../domain'
import type { Application } from '../types'
import BaseModal from './BaseModal.vue'

const props = defineProps<{
  tasks: Application[]
  range: 'overdue' | 'today' | 'week' | 'due'
  busyId: number | null
}>()

const emit = defineEmits<{
  complete: [application: Application]
  edit: [application: Application]
  close: []
}>()

const rangeLabel = computed(
  () => ({ overdue: '已逾期', today: '今天跟进', week: '未来 7 天', due: '今天要做' })[props.range],
)

const visibleTasks = computed(() =>
  props.tasks.filter((task) => {
    const tone = followUpTone(task)
    if (props.range === 'overdue') return tone === 'overdue'
    if (props.range === 'today') return tone === 'today'
    if (props.range === 'due') return tone === 'overdue' || tone === 'today'
    return tone === 'soon'
  }),
)
</script>

<template>
  <BaseModal labelled-by="follow-up-title" wide @close="emit('close')">
    <section class="follow-up-modal">
      <header>
        <div>
          <p class="eyebrow">下一步 · {{ rangeLabel }}</p>
          <h2 id="follow-up-title">跟进提醒</h2>
        </div>
        <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
      </header>

      <p class="follow-up-summary">
        {{ rangeLabel }} · 共 {{ visibleTasks.length }} 条。完成后会自动从列表移除。
      </p>

      <div v-if="visibleTasks.length" class="follow-up-items">
        <article v-for="task in visibleTasks" :key="task.id" class="follow-up-item" :class="followUpTone(task)">
          <div class="follow-up-main">
            <div class="follow-up-title">
              <b>{{ task.company }}</b>
              <span>{{ task.position }}</span>
            </div>
            <p>{{ followUpAction(task) }}</p>
            <small>{{ task.city || '城市未填写' }} · {{ task.source || '来源未填写' }}</small>
          </div>
          <div class="follow-up-side">
            <span class="follow-up-date">{{ followUpLabel(task) }}</span>
            <div class="follow-up-actions">
              <button type="button" class="text-button" @click="emit('edit', task)">编辑</button>
              <button
                type="button"
                class="primary follow-up-complete"
                :disabled="busyId === task.id"
                @click="emit('complete', task)"
              >
                {{ busyId === task.id ? '处理中…' : '标记完成' }}
              </button>
            </div>
          </div>
        </article>
      </div>
      <div v-else class="review-empty">这个时间范围内没有需要跟进的记录。</div>

      <footer>
        <button type="button" class="secondary" @click="emit('close')">关闭</button>
      </footer>
    </section>
  </BaseModal>
</template>
