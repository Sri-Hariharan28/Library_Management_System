<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import { financeApi } from '@/services/api'
import { extractErrorMessage } from '@/services/apiClient'

const route = useRoute()
const loading = ref(true)
const error = ref('')
const payment = ref(null)

async function verify() {
  const orderId = route.query.order_id
  if (!orderId) {
    error.value = 'Missing order reference.'
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    payment.value = await financeApi.verifyOrder(String(orderId))
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

onMounted(verify)
</script>

<template>
  <section class="libra-main-container" style="max-width: 640px;">
    <PageHeader title="Payment Verification" subtitle="Confirming transaction status directly with the backend." />
    <StateLoading v-if="loading" type="detail" />
    <StateError v-else-if="error" :message="error" @retry="verify" />
    <v-card v-else-if="payment" class="libra-card pa-6 text-center">
      <StatusBadge :status="payment.status" size="default" class="mb-4" />
      <h2 class="text-h5 font-weight-semibold tabular-nums">₹{{ Number(payment.amount).toFixed(2) }}</h2>
      <p class="text-body-2 libra-muted mt-1">Order: {{ payment.orderId }}</p>
      <v-alert v-if="payment.status === 'PENDING'" type="warning" variant="tonal" class="text-left mt-4">
        Your payment is still <strong>Pending</strong>. It is not marked as paid and fines remain unchanged until verified.
      </v-alert>
      <v-alert v-else-if="payment.status === 'FAILED'" type="error" variant="tonal" class="text-left mt-4">
        Payment failed: {{ payment.failureReason || 'Please try again.' }}
      </v-alert>
      <div class="d-flex justify-center ga-3 mt-6">
        <v-btn v-if="payment.status === 'PENDING'" variant="tonal" color="warning" @click="verify">Refresh Status</v-btn>
        <v-btn color="primary" variant="flat" to="/member/fines">Back to Fines &amp; Payments</v-btn>
      </div>
    </v-card>
  </section>
</template>
