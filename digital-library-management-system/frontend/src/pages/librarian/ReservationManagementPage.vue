<script setup>
import { onMounted, ref, watch } from 'vue'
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
const status = ref(null)
const items = ref([])
const cancelDialog = ref(false)
const target = ref(null)

const headers = [
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Member', key: 'memberName' },
  { title: 'College ID', key: 'memberCollegeId' },
  { title: 'Queue #', key: 'queuePosition' },
  { title: 'Requested', key: 'requestedAt' },
  { title: 'Hold Expires', key: 'holdExpiresAt' },
  { title: 'Status', key: 'status' },
  { title: 'Action', key: 'actions', sortable: false },
]

const fmt = (iso) => (iso ? new Date(iso).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' }) : '—')

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await reservationApi.queue({ status: status.value || undefined, size: 50 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function expireNow() {
  try {
    const res = await reservationApi.expireHolds()
    notify.info(`Expired ${res.expiredCount} overdue hold(s).`)
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

async function confirmCancel() {
  try {
    await reservationApi.cancel(target.value.id, 'Cancelled by librarian')
    notify.success('Reservation cancelled.')
    cancelDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

watch(status, load)
onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Reservation Requests (FIFO)" subtitle="Manage waiting queues and 2-day pickup holds.">
      <template #actions>
        <v-btn variant="outlined" color="warning" prepend-icon="mdi-timer-off-outline" @click="expireNow">
          Run Hold Expiry Check
        </v-btn>
      </template>
    </PageHeader>

    <v-card class="libra-card pa-4 mb-4">
      <v-select
        v-model="status"
        :items="['WAITING', 'HELD', 'FULFILLED', 'CANCELLED', 'EXPIRED']"
        label="Filter by Status"
        clearable
        density="compact"
        style="max-width: 240px;"
      />
    </v-card>

    <DataTableCard title="Reservation Queue" :headers="headers" :items="items" :loading="loading" :error="error" @retry="load">
      <template #item.queuePosition="{ item }"><span class="tabular-nums font-weight-semibold">{{ item.status === 'WAITING' ? `#${item.queuePosition}` : '—' }}</span></template>
      <template #item.requestedAt="{ value }"><span class="tabular-nums">{{ fmt(value) }}</span></template>
      <template #item.holdExpiresAt="{ item }"><span class="tabular-nums">{{ item.status === 'HELD' ? fmt(item.holdExpiresAt) : '—' }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <v-btn v-if="item.status === 'WAITING' || item.status === 'HELD'" size="small" variant="text" color="error" @click="target = item; cancelDialog = true">Cancel</v-btn>
      </template>
    </DataTableCard>

    <ConfirmDialog v-model="cancelDialog" title="Cancel Reservation" message="Cancel this reservation and advance the FIFO queue?" confirm-color="error" confirm-text="Cancel" @confirm="confirmCancel" />
  </section>
</template>
