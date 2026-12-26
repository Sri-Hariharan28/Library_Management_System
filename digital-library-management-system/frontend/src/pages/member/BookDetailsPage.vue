<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateError from '@/components/common/StateError.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import BookDetailPanel from '@/components/books/BookDetailPanel.vue'
import { catalogueApi, loanApi, reservationApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const route = useRoute()
const notify = useNotificationStore()

const loading = ref(true)
const error = ref('')
const detail = ref(null)
const eligibility = ref(null)
const alreadyBorrowed = ref(false)
const alreadyReserved = ref(false)

const reserveDialog = ref(false)
const reserving = ref(false)
const borrowing = ref(false)
const borrowReceiptDialog = ref(false)
const borrowReceipt = ref(null)

const copyHeaders = [
  { title: 'Accession No.', key: 'accessionNumber' },
  { title: 'Shelf Location', key: 'shelfLocation' },
  { title: 'Condition', key: 'conditionStatus' },
  { title: 'Status', key: 'circulationStatus' },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [d, elig, activeLoans, myRes] = await Promise.all([
      catalogueApi.getBook(route.params.bookId),
      loanApi.myEligibility(),
      loanApi.myActive({ size: 50 }),
      reservationApi.my({ size: 50 }),
    ])
    detail.value = d
    eligibility.value = elig
    alreadyBorrowed.value = (activeLoans.content || []).some((l) => l.bookId === d.book.id)
    alreadyReserved.value = (myRes.content || []).some(
      (r) => r.bookId === d.book.id && (r.status === 'WAITING' || r.status === 'HELD'),
    )
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function handleBorrow() {
  if (!detail.value?.book || borrowing.value) return
  borrowing.value = true
  try {
    const loan = await loanApi.borrow(detail.value.book.id)
    borrowReceipt.value = loan
    borrowReceiptDialog.value = true
    notify.success(`Borrowed "${loan.bookTitle}" (${loan.accessionNumber}) — Due ${loan.dueDate}.`)
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    borrowing.value = false
  }
}

async function confirmReserve() {
  reserving.value = true
  try {
    const r = await reservationApi.create(detail.value.book.id)
    notify.success(`Reservation placed (Queue #${r.queuePosition}).`)
    reserveDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    reserving.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      :title="detail?.book?.title || 'Book Details'"
      subtitle="Bibliographic metadata and physical copy availability."
      :breadcrumbs="[
        { title: 'Explore Books', to: '/member/catalogue' },
        { title: 'Book Details', disabled: true },
      ]"
    />

    <StateLoading v-if="loading" type="detail" />
    <StateError v-else-if="error" :message="error" @retry="load" />

    <v-row v-else-if="detail">
      <v-col cols="12" lg="4">
        <BookDetailPanel
          :book="detail.book"
          show-borrow
          show-reserve
          :eligibility="eligibility"
          :already-borrowed="alreadyBorrowed"
          :already-reserved="alreadyReserved"
          :borrowing="borrowing"
          :reserving="reserving"
          @borrow="handleBorrow"
          @reserve="reserveDialog = true"
        />
      </v-col>

      <v-col cols="12" lg="8">
        <v-card v-if="detail.book.description" class="libra-card pa-5 mb-5">
          <h2 class="text-subtitle-1 font-weight-semibold mb-2">Overview</h2>
          <p class="text-body-2 libra-muted mb-0">{{ detail.book.description }}</p>
        </v-card>

        <v-card class="libra-card overflow-hidden">
          <div class="px-5 py-4" style="border-bottom: 1px solid rgb(var(--v-theme-outline));">
            <h2 class="text-subtitle-1 font-weight-semibold mb-0">
              Physical Copies ({{ detail.copies.length }})
            </h2>
          </div>
          <v-data-table
            :headers="copyHeaders"
            :items="detail.copies"
            item-value="id"
            density="comfortable"
            class="bg-transparent"
          >
            <template #item.accessionNumber="{ value }">
              <span class="font-weight-semibold tabular-nums">{{ value }}</span>
            </template>
            <template #item.conditionStatus="{ value }">
              <StatusBadge :status="value" size="x-small" />
            </template>
            <template #item.circulationStatus="{ value }">
              <StatusBadge :status="value" size="x-small" />
            </template>
          </v-data-table>
        </v-card>
      </v-col>
    </v-row>

    <ConfirmDialog
      v-model="reserveDialog"
      title="Confirm Reservation"
      message="Join the FIFO queue for this title? Held copies must be collected within 2 days."
      confirm-text="Reserve"
      :loading="reserving"
      @confirm="confirmReserve"
    />

    <v-dialog v-model="borrowReceiptDialog" max-width="460">
      <v-card v-if="borrowReceipt" class="libra-card pa-6">
        <div class="d-flex align-center ga-3 mb-4">
          <v-avatar color="success" variant="tonal" size="44">
            <v-icon icon="mdi-check-circle-outline" size="24" />
          </v-avatar>
          <div>
            <h2 class="text-h6 font-weight-semibold mb-0">Book Borrowed Successfully</h2>
            <p class="text-caption libra-muted mb-0">Your loan is now active.</p>
          </div>
        </div>
        <dl class="d-flex flex-column ga-2 text-body-2 mb-5">
          <div class="d-flex justify-space-between ga-2">
            <dt class="libra-muted">Loan ID</dt>
            <dd class="font-weight-semibold tabular-nums">#{{ borrowReceipt.id }}</dd>
          </div>
          <div class="d-flex justify-space-between ga-2">
            <dt class="libra-muted">Book Title</dt>
            <dd class="font-weight-semibold text-right">{{ borrowReceipt.bookTitle }}</dd>
          </div>
          <div class="d-flex justify-space-between ga-2">
            <dt class="libra-muted">Accession No.</dt>
            <dd class="font-weight-semibold tabular-nums">{{ borrowReceipt.accessionNumber }}</dd>
          </div>
          <div class="d-flex justify-space-between ga-2">
            <dt class="libra-muted">Issue Date</dt>
            <dd class="tabular-nums">{{ borrowReceipt.issueDate }}</dd>
          </div>
          <div class="d-flex justify-space-between ga-2">
            <dt class="libra-muted">Due Date</dt>
            <dd class="font-weight-semibold text-primary tabular-nums">{{ borrowReceipt.dueDate }}</dd>
          </div>
        </dl>
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="borrowReceiptDialog = false">Close</v-btn>
          <v-btn color="primary" variant="flat" to="/member/loans" @click="borrowReceiptDialog = false">
            View My Borrowed Books
          </v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
