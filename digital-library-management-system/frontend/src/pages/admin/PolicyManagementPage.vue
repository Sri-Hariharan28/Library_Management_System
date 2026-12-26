<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { policyApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const form = ref(null)
const saving = ref(false)
const confirmOpen = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const p = await policyApi.current()
    form.value = {
      studentMaxBooks: p.studentMaxBooks,
      studentLoanDays: p.studentLoanDays,
      facultyMaxBooks: p.facultyMaxBooks,
      facultyLoanDays: p.facultyLoanDays,
      finePerDay: p.finePerDay,
      fineBlockThreshold: p.fineBlockThreshold,
      maxRenewals: p.maxRenewals,
      reservationHoldDays: p.reservationHoldDays,
      lostReplacementFee: p.lostReplacementFee,
      damagedFee: p.damagedFee,
    }
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await policyApi.update({
      ...form.value,
      lostReplacementFee: form.value.lostReplacementFee === '' ? null : form.value.lostReplacementFee,
      damagedFee: form.value.damagedFee === '' ? null : form.value.damagedFee,
    })
    notify.success('Library borrowing policies updated.')
    confirmOpen.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container" style="max-width: 920px;">
    <PageHeader title="Library Policies" subtitle="Configure borrowing limits, loan durations, fine rate, hold window, and optional lost/damaged fees." />
    <StateLoading v-if="loading" type="detail" />
    <StateError v-else-if="error" :message="error" @retry="load" />

    <v-card v-else-if="form" class="libra-card pa-6">
      <v-row>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.studentMaxBooks" type="number" min="1" label="Student Max Active Books" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.studentLoanDays" type="number" min="1" label="Student Loan Period (days)" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.facultyMaxBooks" type="number" min="1" label="Faculty Max Active Books" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.facultyLoanDays" type="number" min="1" label="Faculty Loan Period (days)" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.finePerDay" type="number" step="0.50" min="0" prefix="₹" label="Overdue Fine per Day" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.fineBlockThreshold" type="number" step="1" min="0" prefix="₹" label="Issue Block Threshold (strictly greater)" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.maxRenewals" type="number" min="0" label="Maximum Renewals per Loan" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model.number="form.reservationHoldDays" type="number" min="1" label="Reservation Pickup Hold (days)" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model="form.lostReplacementFee" type="number" step="0.01" min="0" prefix="₹" label="Lost Copy Fee (optional — blank if unset)" />
        </v-col>
        <v-col cols="12" sm="6">
          <v-text-field v-model="form.damagedFee" type="number" step="0.01" min="0" prefix="₹" label="Damaged Copy Fee (optional — blank if unset)" />
        </v-col>
      </v-row>
      <div class="d-flex justify-end mt-6">
        <v-btn color="primary" variant="flat" size="large" @click="confirmOpen = true">Save Policy Changes</v-btn>
      </div>
    </v-card>

    <ConfirmDialog
      v-model="confirmOpen"
      title="Confirm Policy Update"
      message="Save these borrowing policy changes? They will immediately apply to new circulation operations."
      confirm-text="Save Changes"
      :loading="saving"
      @confirm="save"
    />
  </section>
</template>
