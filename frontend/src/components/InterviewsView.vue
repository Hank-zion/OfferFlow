<script setup lang="ts">
import { statusLabel } from '../domain'
import type { Application } from '../types'

defineProps<{ applications: Application[] }>()

const emit = defineEmits<{ open: [application: Application] }>()
</script>

<template>
  <section class="page-panel" aria-label="面试复盘">
    <div class="section-heading">
      <div>
        <h2>需要复盘的岗位</h2>
        <p>选择一个岗位查看或新增面试记录。</p>
      </div>
      <span class="panel-count">{{ applications.length }} 个岗位</span>
    </div>
    <div class="interview-grid">
      <article v-for="application in applications" :key="application.id" class="interview-card">
        <div class="company-logo" aria-hidden="true">{{ application.company.slice(0, 1) }}</div>
        <div>
          <h3>{{ application.position }}</h3>
          <p>{{ application.company }} · {{ application.city || '城市未填写' }}</p>
          <span class="tag">{{ statusLabel(application.status) }}</span>
        </div>
        <button type="button" class="primary" @click="emit('open', application)">查看复盘</button>
      </article>
      <div v-if="!applications.length" class="review-empty">
        暂无面试中的岗位，把投递推进到“面试中”或“Offer”后即可在这里记录复盘。
      </div>
    </div>
  </section>
</template>
