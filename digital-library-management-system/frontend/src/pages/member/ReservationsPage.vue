<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { reservationApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const items = ref([])
const cancelDialog = ref(false)
const target = ref(null)
const cancelling = ref(false)

const headers = [
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Queue #', key: 'queuePosition' },
  { title: 'Requested', key: 'requestedAt' },
  { title: 'Pickup Hold Deadline', key: 'holdExpiresAt' },
  { title: 'Status', key: 'status' },
  { title: 'Action', key: 'actions', sortable: false },
]

const fmt = (iso) => (iso ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await reservationApi.my({ size: 50 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function confirmCancel() {
  cancelling.value = true
  try {
    await reservationApi.cancel(target.value.id, 'Cancelled by member')
    notify.success('Reservation cancelled.')
    cancelDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    cancelling.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      title="My Reservations"
      subtitle="FIFO waitlist positions, 2-day pickup hold deadlines, and anytime cancellation."
    />

    <DataTableCard
      title="Reservations"
      :headers="headers"
      :items="items"
      :loading="loading"
      :error="error"
      empty-title="No reservations"
      empty-description="When a book has no available copies, reserve it from Explore Books to join the FIFO queue."
      @retry="load"
    >
      <template #item.queuePosition="{ item }">
        <span class="tabular-nums font-weight-semibold">
          {{ item.status === 'WAITING' ? `#${item.queuePosition}` : '—' }}
        </span>
      </template>
      <template #item.requestedAt="{ value }"><span class="tabular-nums">{{ fmt(value) }}</span></template>
      <template #item.holdExpiresAt="{ item }">
        <span v-if="item.status === 'HELD'" class="text-warning font-weight-semibold tabular-nums">
          {{ fmt(item.holdExpiresAt) }}
        </span>
        <span v-else class="libra-muted">—</span>
      </template>
      <template #item.status="{ value }"><StatusBadge :status="value" /></template>
      <template #item.actions="{ item }">
        <v-btn
          v-if="item.status === 'WAITING' || item.status === 'HELD'"
          size="small"
          color="error"
          variant="tonal"
          @click="target = item; cancelDialog = true"
        >
          Cancel
        </v-btn>
      </template>
    </DataTableCard>

    <ConfirmDialog
      v-model="cancelDialog"
      title="Cancel Reservation"
      :message="`Cancel your reservation for '${target?.bookTitle || ''}'? Held copies will be offered to the next member in the queue.`"
      confirm-text="Cancel Reservation"
      confirm-color="error"
      icon="mdi-bookmark-remove-outline"
      :loading="cancelling"
      @confirm="confirmCancel"
    />
  </section>
</template>
