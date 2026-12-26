<script setup>
import { onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { overrideApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const status = ref('PENDING')
const items = ref([])

const reviewDialog = ref(false)
const target = ref(null)
const remarks = ref('')
const busy = ref(false)

const headers = [
  { title: 'Member', key: 'memberName' },
  { title: 'College ID', key: 'memberCollegeId' },
  { title: 'Requested By', key: 'requestedByName' },
  { title: 'Restriction', key: 'restrictionType' },
  { title: 'Reason', key: 'reason' },
  { title: 'Status', key: 'status' },
  { title: 'Action', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await overrideApi.listForAdmin({ status: status.value || undefined, size: 50 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function decide(approve) {
  busy.value = true
  try {
    await overrideApi.review(target.value.id, { approve, adminRemarks: remarks.value.trim() || null })
    notify.success(approve ? 'Override request approved.' : 'Override request rejected.')
    reviewDialog.value = false
    remarks.value = ''
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    busy.value = false
  }
}

watch(status, load)
onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Override Approvals" subtitle="Admin-only review of librarian borrowing restriction override requests." />
    <v-card class="libra-card pa-4 mb-4">
      <v-select v-model="status" :items="['PENDING', 'APPROVED', 'REJECTED', 'CONSUMED']" label="Status Filter" clearable density="compact" style="max-width: 220px;" />
    </v-card>

    <DataTableCard title="Override Requests" :headers="headers" :items="items" :loading="loading" :error="error" @retry="load">
      <template #item.status="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <v-btn v-if="item.status === 'PENDING'" size="small" color="primary" variant="tonal" @click="target = item; reviewDialog = true">Review</v-btn>
        <span v-else class="text-caption libra-muted">{{ item.adminRemarks || 'Reviewed' }}</span>
      </template>
    </DataTableCard>

    <v-dialog v-model="reviewDialog" max-width="520">
      <v-card v-if="target" class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-3">Review Override Request</h2>
        <dl class="d-flex flex-column ga-2 text-body-2 mb-4">
          <div class="d-flex justify-space-between"><dt class="libra-muted">Member</dt><dd class="font-weight-semibold">{{ target.memberName }} ({{ target.memberCollegeId }})</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Requested By</dt><dd>{{ target.requestedByName }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Restriction</dt><dd>{{ target.restrictionType }}</dd></div>
          <div v-if="target.restrictionSnapshot"><dt class="libra-muted">Snapshot</dt><dd>{{ target.restrictionSnapshot }}</dd></div>
          <div><dt class="libra-muted">Reason</dt><dd>{{ target.reason }}</dd></div>
        </dl>
        <v-textarea v-model="remarks" label="Admin Remarks (optional)" rows="2" class="mb-5" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="reviewDialog = false">Cancel</v-btn>
          <v-btn color="error" variant="tonal" :loading="busy" @click="decide(false)">Reject</v-btn>
          <v-btn color="success" variant="flat" :loading="busy" @click="decide(true)">Approve</v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
