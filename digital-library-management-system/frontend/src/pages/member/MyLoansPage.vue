<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { loanApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const items = ref([])
const renewTarget = ref(null)
const renewDialog = ref(false)
const renewing = ref(false)

const headers = [
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Accession No.', key: 'accessionNumber' },
  { title: 'Issued', key: 'issueDate' },
  { title: 'Due Date', key: 'dueDate' },
  { title: 'Renewals', key: 'renewalCount' },
  { title: 'Status', key: 'status' },
  { title: 'Action', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await loanApi.myActive({ size: 20 })
    items.value = res.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function confirmRenew() {
  renewing.value = true
  try {
    const updated = await loanApi.renew(renewTarget.value.id)
    notify.success(`Loan renewed until ${updated.dueDate}.`)
    renewDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    renewing.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      title="My Borrowed Books"
      subtitle="Active loans, due dates, overdue indicators, and one-time renewal eligibility."
    >
      <template #actions>
        <v-btn variant="outlined" color="primary" to="/member/history" prepend-icon="mdi-history">
          Reading History
        </v-btn>
      </template>
    </PageHeader>

    <DataTableCard
      title="Active Loans"
      :headers="headers"
      :items="items"
      :loading="loading"
      :error="error"
      empty-title="No active loans"
      empty-description="You do not currently have any borrowed books."
      @retry="load"
    >
      <template #item.accessionNumber="{ value }">
        <span class="tabular-nums font-weight-medium">{{ value }}</span>
      </template>
      <template #item.dueDate="{ item }">
        <span class="tabular-nums" :class="{ 'text-error font-weight-semibold': item.overdueDays > 0 }">
          {{ item.dueDate }}
        </span>
        <div v-if="item.overdueDays > 0" class="text-caption text-error tabular-nums">
          {{ item.overdueDays }}d overdue (₹{{ Number(item.estimatedFine).toFixed(2) }})
        </div>
      </template>
      <template #item.renewalCount="{ item }">
        <span class="tabular-nums">{{ item.renewalCount }} / {{ item.maxRenewals }}</span>
      </template>
      <template #item.status="{ item }">
        <StatusBadge :status="item.overdueDays > 0 ? 'overdue' : item.status" />
      </template>
      <template #item.actions="{ item }">
        <v-btn
          v-if="item.eligibleForRenewal"
          size="small"
          color="primary"
          variant="tonal"
          prepend-icon="mdi-autorenew"
          @click="renewTarget = item; renewDialog = true"
        >
          Renew
        </v-btn>
        <span v-else class="text-caption libra-muted">{{ item.renewalBlockedReason || 'Not eligible' }}</span>
      </template>
    </DataTableCard>

    <ConfirmDialog
      v-model="renewDialog"
      title="Renew Loan"
      :message="`Renew '${renewTarget?.bookTitle || ''}' (${renewTarget?.accessionNumber || ''})? Renewal is allowed only once when no reservation exists.`"
      confirm-text="Renew Loan"
      icon="mdi-autorenew"
      :loading="renewing"
      @confirm="confirmRenew"
    />
  </section>
</template>
