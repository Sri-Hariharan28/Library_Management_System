<script setup>
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '—' },
  icon: { type: String, default: 'mdi-chart-box-outline' },
  color: { type: String, default: 'primary' },
  helper: { type: String, default: '' },
})
</script>

<template>
  <v-card class="libra-card pa-4 pa-sm-5 h-100">
    <div class="d-flex align-start justify-space-between ga-3">
      <div class="flex-grow-1" style="min-width: 0;">
        <div class="text-caption font-weight-semibold libra-muted text-truncate">
          {{ label }}
        </div>
        <div class="text-h4 font-weight-bold tabular-nums mt-2" style="line-height: 1.15;">
          {{ value }}
        </div>
        <div v-if="helper" class="text-caption libra-muted mt-1">
          {{ helper }}
        </div>
      </div>

      <v-avatar :color="color" variant="tonal" size="40" rounded="lg" aria-hidden="true">
        <v-icon :icon="icon" size="21" />
      </v-avatar>
    </div>

    <div v-if="$slots.footer" class="mt-3 pt-3" style="border-top: 1px solid rgb(var(--v-theme-outline));">
      <slot name="footer" />
    </div>
  </v-card>
</template>
