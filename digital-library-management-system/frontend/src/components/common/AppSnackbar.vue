<script setup>
import { useNotificationStore } from '@/stores/notifications'

const notifications = useNotificationStore()
</script>

<template>
  <v-snackbar
    v-model="notifications.visible"
    :color="notifications.current?.color || 'info'"
    :timeout="notifications.current?.timeout ?? 4000"
    location="bottom right"
    rounded="lg"
    role="status"
    aria-live="polite"
    @update:model-value="(val) => { if (!val) notifications.dismiss() }"
  >
    <span>{{ notifications.current?.message }}</span>
    <template #actions>
      <v-btn
        variant="text"
        size="small"
        density="compact"
        aria-label="Dismiss notification"
        @click="notifications.dismiss()"
      >
        Close
      </v-btn>
    </template>
  </v-snackbar>
</template>
