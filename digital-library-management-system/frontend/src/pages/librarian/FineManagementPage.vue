<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { accountApi, financeApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const fines = ref([])
const payments = ref([])
const tab = ref('fines')

const deskDialog = ref(false)
const deskCollegeId = ref('')
const deskAmount = ref('')
const deskNotes = ref('')
const busy = ref(false)

const receiptDialog = ref(false)
const selectedReceipt = ref(null)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [f, p] = await Promise.all([financeApi.searchFines({ size: 50 }), financeApi.allPayments({ size: 50 })])
    fines.value = f.content || []
    payments.value = p.content || []
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function recordDesk() {
  if (!deskCollegeId.value.trim() || Number(deskAmount.value) <= 0) {
    notify.warning('Enter a valid Member College ID and positive amount.')
    return
  }
  busy.value = true
  try {
    const member = await accountApi.memberByCollegeId(deskCollegeId.value.trim())
    const p = await financeApi.recordDeskPayment({ memberId: member.id, amount: Number(deskAmount.value), notes: deskNotes.value.trim() || null })
    notify.success(`Recorded ₹${Number(p.amount).toFixed(2)} — Receipt: ${p.receiptNumber}`)
    deskDialog.value = false
    deskCollegeId.value = ''
    deskAmount.value = ''
    deskNotes.value = ''
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    busy.value = false
  }
}

function showReceipt(item) {
  selectedReceipt.value = item
  receiptDialog.value = true
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Fines & Payments" subtitle="Track outstanding fines, desk-recorded payments, and Cashfree verified transactions.">
      <template #actions>
        <v-btn color="primary" variant="flat" prepend-icon="mdi-cash-register" @click="deskDialog = true">Record Desk Payment</v-btn>
      </template>
    </PageHeader>

    <v-tabs v-model="tab" color="primary" class="mb-4">
      <v-tab value="fines">Fines Ledger</v-tab>
      <v-tab value="payments">Payments &amp; Receipts</v-tab>
    </v-tabs>

    <DataTableCard
      v-if="tab === 'fines'"
      title="Fines"
      :headers="[{ title: 'Member', key: 'memberName' }, { title: 'College ID', key: 'memberCollegeId' }, { title: 'Type', key: 'fineType' }, { title: 'Amount', key: 'amount' }, { title: 'Paid', key: 'paidAmount' }, { title: 'Balance', key: 'balance' }, { title: 'Status', key: 'status' }]"
      :items="fines"
      :loading="loading"
      :error="error"
      @retry="load"
    >
      <template #item.amount="{ value }"><span class="tabular-nums">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.paidAmount="{ value }"><span class="tabular-nums">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.balance="{ value }"><span class="tabular-nums font-weight-semibold">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" size="x-small" /></template>
    </DataTableCard>

    <DataTableCard
      v-else
      title="Payments"
      :headers="[{ title: 'Order ID', key: 'orderId' }, { title: 'Receipt', key: 'receiptNumber' }, { title: 'Member', key: 'memberName' }, { title: 'Method', key: 'paymentMethod' }, { title: 'Amount', key: 'amount' }, { title: 'Status', key: 'status' }, { title: 'Action', key: 'actions', sortable: false }]"
      :items="payments"
      :loading="loading"
      @retry="load"
    >
      <template #item.receiptNumber="{ value }"><span class="tabular-nums">{{ value || '—' }}</span></template>
      <template #item.amount="{ value }"><span class="tabular-nums font-weight-semibold">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <v-btn size="small" variant="text" color="primary" @click="showReceipt(item)">Receipt</v-btn>
      </template>
    </DataTableCard>

    <v-dialog v-model="deskDialog" max-width="460">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-4">Record Desk Payment</h2>
        <v-text-field v-model="deskCollegeId" label="Member College ID *" class="mb-3" />
        <v-text-field v-model="deskAmount" type="number" step="0.01" min="0.01" label="Amount (₹) *" prefix="₹" class="mb-3" />
        <v-text-field v-model="deskNotes" label="Notes (optional)" class="mb-5" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="deskDialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="busy" @click="recordDesk">Record &amp; Issue Receipt</v-btn>
        </div>
      </v-card>
    </v-dialog>

    <v-dialog v-model="receiptDialog" max-width="480">
      <v-card v-if="selectedReceipt" class="libra-card pa-6">
        <div class="d-flex justify-space-between align-start mb-4">
          <div>
            <h2 class="text-h6 font-weight-semibold">Payment Receipt</h2>
            <div class="text-caption libra-muted tabular-nums">{{ selectedReceipt.orderId }}</div>
          </div>
          <StatusBadge :status="selectedReceipt.status" />
        </div>
        <v-divider class="mb-4" />
        <dl class="d-flex flex-column ga-2 text-body-2">
          <div class="d-flex justify-space-between"><dt class="libra-muted">Receipt No.</dt><dd class="tabular-nums font-weight-medium">{{ selectedReceipt.receiptNumber || 'Not issued' }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Amount</dt><dd class="tabular-nums font-weight-bold">₹{{ Number(selectedReceipt.amount).toFixed(2) }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Method</dt><dd>{{ selectedReceipt.paymentMethod }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Member</dt><dd>{{ selectedReceipt.memberName }} ({{ selectedReceipt.memberCollegeId }})</dd></div>
        </dl>
        <div class="d-flex justify-end ga-2 mt-5 no-print">
          <v-btn variant="text" @click="receiptDialog = false">Close</v-btn>
          <v-btn v-if="selectedReceipt.status === 'SUCCESSFUL'" color="primary" variant="flat" prepend-icon="mdi-printer" onclick="window.print()">Print</v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
