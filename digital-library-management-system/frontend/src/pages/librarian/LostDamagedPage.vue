<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { catalogueApi, loanApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const notify = useNotificationStore()
const accession = ref('')
const copyInfo = ref(null)
const incidentType = ref('LOST')
const chargeAmount = ref('')
const notes = ref('')
const submitting = ref(false)
const result = ref(null)

const loadingList = ref(false)
const incidents = ref([])

async function loadIncidents() {
  loadingList.value = true
  try {
    const [lostRes, dmgRes] = await Promise.all([
      catalogueApi.listCopies({ status: 'LOST', size: 50 }),
      catalogueApi.listCopies({ status: 'DAMAGED', size: 50 }),
    ])
    incidents.value = [...(lostRes.content || []), ...(dmgRes.content || [])]
  } catch {
    incidents.value = []
  } finally {
    loadingList.value = false
  }
}

async function lookup() {
  if (!accession.value.trim()) return
  try {
    copyInfo.value = await catalogueApi.copyByAccession(accession.value.trim())
  } catch (err) {
    copyInfo.value = null
    notify.error(extractErrorMessage(err))
  }
}

async function submit() {
  if (!copyInfo.value) return
  submitting.value = true
  try {
    result.value = await loanApi.reportLostDamaged({
      accessionNumber: copyInfo.value.accessionNumber,
      incidentType: incidentType.value,
      chargeAmount: chargeAmount.value !== '' ? Number(chargeAmount.value) : null,
      notes: notes.value.trim() || null,
    })
    notify.success(`Copy ${copyInfo.value.accessionNumber} marked as ${incidentType.value}.`)
    await Promise.all([lookup(), loadIncidents()])
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    submitting.value = false
  }
}

onMounted(loadIncidents)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      title="Lost & Damaged Books"
      subtitle="Dedicated workflow separated from normal book returns. No arbitrary replacement or damage fees are invented."
    />

    <v-card class="libra-card pa-6 mb-5" style="max-width: 820px;">
      <div class="d-flex ga-2 mb-4">
        <v-text-field v-model="accession" placeholder="Enter or scan Accession Number" prepend-inner-icon="mdi-barcode" @keydown.enter="lookup" />
        <v-btn color="primary" variant="tonal" size="large" @click="lookup">Find Copy</v-btn>
      </div>

      <v-card v-if="copyInfo" variant="outlined" class="pa-4 mb-5" style="border-color: rgb(var(--v-theme-outline));">
        <div class="d-flex justify-space-between align-start ga-2">
          <div>
            <div class="text-subtitle-1 font-weight-semibold">{{ copyInfo.bookTitle }}</div>
            <div class="text-caption libra-muted tabular-nums">{{ copyInfo.accessionNumber }} · Shelf: {{ copyInfo.shelfLocation || '—' }}</div>
          </div>
          <StatusBadge :status="copyInfo.circulationStatus" />
        </div>
      </v-card>

      <v-select
        v-model="incidentType"
        :items="[{ title: 'Lost Copy', value: 'LOST' }, { title: 'Damaged Copy', value: 'DAMAGED' }]"
        label="Incident Type"
        class="mb-4"
      />
      <v-text-field
        v-model="chargeAmount"
        type="number"
        step="0.01"
        min="0"
        label="Optional Approved Charge (₹) — leave blank if policy charge is unconfigured"
        prefix="₹"
        class="mb-4"
      />
      <v-textarea v-model="notes" label="Condition Notes / Incident Details" rows="3" class="mb-5" />

      <v-btn color="error" variant="flat" size="large" :loading="submitting" :disabled="!copyInfo" @click="submit">
        Record {{ incidentType }} Copy
      </v-btn>
    </v-card>

    <v-alert v-if="result" type="warning" variant="tonal" rounded="lg" class="mb-5" style="max-width: 820px;">
      Updated copy status: <strong>{{ result.resultingCopyStatus }}</strong> · Charge assessed: <strong class="tabular-nums">₹{{ Number(result.fineAssessed || 0).toFixed(2) }}</strong>.
    </v-alert>

    <DataTableCard
      title="Lost & Damaged Copies Register"
      :headers="[{ title: 'Accession No.', key: 'accessionNumber' }, { title: 'Book Title', key: 'bookTitle' }, { title: 'Condition', key: 'conditionStatus' }, { title: 'Status', key: 'circulationStatus' }, { title: 'Notes', key: 'notes' }]"
      :items="incidents"
      :loading="loadingList"
      empty-title="No lost or damaged copies recorded"
      empty-description="Copies marked LOST or DAMAGED will appear here."
      @retry="loadIncidents"
    >
      <template #item.accessionNumber="{ value }"><span class="tabular-nums font-weight-semibold">{{ value }}</span></template>
      <template #item.conditionStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.circulationStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.notes="{ value }">{{ value || '—' }}</template>
    </DataTableCard>
  </section>
</template>
