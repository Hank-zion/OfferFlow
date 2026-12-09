<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  totalApplied: number
  interviewing: number
  offers: number
  conversion: number
  connected: boolean
  demoMode: boolean
}>()

const totalHint = computed(() =>
  props.connected ? '你的求职记录' : props.demoMode ? '示例数据' : '暂不可用',
)
const conversionHint = computed(() =>
  props.connected ? '按当前记录计算' : props.demoMode ? '示例数据，仅供预览' : '暂不可用',
)
</script>

<template>
  <section class="metrics" aria-label="求职数据概览">
    <article class="metric-card">
      <div class="metric-head">
        <span class="metric-icon tone-blue" aria-hidden="true">↗</span>
        <p>累计投递</p>
      </div>
      <strong>{{ totalApplied }}</strong>
      <span class="metric-hint">{{ totalHint }}</span>
    </article>
    <article class="metric-card">
      <div class="metric-head">
        <span class="metric-icon tone-amber" aria-hidden="true">◷</span>
        <p>面试进行中</p>
      </div>
      <strong>{{ interviewing }}</strong>
      <span class="metric-hint">需要准备</span>
    </article>
    <article class="metric-card">
      <div class="metric-head">
        <span class="metric-icon tone-green" aria-hidden="true">✓</span>
        <p>已获 Offer</p>
      </div>
      <strong>{{ offers }}</strong>
      <span class="metric-hint">继续跟进</span>
    </article>
    <article class="metric-card">
      <div class="metric-head">
        <span class="metric-icon tone-violet" aria-hidden="true">％</span>
        <p>Offer 转化率</p>
      </div>
      <strong>{{ conversion }}<small>%</small></strong>
      <span class="metric-hint">{{ conversionHint }}</span>
    </article>
  </section>
</template>
