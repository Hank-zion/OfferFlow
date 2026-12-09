<script setup lang="ts">
import { computed } from 'vue'
import {
  followUpAction,
  followUpLabel,
  followUpTone,
  formatMonthDay,
  formatTime,
  staleApplications,
  staleDays,
  statusLabel,
  upcomingInterviews,
} from '../domain'
import type { Application, InterviewOverview } from '../types'

const props = defineProps<{
  applications: Application[]
  followUps: Application[]
  interviews: InterviewOverview[]
  busyId: number | null
}>()

const emit = defineEmits<{
  complete: [application: Application]
  edit: [application: Application]
  openInterviews: [application: Application]
  openFollowUps: [range: 'due' | 'week']
  create: []
}>()

const dueTasks = computed(() =>
  props.followUps.filter((task) => {
    const tone = followUpTone(task)
    return tone === 'overdue' || tone === 'today'
  }),
)

const weekTasks = computed(() => props.followUps.filter((task) => followUpTone(task) === 'soon'))

const upcoming = computed(() => upcomingInterviews(props.interviews))
const visibleUpcoming = computed(() => upcoming.value.slice(0, 5))

const stale = computed(() => staleApplications(props.applications))
const visibleStale = computed(() => stale.value.slice(0, 5))

function applicationFor(interview: InterviewOverview): Application | undefined {
  return props.applications.find((application) => application.id === interview.applicationId)
}

function review(interview: InterviewOverview) {
  const application = applicationFor(interview)
  if (application) emit('openInterviews', application)
}
</script>

<template>
  <section class="today-grid" aria-label="今日工作台">
    <article class="today-card today-followups">
      <header class="today-card-head">
        <div>
          <p class="today-kicker">优先处理</p>
          <h2>今天要做</h2>
        </div>
        <button v-if="dueTasks.length" type="button" class="text-button" @click="emit('openFollowUps', 'due')">
          全部 {{ dueTasks.length }} 条
        </button>
      </header>

      <div v-if="dueTasks.length" class="today-tasks">
        <article v-for="task in dueTasks" :key="task.id" class="today-task" :class="followUpTone(task)">
          <div class="today-task-main">
            <div class="today-task-title">
              <b>{{ task.company }}</b>
              <span>{{ task.position }}</span>
            </div>
            <p>{{ followUpAction(task) }}</p>
          </div>
          <div class="today-task-side">
            <span class="today-task-date" :class="followUpTone(task)">{{ followUpLabel(task) }}</span>
            <button type="button" class="text-button" @click="emit('edit', task)">编辑</button>
            <button
              type="button"
              class="primary today-task-done"
              :disabled="busyId === task.id"
              @click="emit('complete', task)"
            >
              {{ busyId === task.id ? '处理中…' : '完成' }}
            </button>
          </div>
        </article>
      </div>
      <p v-else-if="!applications.length" class="today-empty">
        还没有投递记录。
        <button type="button" class="text-button" @click="emit('create')">新增第一条 →</button>
      </p>
      <p v-else class="today-empty">今天没有到期跟进，可以安排未来 7 天的事情。</p>

      <div v-if="weekTasks.length" class="today-week">
        <span class="today-week-label">未来 7 天</span>
        <button
          v-for="task in weekTasks.slice(0, 3)"
          :key="task.id"
          type="button"
          class="today-chip"
          :class="followUpTone(task)"
          @click="emit('edit', task)"
        >
          {{ task.company }} · {{ followUpLabel(task) }}
        </button>
        <button
          v-if="weekTasks.length > 3"
          type="button"
          class="today-chip more"
          @click="emit('openFollowUps', 'week')"
        >
          +{{ weekTasks.length - 3 }}
        </button>
      </div>
    </article>

    <article class="today-card">
      <header class="today-card-head">
        <div>
          <p class="today-kicker">接下来</p>
          <h2>即将面试</h2>
        </div>
        <span class="panel-count">{{ upcoming.length }} 场</span>
      </header>

      <div v-if="visibleUpcoming.length" class="today-interviews">
        <div v-for="interview in visibleUpcoming" :key="interview.id" class="today-interview">
          <div class="today-date-block">
            <b>{{ formatMonthDay(interview.interviewedAt) }}</b>
            <span>{{ formatTime(interview.interviewedAt) }}</span>
          </div>
          <div class="today-interview-main">
            <b>{{ interview.company }}</b>
            <span>{{ interview.position }} · 第 {{ interview.roundNumber }} 轮</span>
          </div>
          <button type="button" class="text-button" @click="review(interview)">复盘</button>
        </div>
        <p v-if="upcoming.length > visibleUpcoming.length" class="today-more">
          还有 {{ upcoming.length - visibleUpcoming.length }} 场面试，可在“面试复盘”中查看。
        </p>
      </div>
      <p v-else class="today-empty">暂无即将到来的面试。</p>
    </article>

    <article class="today-card">
      <header class="today-card-head">
        <div>
          <p class="today-kicker">需要推动</p>
          <h2>长期未更新</h2>
        </div>
        <span class="panel-count">{{ stale.length }} 条</span>
      </header>

      <div v-if="visibleStale.length" class="today-stale-list">
        <div v-for="application in visibleStale" :key="application.id" class="today-stale">
          <div class="today-stale-main">
            <b>{{ application.company }}</b>
            <span>{{ application.position }} · {{ statusLabel(application.status) }}</span>
          </div>
          <span class="stale-days">{{ staleDays(application) }} 天</span>
          <button type="button" class="text-button" @click="emit('edit', application)">编辑</button>
        </div>
        <p v-if="stale.length > visibleStale.length" class="today-more">
          还有 {{ stale.length - visibleStale.length }} 条，可在“投递记录”中查看。
        </p>
      </div>
      <p v-else class="today-empty">进行中的投递都在近期更新过。</p>
    </article>
  </section>
</template>
