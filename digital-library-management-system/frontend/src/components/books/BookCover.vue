<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  title: { type: String, required: true },
  author: { type: String, default: '' },
  src: { type: String, default: '' },
  compact: { type: Boolean, default: false },
})

const failed = ref(false)
watch(() => props.src, () => { failed.value = false })
</script>

<template>
  <div class="libra-cover-box d-flex flex-column align-center justify-center text-center position-relative">
    <img
      v-if="src && !failed"
      :src="src"
      :alt="title"
      class="w-100 h-100"
      style="object-fit: cover;"
      @error="failed = true"
    />
    <div
      v-else
      class="w-100 h-100 d-flex flex-column align-center justify-space-between pa-3"
      style="background: linear-gradient(160deg, rgb(var(--v-theme-brand-chrome)) 0%, rgb(var(--v-theme-primary)) 100%); color: #FFFFFF;"
    >
      <div class="d-flex w-100 justify-space-between align-center">
        <span class="text-caption font-weight-semibold" style="opacity: 0.72; font-size: 10px !important; letter-spacing: 0.08em;">LIBRA</span>
        <v-icon icon="mdi-book-open-variant-outline" size="14" color="accent" />
      </div>
      <div class="my-auto px-1">
        <div
          class="font-weight-semibold"
          :style="{
            fontSize: compact ? '11px' : '13px',
            lineHeight: 1.25,
            display: '-webkit-box',
            WebkitLineClamp: 3,
            WebkitBoxOrient: 'vertical',
            overflow: 'hidden',
          }"
        >
          {{ title }}
        </div>
      </div>
      <div class="text-caption text-truncate w-100" style="opacity: 0.78; font-size: 10px !important;">
        {{ author || 'Library Edition' }}
      </div>
    </div>
  </div>
</template>
