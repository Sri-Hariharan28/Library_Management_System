<script setup>
defineProps({
  title: {
    type: String,
    default: 'Unable to load data',
  },
  message: {
    type: String,
    default: 'Please try again in a moment.',
  },
  showRetry: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['retry'])
</script>

<template>
  <v-alert
    type="error"
    variant="tonal"
    border="start"
    rounded="lg"
    role="alert"
    class="pa-4"
  >
    <div class="d-flex flex-column flex-sm-row align-start align-sm-center justify-space-between ga-3">
      <div>
        <div class="text-subtitle-2 font-weight-semibold">{{ title }}</div>
        <div class="text-body-2 mt-1">{{ message }}</div>
      </div>
      <v-btn
        v-if="showRetry"
        color="error"
        variant="outlined"
        size="small"
        prepend-icon="mdi-refresh"
        @click="emit('retry')"
      >
        Retry
      </v-btn>
    </div>
  </v-alert>
</template>
