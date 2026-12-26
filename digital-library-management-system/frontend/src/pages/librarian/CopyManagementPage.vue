<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchFilterBar from '@/components/common/SearchFilterBar.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EditInventoryDialog from '@/components/books/EditInventoryDialog.vue'
import { catalogueApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const route = useRoute()
const notify = useNotificationStore()
const loading = ref(true)
const error = ref('')
const q = ref('')
const status = ref(null)
const selectedBookId = ref(route.query.bookId ? Number(route.query.bookId) : null)
const page = ref(0)
const copies = ref({ content: [], page: 0, size: 15, totalElements: 0, totalPages: 0 })
const books = ref([])
const bookDetail = ref(null)

const dialog = ref(false)
const addMode = ref('bulk') // 'bulk' | 'single'
const saving = ref(false)
const singleForm = ref({
  bookId: null, accessionNumber: '', shelfLocation: '', conditionStatus: 'GOOD', circulationStatus: 'AVAILABLE', notes: '',
})
const bulkForm = ref({
  bookId: null, count: 3, accessionPrefix: '', shelfLocation: '', notes: '',
})

const editDialog = ref(false)
const editTarget = ref(null)
const editForm = ref({ accessionNumber: '', conditionStatus: 'GOOD', circulationStatus: 'AVAILABLE', shelfLocation: '', notes: '' })

const retireDialog = ref(false)
const retireTarget = ref(null)
const retiring = ref(false)

const inventoryDialog = ref(false)

const headers = [
  { title: 'Accession No.', key: 'accessionNumber' },
  { title: 'Book Title', key: 'bookTitle' },
  { title: 'Shelf', key: 'shelfLocation' },
  { title: 'Condition', key: 'conditionStatus' },
  { title: 'Status', key: 'circulationStatus' },
  { title: 'Actions', key: 'actions', sortable: false },
]

const selectedBookSummary = computed(() => bookDetail.value?.book || null)

async function loadBookSummary() {
  if (!selectedBookId.value) {
    bookDetail.value = null
    return
  }
  try {
    bookDetail.value = await catalogueApi.getBook(selectedBookId.value)
  } catch {
    bookDetail.value = null
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    copies.value = await catalogueApi.listCopies({
      bookId: selectedBookId.value || undefined,
      q: q.value || undefined,
      status: status.value || undefined,
      page: page.value,
      size: 15,
    })
    await loadBookSummary()
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

function openAddDialog(mode = 'bulk') {
  addMode.value = mode
  bulkForm.value = {
    bookId: selectedBookId.value || null,
    count: 3,
    accessionPrefix: '',
    shelfLocation: selectedBookSummary.value?.shelfLocation || '',
    notes: '',
  }
  singleForm.value = {
    bookId: selectedBookId.value || null,
    accessionNumber: '',
    shelfLocation: selectedBookSummary.value?.shelfLocation || '',
    conditionStatus: 'GOOD',
    circulationStatus: 'AVAILABLE',
    notes: '',
  }
  dialog.value = true
}

async function saveCopy() {
  saving.value = true
  try {
    if (addMode.value === 'bulk') {
      if (!bulkForm.value.bookId) {
        notify.warning('Select a book title first.')
        saving.value = false
        return
      }
      const cnt = Number(bulkForm.value.count || 0)
      if (!Number.isInteger(cnt) || cnt < 1 || cnt > 100) {
        notify.warning('Number of copies must be between 1 and 100.')
        saving.value = false
        return
      }
      const created = await catalogueApi.createCopiesBulk({
        bookId: bulkForm.value.bookId,
        count: cnt,
        accessionPrefix: bulkForm.value.accessionPrefix?.trim() || null,
        shelfLocation: bulkForm.value.shelfLocation?.trim() || null,
        notes: bulkForm.value.notes?.trim() || null,
      })
      const firstAcc = created[0]?.accessionNumber
      const lastAcc = created[created.length - 1]?.accessionNumber
      notify.success(`Added ${created.length} AVAILABLE copies (${firstAcc}${created.length > 1 ? ` .. ${lastAcc}` : ''}).`)
    } else {
      if (!singleForm.value.bookId || !singleForm.value.accessionNumber.trim()) {
        notify.warning('Book title and unique accession number are required.')
        saving.value = false
        return
      }
      await catalogueApi.createCopy(singleForm.value)
      notify.success('Physical copy added.')
    }
    dialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    saving.value = false
  }
}

function openEdit(item) {
  editTarget.value = item
  editForm.value = {
    accessionNumber: item.accessionNumber,
    conditionStatus: item.conditionStatus,
    circulationStatus: item.circulationStatus,
    shelfLocation: item.shelfLocation || '',
    notes: item.notes || '',
  }
  editDialog.value = true
}

async function saveEdit() {
  if (!editTarget.value) return
  saving.value = true
  try {
    await catalogueApi.updateCopy(editTarget.value.id, {
      ...editForm.value,
      accessionNumber: editForm.value.accessionNumber?.trim() || undefined,
    })
    notify.success('Physical copy updated.')
    editDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    saving.value = false
  }
}

function askRetire(item) {
  retireTarget.value = item
  retireDialog.value = true
}

async function confirmRetire() {
  if (!retireTarget.value) return
  retiring.value = true
  try {
    await catalogueApi.retireCopy(retireTarget.value.id)
    notify.success(`Copy ${retireTarget.value.accessionNumber} retired (accession history preserved).`)
    retireDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    retiring.value = false
  }
}

function canRetire(item) {
  return item.circulationStatus !== 'ON_LOAN'
    && item.circulationStatus !== 'RESERVED'
    && item.circulationStatus !== 'RETIRED'
}

watch([q, status, selectedBookId], () => { page.value = 0; load() })
watch(page, load)

onMounted(async () => {
  try {
    const b = await catalogueApi.searchBooks({ size: 100 })
    books.value = b.content || []
  } catch { /* ignore */ }
  await load()
})
</script>

<template>
  <section class="libra-main-container">
    <PageHeader
      :title="selectedBookSummary ? `Manage Copies · ${selectedBookSummary.title}` : 'Physical Copies'"
      subtitle="Add bulk or single physical copies, inspect real inventory counts, and safely manage copy status."
    >
      <template #actions>
        <v-btn v-if="selectedBookId" variant="outlined" color="primary" to="/librarian/books" prepend-icon="mdi-arrow-left">
          All Books
        </v-btn>
        <v-btn v-if="selectedBookId" variant="tonal" color="primary" prepend-icon="mdi-tune-variant" @click="inventoryDialog = true">
          Edit Inventory
        </v-btn>
        <v-btn color="primary" variant="flat" prepend-icon="mdi-plus" @click="openAddDialog('bulk')">
          Add Physical Copies
        </v-btn>
      </template>
    </PageHeader>

    <!-- Real derived inventory breakdown strip when filtered to a title -->
    <v-card v-if="selectedBookSummary" class="libra-card pa-4 mb-4">
      <div class="d-flex flex-wrap align-center justify-space-between ga-3">
        <div class="text-body-2 font-weight-semibold">
          Derived Inventory Breakdown (from physical copy records)
        </div>
        <div class="d-flex flex-wrap ga-2 tabular-nums">
          <v-chip color="primary-soft" variant="flat" size="small">
            <span class="font-weight-semibold" style="color: rgb(var(--v-theme-on-primary-soft));">
              Total: {{ selectedBookSummary.totalCopies }}
            </span>
          </v-chip>
          <v-chip color="success" variant="tonal" size="small">Available: {{ selectedBookSummary.availableCopies }}</v-chip>
          <v-chip color="info" variant="tonal" size="small">On Loan: {{ selectedBookSummary.onLoanCopies }}</v-chip>
          <v-chip color="warning" variant="tonal" size="small">Reserved: {{ selectedBookSummary.reservedCopies }}</v-chip>
          <v-chip color="error" variant="tonal" size="small">Lost: {{ selectedBookSummary.lostCopies }}</v-chip>
          <v-chip color="error" variant="tonal" size="small">Damaged: {{ selectedBookSummary.damagedCopies }}</v-chip>
          <v-chip color="secondary" variant="tonal" size="small">Retired: {{ selectedBookSummary.retiredCopies }}</v-chip>
        </div>
      </div>
    </v-card>

    <v-card class="libra-card pa-4 mb-4">
      <SearchFilterBar v-model="q" placeholder="Scan or search accession number or book title...">
        <template #filters>
          <v-autocomplete
            v-model="selectedBookId"
            :items="books"
            item-title="title"
            item-value="id"
            label="Filter by Book Title"
            clearable
            density="compact"
            hide-details
            style="min-width: 220px;"
          />
          <v-select
            v-model="status"
            :items="['AVAILABLE', 'ON_LOAN', 'RESERVED', 'DAMAGED', 'LOST', 'RETIRED']"
            label="Status"
            clearable
            density="compact"
            style="min-width: 150px;"
          />
        </template>
      </SearchFilterBar>
    </v-card>

    <DataTableCard title="Inventory Copies" :headers="headers" :items="copies.content" :loading="loading" :error="error" @retry="load">
      <template #item.accessionNumber="{ value }"><span class="tabular-nums font-weight-semibold">{{ value }}</span></template>
      <template #item.conditionStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.circulationStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <div class="d-flex align-center ga-1">
          <v-btn size="x-small" variant="tonal" color="primary" prepend-icon="mdi-pencil-outline" @click="openEdit(item)">
            Edit Copy
          </v-btn>
          <v-btn
            v-if="canRetire(item)"
            icon
            size="small"
            variant="text"
            color="error"
            aria-label="Retire copy"
            title="Retire copy (preserves accession history)"
            @click="askRetire(item)"
          >
            <v-icon icon="mdi-archive-outline" />
          </v-btn>
        </div>
      </template>
    </DataTableCard>
    <PaginationBar :page="copies.page" :total-pages="copies.totalPages" :total-elements="copies.totalElements" :size="copies.size" @update:page="(p) => (page = p)" />

    <v-dialog v-model="dialog" max-width="560">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-3">Add Physical Copies</h2>
        <v-tabs v-model="addMode" color="primary" density="compact" class="mb-4">
          <v-tab value="bulk">Bulk Add (Auto Accession)</v-tab>
          <v-tab value="single">Single Copy (Custom Accession)</v-tab>
        </v-tabs>

        <template v-if="addMode === 'bulk'">
          <v-autocomplete v-model="bulkForm.bookId" :items="books" item-title="title" item-value="id" label="Book Title *" class="mb-3" />
          <v-row dense>
            <v-col cols="12" sm="5">
              <v-text-field v-model.number="bulkForm.count" type="number" min="1" max="100" label="Number of Copies *" />
            </v-col>
            <v-col cols="12" sm="7">
              <v-text-field v-model="bulkForm.accessionPrefix" label="Accession Prefix (optional)" placeholder="Defaults to LIB-" />
            </v-col>
          </v-row>
          <v-text-field v-model="bulkForm.shelfLocation" label="Shelf Location" class="mb-3" />
          <v-textarea v-model="bulkForm.notes" label="Notes" rows="2" class="mb-4" />
          <p class="text-caption libra-muted mb-3">
            Creates separate <strong>AVAILABLE</strong> physical copy records with unique auto-generated accession numbers.
          </p>
        </template>

        <template v-else>
          <v-autocomplete v-model="singleForm.bookId" :items="books" item-title="title" item-value="id" label="Book Title *" class="mb-3" />
          <v-text-field v-model="singleForm.accessionNumber" label="Unique Accession Number *" placeholder="e.g. LIB-02001" class="mb-3" />
          <v-text-field v-model="singleForm.shelfLocation" label="Shelf Location" class="mb-3" />
          <v-textarea v-model="singleForm.notes" label="Notes" rows="2" class="mb-4" />
        </template>

        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="dialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="saving" @click="saveCopy">
            {{ addMode === 'bulk' ? 'Add Copies' : 'Add Copy' }}
          </v-btn>
        </div>
      </v-card>
    </v-dialog>

    <v-dialog v-model="editDialog" max-width="520">
      <v-card v-if="editTarget" class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-1">Edit Copy</h2>
        <div class="text-caption libra-muted tabular-nums mb-4">{{ editTarget.bookTitle }}</div>
        <v-text-field
          v-model="editForm.accessionNumber"
          label="Accession Number"
          :disabled="editTarget.circulationStatus === 'ON_LOAN'"
          hint="Must remain unique; locked while ON_LOAN"
          persistent-hint
          class="mb-3"
        />
        <v-select v-model="editForm.conditionStatus" :items="['GOOD', 'DAMAGED', 'LOST']" label="Condition" class="mb-3" />
        <v-select
          v-model="editForm.circulationStatus"
          :items="['AVAILABLE', 'DAMAGED', 'LOST', 'RETIRED']"
          label="Circulation Status"
          :disabled="editTarget.circulationStatus === 'ON_LOAN' || editTarget.circulationStatus === 'RESERVED'"
          hint="ON_LOAN / RESERVED copies are managed by Issue, Return, or Reservation workflows."
          persistent-hint
          class="mb-3"
        />
        <v-text-field v-model="editForm.shelfLocation" label="Shelf Location" class="mb-3" />
        <v-textarea v-model="editForm.notes" label="Notes" rows="2" class="mb-4" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="editDialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="saving" @click="saveEdit">Save Changes</v-btn>
        </div>
      </v-card>
    </v-dialog>

    <EditInventoryDialog
      v-model="inventoryDialog"
      :book-id="selectedBookId"
      @saved="load"
    />

    <ConfirmDialog
      v-model="retireDialog"
      title="Retire Physical Copy"
      :message="`Retire copy '${retireTarget?.accessionNumber || ''}'? The copy will no longer be borrowable, while its accession number and circulation history remain preserved permanently.`"
      confirm-text="Retire Copy"
      confirm-color="error"
      icon="mdi-archive-outline"
      :loading="retiring"
      @confirm="confirmRetire"
    />
  </section>
</template>
