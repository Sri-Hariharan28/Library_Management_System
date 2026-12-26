<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { accountApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const items = ref([])

const activateDialog = ref(false)
const rejectDialog = ref(false)
const target = ref(null)
const rejectReason = ref('')
const busy = ref(false)

const headers = [
  { title: 'College ID', key: 'collegeId' },
  { title: 'Name', key: 'fullName' },
  { title: 'Email', key: 'email' },
  { title: 'Department', key: 'department' },
  { title: 'Type', key: 'memberType' },
  { title: 'Status', key: 'accountStatus' },
  { title: 'Actions', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await accountApi.pendingMembers({ size: 50 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function confirmActivate() {
  busy.value = true
  try {
    await accountApi.activateMember(target.value.id)
    notify.success(`Activated ${target.value.fullName}.`)
    activateDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    busy.value = false
  }
}

async function confirmReject() {
  busy.value = true
  try {
    await accountApi.rejectMember(target.value.id, rejectReason.value.trim() || null)
    notify.info(`Rejected registration for ${target.value.fullName}.`)
    rejectDialog.value = false
    rejectReason.value = ''
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Pending Activations" subtitle="Approve or reject newly registered member accounts." />
    <DataTableCard
      title="Awaiting Librarian Approval"
      :headers="headers"
      :items="items"
      :loading="loading"
      :error="error"
      empty-title="No pending activations"
      empty-description="All member registration requests have been processed."
      @retry="load"
    >
      <template #item.collegeId="{ value }"><span class="tabular-nums font-weight-semibold">{{ value }}</span></template>
      <template #item.accountStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <div class="d-flex ga-2">
          <v-btn size="small" color="success" variant="flat" @click="target = item; activateDialog = true">Approve</v-btn>
          <v-btn size="small" color="error" variant="tonal" @click="target = item; rejectDialog = true">Reject</v-btn>
        </div>
      </template>
    </DataTableCard>

    <ConfirmDialog v-model="activateDialog" title="Activate Member" :message="`Activate account for ${target?.fullName || ''} (${target?.collegeId || ''})?`" confirm-color="success" confirm-text="Activate" :loading="busy" @confirm="confirmActivate" />

    <v-dialog v-model="rejectDialog" max-width="460">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-2">Reject Registration</h2>
        <v-textarea v-model="rejectReason" label="Reason (optional)" rows="2" class="mb-4" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="rejectDialog = false">Cancel</v-btn>
          <v-btn color="error" variant="flat" :loading="busy" @click="confirmReject">Reject</v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
