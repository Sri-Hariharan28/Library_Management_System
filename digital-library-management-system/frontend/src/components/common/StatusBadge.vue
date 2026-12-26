<script setup>
import { computed } from 'vue'

const STATUS_MAP = Object.freeze({
  available: { label: 'Available', color: 'success', icon: 'mdi-check-circle-outline' },
  good: { label: 'Good', color: 'success', icon: 'mdi-check-circle-outline' },
  issued: { label: 'On Loan', color: 'info', icon: 'mdi-book-arrow-right-outline' },
  on_loan: { label: 'On Loan', color: 'info', icon: 'mdi-book-arrow-right-outline' },
  reserved: { label: 'Reserved', color: 'warning', icon: 'mdi-bookmark-outline' },
  waiting: { label: 'Waiting', color: 'info', icon: 'mdi-clock-outline' },
  queued: { label: 'Waiting', color: 'info', icon: 'mdi-clock-outline' },
  held: { label: 'Held (2-day)', color: 'warning', icon: 'mdi-package-variant-closed-check' },
  ready: { label: 'Ready for Pickup', color: 'warning', icon: 'mdi-package-variant-closed-check' },
  fulfilled: { label: 'Fulfilled', color: 'success', icon: 'mdi-check-all' },
  returned: { label: 'Returned', color: 'success', icon: 'mdi-book-check-outline' },
  overdue: { label: 'Overdue', color: 'error', icon: 'mdi-alert-circle-outline' },
  lost: { label: 'Lost', color: 'error', icon: 'mdi-book-off-outline' },
  damaged: { label: 'Damaged', color: 'error', icon: 'mdi-book-alert-outline' },
  retired: { label: 'Retired', color: 'secondary', icon: 'mdi-archive-outline' },
  low_stock: { label: 'Low Stock', color: 'warning', icon: 'mdi-alert-outline' },
  out_of_stock: { label: 'Out of Stock', color: 'error', icon: 'mdi-close-circle-outline' },
  unpaid: { label: 'Unpaid', color: 'error', icon: 'mdi-alert-circle-outline' },
  partially_paid: { label: 'Partially Paid', color: 'warning', icon: 'mdi-circle-half-full' },
  paid: { label: 'Paid', color: 'success', icon: 'mdi-check-circle-outline' },
  waived: { label: 'Waived', color: 'secondary', icon: 'mdi-handshake-outline' },
  pending: { label: 'Pending', color: 'warning', icon: 'mdi-clock-alert-outline' },
  pending_activation: { label: 'Pending Activation', color: 'warning', icon: 'mdi-account-clock-outline' },
  successful: { label: 'Successful', color: 'success', icon: 'mdi-check-decagram-outline' },
  failed: { label: 'Failed', color: 'error', icon: 'mdi-close-circle-outline' },
  approved: { label: 'Approved', color: 'success', icon: 'mdi-check-circle-outline' },
  consumed: { label: 'Used', color: 'info', icon: 'mdi-check-all' },
  rejected: { label: 'Rejected', color: 'error', icon: 'mdi-close-octagon-outline' },
  cancelled: { label: 'Cancelled', color: 'secondary', icon: 'mdi-cancel' },
  expired: { label: 'Expired', color: 'error', icon: 'mdi-timer-off-outline' },
  active: { label: 'Active', color: 'success', icon: 'mdi-check-circle-outline' },
  deactivated: { label: 'Deactivated', color: 'error', icon: 'mdi-account-off-outline' },
  inactive: { label: 'Inactive', color: 'error', icon: 'mdi-account-off-outline' },
  restricted: { label: 'Restricted', color: 'error', icon: 'mdi-shield-alert-outline' },
  eligible: { label: 'Eligible', color: 'success', icon: 'mdi-shield-check-outline' },
})

const props = defineProps({
  status: { type: String, required: true },
  label: { type: String, default: '' },
  variant: { type: String, default: 'tonal' },
  size: { type: String, default: 'small' },
})

const meta = computed(() => {
  const key = props.status.trim().toLowerCase().replace(/\s+/g, '_')
  return STATUS_MAP[key] || { label: props.status, color: 'secondary', icon: 'mdi-information-outline' }
})
</script>

<template>
  <v-chip :color="meta.color" :variant="variant" :size="size" class="font-weight-medium">
    <v-icon :icon="meta.icon" start size="14" aria-hidden="true" />
    <span>{{ label || meta.label }}</span>
  </v-chip>
</template>
