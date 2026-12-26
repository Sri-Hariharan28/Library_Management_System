<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatCard from '@/components/common/StatCard.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { financeApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const summary = ref(null)
const fines = ref([])
const payments = ref([])
const payAmount = ref('')
const creating = ref(false)
const receiptDialog = ref(false)
const selectedReceipt = ref(null)

const fineHeaders = [
  { title: 'Type', key: 'fineType' },
  { title: 'Reason', key: 'reason' },
  { title: 'Assessed (₹)', key: 'amount' },
  { title: 'Paid (₹)', key: 'paidAmount' },
  { title: 'Balance (₹)', key: 'balance' },
  { title: 'Status', key: 'status' },
]

const payHeaders = [
  { title: 'Order ID', key: 'orderId' },
  { title: 'Receipt', key: 'receiptNumber' },
  { title: 'Method', key: 'paymentMethod' },
  { title: 'Amount (₹)', key: 'amount' },
  { title: 'Status', key: 'status' },
  { title: 'Actions', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [s, f, p] = await Promise.all([
      financeApi.mySummary(),
      financeApi.myFines({ size: 50 }),
      financeApi.myPayments({ size: 50 }),
    ])
    summary.value = s
    fines.value = f.content || []
    payments.value = p.content || []
    if (s.totalOutstanding > 0 && !payAmount.value) {
      payAmount.value = String(Number(s.totalOutstanding).toFixed(2))
    }
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function initiateCashfree() {
  const amt = Number(payAmount.value)
  if (!amt || amt < 1) {
    notify.warning('Enter a valid amount (minimum ₹1.00).')
    return
  }
  creating.value = true
  try {
    const order = await financeApi.createOrder({ amount: amt })
    notify.info(`Cashfree order ${order.orderId} created (Status: PENDING). Complete checkout using Cashfree SDK/session.`)
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    creating.value = false
  }
}

async function verify(orderId) {
  try {
    const updated = await financeApi.verifyOrder(orderId)
    notify.info(`Backend verification result: ${updated.status}`)
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

function showReceipt(p) {
  selectedReceipt.value = p
  receiptDialog.value = true
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      title="Fines & Payments"
      subtitle="Outstanding balances, partial or full Cashfree payments, and backend-verified receipts."
    />

    <div v-if="summary" class="libra-kpi-grid-4 mb-5">
      <StatCard
        label="Outstanding Balance"
        :value="`₹${Number(summary.totalOutstanding).toFixed(2)}`"
        icon="mdi-currency-inr"
        :color="summary.fineBlocked ? 'error' : 'warning'"
        :helper="summary.fineBlocked ? 'New borrowing blocked (> ₹100)' : 'Within ₹100 threshold'"
      />
      <StatCard
        label="Block Threshold"
        :value="`₹${Number(summary.blockThreshold).toFixed(2)}`"
        icon="mdi-shield-alert-outline"
        color="primary"
        helper="Strictly greater triggers block"
      />
      <StatCard
        label="Cashfree Gateway"
        :value="summary.cashfreeEnabled ? 'Ready' : 'Not Configured'"
        icon="mdi-credit-card-outline"
        :color="summary.cashfreeEnabled ? 'success' : 'secondary'"
        helper="Server-side verified only"
      />
      <StatCard
        label="Payment Records"
        :value="payments.length"
        icon="mdi-receipt-text-outline"
        color="info"
        helper="Includes pending & verified"
      />
    </div>

    <v-card v-if="summary && summary.totalOutstanding > 0" class="libra-card pa-5 mb-5">
      <h2 class="text-subtitle-1 font-weight-semibold mb-1">Pay Outstanding Fines (Cashfree)</h2>
      <p class="text-body-2 libra-muted mb-4">
        Supports both partial and full payments. A payment is never treated as paid until verified by the backend with Cashfree.
      </p>
      <div class="d-flex flex-column flex-sm-row ga-3 align-sm-end" style="max-width: 540px;">
        <v-text-field
          v-model="payAmount"
          type="number"
          step="0.01"
          min="1"
          :max="summary.totalOutstanding"
          label="Amount (₹)"
          prefix="₹"
        />
        <v-btn color="primary" variant="flat" size="large" :loading="creating" :disabled="!summary.cashfreeEnabled" @click="initiateCashfree">
          Pay with Cashfree
        </v-btn>
      </div>
      <div v-if="!summary.cashfreeEnabled" class="text-caption libra-muted mt-2">
        Cashfree credentials are not configured on the backend server yet. Payments can also be recorded at the Librarian Desk.
      </div>
    </v-card>

    <DataTableCard title="Fine Breakdown" :headers="fineHeaders" :items="fines" :loading="loading" :error="error" class="mb-5" @retry="load">
      <template #item.amount="{ value }"><span class="tabular-nums">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.paidAmount="{ value }"><span class="tabular-nums">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.balance="{ value }"><span class="tabular-nums font-weight-semibold">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" /></template>
    </DataTableCard>

    <DataTableCard title="Payment History & Receipts" :headers="payHeaders" :items="payments" :loading="loading" @retry="load">
      <template #item.orderId="{ value }"><span class="tabular-nums font-weight-medium">{{ value }}</span></template>
      <template #item.receiptNumber="{ value }"><span class="tabular-nums">{{ value || '—' }}</span></template>
      <template #item.amount="{ value }"><span class="tabular-nums font-weight-semibold">₹{{ Number(value).toFixed(2) }}</span></template>
      <template #item.status="{ value }"><StatusBadge :status="value" /></template>
      <template #item.actions="{ item }">
        <v-btn v-if="item.status === 'PENDING'" size="small" variant="tonal" color="warning" class="mr-2" @click="verify(item.orderId)">
          Verify Status
        </v-btn>
        <v-btn size="small" variant="text" color="primary" @click="showReceipt(item)">
          Receipt
        </v-btn>
      </template>
    </DataTableCard>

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
          <div class="d-flex justify-space-between"><dt class="libra-muted">Receipt No.</dt><dd class="tabular-nums font-weight-medium">{{ selectedReceipt.receiptNumber || 'Not issued (unverified)' }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Amount</dt><dd class="tabular-nums font-weight-bold">₹{{ Number(selectedReceipt.amount).toFixed(2) }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Method</dt><dd>{{ selectedReceipt.paymentMethod }}</dd></div>
          <div class="d-flex justify-space-between"><dt class="libra-muted">Member</dt><dd>{{ selectedReceipt.memberName }} ({{ selectedReceipt.memberCollegeId }})</dd></div>
        </dl>
        <v-alert v-if="selectedReceipt.status !== 'SUCCESSFUL'" type="warning" variant="tonal" density="compact" class="mt-4">
          This payment is not confirmed as successful and does not settle outstanding fines.
        </v-alert>
        <div class="d-flex justify-end ga-2 mt-5 no-print">
          <v-btn variant="text" @click="receiptDialog = false">Close</v-btn>
          <v-btn v-if="selectedReceipt.status === 'SUCCESSFUL'" color="primary" variant="flat" prepend-icon="mdi-printer" onclick="window.print()">
            Print
          </v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
