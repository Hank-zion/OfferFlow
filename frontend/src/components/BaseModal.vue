<script lang="ts">
const modalStack: symbol[] = []
</script>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

const props = withDefaults(
  defineProps<{
    labelledBy?: string
    wide?: boolean
    closeOnBackdrop?: boolean
  }>(),
  { wide: false, closeOnBackdrop: true },
)

const emit = defineEmits<{ close: [] }>()

const id = Symbol('modal')
const panel = ref<HTMLElement | null>(null)
let previousOverflow = ''

function onKeydown(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  if (modalStack[modalStack.length - 1] !== id) return
  event.preventDefault()
  emit('close')
}

onMounted(() => {
  if (modalStack.length === 0) {
    previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
  }
  modalStack.push(id)
  document.addEventListener('keydown', onKeydown)
  panel.value?.focus()
})

onBeforeUnmount(() => {
  const index = modalStack.indexOf(id)
  if (index >= 0) modalStack.splice(index, 1)
  document.removeEventListener('keydown', onKeydown)
  if (modalStack.length === 0) {
    document.body.style.overflow = previousOverflow
  }
})
</script>

<template>
  <div class="modal-backdrop" @click.self="props.closeOnBackdrop && emit('close')">
    <section
      ref="panel"
      class="modal"
      :class="{ 'modal-wide': wide }"
      role="dialog"
      aria-modal="true"
      :aria-labelledby="labelledBy"
      tabindex="-1"
    >
      <slot />
    </section>
  </div>
</template>
