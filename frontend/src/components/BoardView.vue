<script setup lang="ts">
import {
  canAdvance,
  followUpAction,
  followUpLabel,
  followUpTone,
  formatMonthDay,
  salaryLabel,
  STATUS_COLUMNS,
  statusLabel,
} from '../domain'
import type { Application, Status } from '../types'

const props = defineProps<{
  applications: Application[]
  busyId: number | null
}>()

const emit = defineEmits<{
  edit: [application: Application]
  advance: [application: Application]
  reject: [application: Application]
  remove: [application: Application]
  reviews: [application: Application]
  completeFollowUp: [application: Application]
  add: [status: Status]
}>()

function applicationsFor(status: Status): Application[] {
  return props.applications.filter((application) => application.status === status)
}
</script>

<template>
  <section class="board" aria-label="求职进度看板">
    <div
      v-for="column in STATUS_COLUMNS"
      :key="column.key"
      class="column"
      :style="{ '--status-color': column.hex }"
    >
      <header>
        <div class="column-title"><i :class="column.color" aria-hidden="true"></i>{{ column.label }}</div>
        <span>{{ applicationsFor(column.key).length }}</span>
      </header>
      <div class="cards">
        <article
          v-for="application in applicationsFor(column.key)"
          :key="application.id"
          class="job-card"
          :aria-busy="busyId === application.id"
        >
          <div class="card-heading">
            <div class="company-logo" aria-hidden="true">{{ application.company.slice(0, 1) }}</div>
            <div class="card-actions">
              <button type="button" title="编辑投递" aria-label="编辑投递" @click="emit('edit', application)">✎</button>
              <button
                v-if="canAdvance(application.status)"
                type="button"
                title="推进到下一阶段"
                aria-label="推进到下一阶段"
                :disabled="busyId === application.id"
                @click="emit('advance', application)"
              >
                →
              </button>
              <button
                v-if="canAdvance(application.status)"
                type="button"
                title="标记为已拒绝"
                aria-label="标记为已拒绝"
                :disabled="busyId === application.id"
                @click="emit('reject', application)"
              >
                ×
              </button>
              <button type="button" title="删除投递" aria-label="删除投递" @click="emit('remove', application)">⌫</button>
            </div>
          </div>
          <h2>{{ application.position }}</h2>
          <b>{{ application.company }}</b>
          <p class="meta">
            {{ application.city || '城市未填写' }} · {{ application.source || '来源未填写' }}
          </p>
          <p v-if="salaryLabel(application.salaryMin, application.salaryMax)" class="meta salary">
            薪资 {{ salaryLabel(application.salaryMin, application.salaryMax) }}
          </p>
          <div v-if="application.nextActionAt" class="follow-up" :class="followUpTone(application)">
            <span class="follow-up-label">{{ followUpLabel(application) }}</span>
            <span class="follow-up-text" :title="followUpAction(application)">{{ followUpAction(application) }}</span>
            <button
              type="button"
              class="follow-up-done"
              title="标记跟进完成"
              aria-label="标记跟进完成"
              @click="emit('completeFollowUp', application)"
            >
              ✓
            </button>
          </div>
          <p class="note">{{ application.note || '暂无备注' }}</p>
          <footer>
            <button type="button" class="review-link" @click="emit('reviews', application)">复盘</button>
            <span>{{ formatMonthDay(application.appliedAt) }}</span>
            <span class="tag">{{ statusLabel(application.status) }}</span>
          </footer>
        </article>
        <button v-if="!applicationsFor(column.key).length" type="button" class="empty" @click="emit('add', column.key)">
          ＋ 添加记录
        </button>
      </div>
    </div>
  </section>
</template>
