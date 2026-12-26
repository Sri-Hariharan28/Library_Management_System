<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchFilterBar from '@/components/common/SearchFilterBar.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import StateLoading from '@/components/common/StateLoading.vue'
import StateEmpty from '@/components/common/StateEmpty.vue'
import StateError from '@/components/common/StateError.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import BookCard from '@/components/books/BookCard.vue'
import BookDetailPanel from '@/components/books/BookDetailPanel.vue'
import { catalogueApi, loanApi, reservationApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const route = useRoute()
const notify = useNotificationStore()

const loading = ref(true)
const error = ref('')
const result = ref({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
const categories = ref([])
const authors = ref([])
const selectedBook = ref(null)

const eligibility = ref(null)
const borrowedBookIds = ref(new Set())
const reservedBookIds = ref(new Set())

const tab = ref(route.query.newArrivals === 'true' ? 'new' : 'all')
const query = ref(String(route.query.q || ''))
const authorId = ref(route.query.authorId ? Number(route.query.authorId) : null)
const categoryId = ref(route.query.categoryId ? Number(route.query.categoryId) : null)
const availableOnly = ref(false)
const sortBy = ref('title')
const sortDir = ref('asc')
const page = ref(0)

const reserveDialog = ref(false)
const reserveTarget = ref(null)
const reserving = ref(false)

const borrowingBookId = ref(null)
const borrowReceiptDialog = ref(false)
const borrowReceipt = ref(null)

const canBorrow = computed(() => Boolean(eligibility.value?.eligibleToBorrow))
const borrowDisabledReason = computed(() => eligibility.value?.blockingReason || '')

const selectedAuthorName = computed(() => authors.value.find((a) => a.id === authorId.value)?.name || '')
const selectedDomainName = computed(() => categories.value.find((c) => c.id === categoryId.value)?.name || '')
const hasActiveFilters = computed(() =>
  Boolean(query.value.trim() || authorId.value || categoryId.value || availableOnly.value),
)

async function loadMemberContext() {
  try {
    const [elig, activeLoans, myRes] = await Promise.all([
      loanApi.myEligibility(),
      loanApi.myActive({ size: 50 }),
      reservationApi.my({ size: 50 }),
    ])
    eligibility.value = elig
    borrowedBookIds.value = new Set((activeLoans.content || []).map((l) => l.bookId))
    reservedBookIds.value = new Set(
      (myRes.content || [])
        .filter((r) => r.status === 'WAITING' || r.status === 'HELD')
        .map((r) => r.bookId),
    )
  } catch {
    eligibility.value = null
  }
}

async function loadFilters() {
  try {
    const [catRes, authRes] = await Promise.all([
      catalogueApi.listCategories({ size: 200 }),
      catalogueApi.listAuthors({ size: 200 }),
    ])
    categories.value = catRes.content || []
    authors.value = authRes.content || []
  } catch {
    categories.value = []
    authors.value = []
  }
}

async function fetchBooks() {
  loading.value = true
  error.value = ''
  try {
    const data = await catalogueApi.searchBooks({
      q: query.value || undefined,
      authorId: authorId.value || undefined,
      categoryId: categoryId.value || undefined,
      newArrivals: tab.value === 'new',
      availableOnly: availableOnly.value,
      sortBy: sortBy.value,
      sortDir: sortDir.value,
      page: page.value,
      size: 10,
    })
    result.value = data
    if (data.content?.length) {
      selectedBook.value = data.content.find((b) => b.id === selectedBook.value?.id) || data.content[0]
    } else {
      selectedBook.value = null
    }
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  query.value = ''
  authorId.value = null
  categoryId.value = null
  availableOnly.value = false
  sortBy.value = 'title'
  sortDir.value = 'asc'
  page.value = 0
}

async function handleBorrow(book) {
  if (!book || borrowingBookId.value) return
  borrowingBookId.value = book.id
  try {
    const loan = await loanApi.borrow(book.id)
    borrowReceipt.value = loan
    borrowReceiptDialog.value = true
    notify.success(`Borrowed "${loan.bookTitle}" (Accession ${loan.accessionNumber}) — Due ${loan.dueDate}.`)
    await Promise.all([loadMemberContext(), fetchBooks()])
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    borrowingBookId.value = null
  }
}

function promptReserve(book) {
  reserveTarget.value = book
  reserveDialog.value = true
}

async function confirmReserve() {
  if (!reserveTarget.value) return
  reserving.value = true
  try {
    const r = await reservationApi.create(reserveTarget.value.id)
    notify.success(`Reserved "${reserveTarget.value.title}" (Queue #${r.queuePosition}).`)
    reserveDialog.value = false
    await Promise.all([loadMemberContext(), fetchBooks()])
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    reserving.value = false
  }
}

watch([tab, query, authorId, categoryId, availableOnly, sortBy, sortDir], () => {
  page.value = 0
  fetchBooks()
})
watch(page, fetchBooks)

onMounted(async () => {
  await Promise.all([loadFilters(), loadMemberContext()])
  await fetchBooks()
})
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      title="Explore Books"
      subtitle="Online Public Access Catalogue (OPAC) · Filter by author, domain/subject, title, or ISBN-13 (10 per page)."
    />

    <v-alert
      v-if="eligibility && !eligibility.eligibleToBorrow"
      type="warning"
      variant="tonal"
      border="start"
      rounded="lg"
      class="mb-4"
    >
      <div class="d-flex flex-wrap align-center justify-space-between ga-2">
        <span>{{ eligibility.blockingReason }}</span>
        <v-btn v-if="eligibility.fineBlocked" size="small" color="primary" variant="flat" to="/member/fines">
          Pay Fines
        </v-btn>
      </div>
    </v-alert>

    <v-card class="libra-card pa-4 pa-sm-5 mb-5">
      <div class="d-flex flex-wrap align-center justify-space-between ga-3 mb-4">
        <v-tabs v-model="tab" color="primary" density="compact">
          <v-tab value="all">All Books</v-tab>
          <v-tab value="new">New Arrivals (30 Days)</v-tab>
        </v-tabs>
        <div class="d-flex align-center ga-3 text-caption libra-muted tabular-nums">
          <span v-if="eligibility">
            Loans: <strong>{{ eligibility.activeLoans }} / {{ eligibility.maxLoans }}</strong>
          </span>
          <span>{{ result.totalElements }} matching title{{ result.totalElements === 1 ? '' : 's' }}</span>
        </div>
      </div>

      <SearchFilterBar
        v-model="query"
        placeholder="Search book title, author name, ISBN-13, or domain..."
        show-reset
        @reset="resetFilters"
      >
        <template #filters>
          <v-autocomplete
            v-model="authorId"
            :items="authors"
            item-title="name"
            item-value="id"
            label="Author"
            clearable
            density="compact"
            hide-details
            style="min-width: 195px;"
          />
          <v-select
            v-model="categoryId"
            :items="categories"
            item-title="name"
            item-value="id"
            label="Domain"
            clearable
            density="compact"
            hide-details
            style="min-width: 195px;"
          />
          <v-select
            v-model="sortBy"
            :items="[{ title: 'Sort: Title', value: 'title' }, { title: 'Sort: Year', value: 'publicationYear' }]"
            item-title="title"
            item-value="value"
            density="compact"
            hide-details
            style="min-width: 135px;"
          />
          <v-switch
            v-model="availableOnly"
            label="Available only"
            color="primary"
            density="compact"
            hide-details
            class="ml-1"
          />
        </template>
      </SearchFilterBar>

      <!-- Active Filter Chips -->
      <div v-if="hasActiveFilters" class="d-flex flex-wrap align-center ga-2 mt-3">
        <span class="text-caption libra-muted">Active filters:</span>
        <v-chip v-if="query.trim()" size="small" closable color="primary-soft" @click:close="query = ''">
          Search: "{{ query.trim() }}"
        </v-chip>
        <v-chip v-if="selectedAuthorName" size="small" closable color="primary-soft" @click:close="authorId = null">
          Author: {{ selectedAuthorName }}
        </v-chip>
        <v-chip v-if="selectedDomainName" size="small" closable color="primary-soft" @click:close="categoryId = null">
          Domain: {{ selectedDomainName }}
        </v-chip>
        <v-chip v-if="availableOnly" size="small" closable color="success" variant="tonal" @click:close="availableOnly = false">
          Available only
        </v-chip>
        <v-btn variant="text" size="x-small" color="primary" @click="resetFilters">Clear All</v-btn>
      </div>
    </v-card>

    <StateLoading v-if="loading" type="cards" :count="8" />
    <StateError v-else-if="error" :message="error" @retry="fetchBooks" />
    <v-card v-else-if="!result.content.length" class="libra-card">
      <StateEmpty
        icon="mdi-book-search-outline"
        title="No matching books found"
        :description="hasActiveFilters
          ? 'No books match your current combination of search text, author, domain/category, and availability filters.'
          : 'Try adding books or resetting filters.'"
      >
        <template #action>
          <v-btn color="primary" variant="tonal" @click="resetFilters">Reset Filters</v-btn>
        </template>
      </StateEmpty>
    </v-card>

    <v-row v-else>
      <v-col cols="12" lg="8">
        <div class="libra-book-grid">
          <BookCard
            v-for="book in result.content"
            :key="book.id"
            :book="book"
            :selected="selectedBook?.id === book.id"
            show-actions
            :already-borrowed="borrowedBookIds.has(book.id)"
            :already-reserved="reservedBookIds.has(book.id)"
            :can-borrow="canBorrow"
            :borrow-disabled-reason="borrowDisabledReason"
            :borrowing="borrowingBookId === book.id"
            :reserving="reserving && reserveTarget?.id === book.id"
            @select="selectedBook = book"
            @borrow="handleBorrow"
            @reserve="promptReserve"
          />
        </div>
        <PaginationBar
          :page="result.page"
          :total-pages="result.totalPages"
          :total-elements="result.totalElements"
          :size="result.size"
          @update:page="(p) => (page = p)"
        />
      </v-col>

      <v-col cols="12" lg="4">
        <div style="position: sticky; top: 80px;">
          <BookDetailPanel
            v-if="selectedBook"
            :book="selectedBook"
            show-borrow
            show-reserve
            :eligibility="eligibility"
            :already-borrowed="borrowedBookIds.has(selectedBook.id)"
            :already-reserved="reservedBookIds.has(selectedBook.id)"
            :borrowing="borrowingBookId === selectedBook.id"
            :reserving="reserving"
            :detail-route="`/member/books/${selectedBook.id}`"
            @borrow="handleBorrow"
            @reserve="promptReserve"
          />
        </div>
      </v-col>
    </v-row>

    <ConfirmDialog
      v-model="reserveDialog"
      title="Reserve Book Title"
      :message="`Join the FIFO reservation queue for '${reserveTarget?.title || ''}'? When a copy is returned, it will be held for 2 days.`"
      confirm-text="Confirm Reservation"
      icon="mdi-bookmark-plus-outline"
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
          <v-btn variant="text" @click="borrowReceiptDialog = false">Keep Browsing</v-btn>
          <v-btn color="primary" variant="flat" to="/member/loans" @click="borrowReceiptDialog = false">
            View My Borrowed Books
          </v-btn>
        </div>
      </v-card>
    </v-dialog>
  </section>
</template>
