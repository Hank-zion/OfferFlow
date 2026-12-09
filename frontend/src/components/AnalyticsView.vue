<script setup lang="ts">
import { computed, ref } from 'vue'
import * as api from '../api'
import { applicationsToCsv, cityStats, countByStatus, sourceStats, STATUS_COLUMNS, todayIso } from '../domain'
import { downloadBlob, downloadText } from '../download'
import type { Application } from '../types'

const props = defineProps<{
  applications: Application[]
  canExportCalendar: boolean
}>()

const counts = computed(() => countByStatus(props.applications))
const statusStats = computed(() =>
  STATUS_COLUMNS.map((column) => ({ ...column, count: counts.value[column.key] })),
)
const cities = computed(() => cityStats(props.applications))
const sources = computed(() => sourceStats(props.applications))
const maxStatusCount = computed(() => Math.max(1, ...statusStats.value.map((item) => item.count)))

const calendarBusy = ref(false)
const exportError = ref('')

function exportCsv() {
  exportError.value = ''
  downloadText(`offerflow-applications-${todayIso()}.csv`, applicationsToCsv(props.applications), 'text/csv;charset=utf-8')
}

async function exportCalendar() {
  if (!props.canExportCalendar) {
    exportError.value = '登录并连接后端后才能导出日历。'
    return
  }
  calendarBusy.value = true
  exportError.value = ''
  try {
    const blob = await api.downloadCalendar()
    downloadBlob('offerflow-calendar.ics', blob)
  } catch (error) {
    exportError.value =
      error instanceof api.ApiError && error.status === 401
        ? '登录状态已失效，请重新登录后导出。'
        : '日历导出失败，请检查后端连接后重试。'
  } finally {
    calendarBusy.value = false
  }
}
</script>

<template>
  <section class="analytics-grid" aria-label="求职数据分析">
    <article class="analytics-card wide">
      <div class="section-heading">
        <div>
          <h2>招聘阶段分布</h2>
          <p>共 {{ applications.length }} 条记录</p>
        </div>
      </div>
      <div v-if="applications.length" class="status-bars">
        <div v-for="item in statusStats" :key="item.key" class="status-bar">
          <span>{{ item.label }}</span>
          <div>
            <i
              :class="item.color"
              :style="{ width: `${item.count ? (item.count / maxStatusCount) * 100 : 0}%` }"
            ></i>
          </div>
          <b>{{ item.count }}</b>
        </div>
      </div>
      <p v-else class="review-empty">还没有投递记录，添加记录后这里会显示阶段分布。</p>
    </article>

    <article class="analytics-card">
      <h2>城市分布</h2>
      <div v-if="cities.length" class="stat-list">
        <div v-for="item in cities" :key="item[0]"><span>{{ item[0] }}</span><b>{{ item[1] }}</b></div>
      </div>
      <p v-else class="review-empty">暂无城市数据。</p>
    </article>

    <article class="analytics-card">
      <h2>投递来源</h2>
      <div v-if="sources.length" class="stat-list">
        <div v-for="item in sources" :key="item[0]"><span>{{ item[0] }}</span><b>{{ item[1] }}</b></div>
      </div>
      <p v-else class="review-empty">暂无来源数据。</p>
    </article>

    <article class="analytics-card wide tool-card">
      <div class="section-heading">
        <div>
          <h2>导出与提醒</h2>
          <p>把下一步行动和面试安排导入手机日历，或导出 CSV 备份。</p>
        </div>
      </div>
      <div class="tool-actions">
        <button type="button" class="secondary" @click="exportCsv">导出 CSV</button>
        <button
          type="button"
          class="primary"
          :disabled="calendarBusy || !canExportCalendar"
          :title="canExportCalendar ? '导出 .ics 日历文件' : '登录并连接后端后可用'"
          @click="exportCalendar"
        >
          {{ calendarBusy ? '正在生成…' : '导出日历 (.ics)' }}
        </button>
      </div>
      <p v-if="exportError" class="form-error" role="alert">{{ exportError }}</p>
      <p class="tool-hint">日历包含面试时间，以及设置了“提醒日期”的下一步行动。</p>
    </article>
  </section>
</template>
