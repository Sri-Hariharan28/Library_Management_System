<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchFilterBar from '@/components/common/SearchFilterBar.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import EditInventoryDialog from '@/components/books/EditInventoryDialog.vue'
import { catalogueApi } from '@/services/api'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const router = useRouter()
const notify = useNotificationStore()
const tab = ref('books')

// Books state
const loading = ref(true)
const error = ref('')
const q = ref('')
const page = ref(0)
const books = ref({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })
const authors = ref([])
const categories = ref([])

const bookDialog = ref(false)
const editingBookId = ref(null)
const savingBook = ref(false)
const bookForm = ref({
  title: '', isbn13: '', edition: '', publisher: '', publicationYear: 2025,
  language: 'English', shelfLocation: '', description: '', coverImageUrl: '',
  authorIds: [], categoryIds: [], initialCopies: 0, accessionPrefix: '',
})

// Inline "+ Create New Author" modal inside Add/Edit Book flow
const quickAuthorDialog = ref(false)
const savingQuickAuthor = ref(false)
const quickAuthorError = ref('')
const quickAuthorForm = ref({ name: '', biography: '' })

const deleteDialog = ref(false)
const deleteTarget = ref(null)
const deleteKind = ref('book') // 'book' | 'author' | 'category'
const deleting = ref(false)

const inventoryDialog = ref(false)
const inventoryBookId = ref(null)

function openEditInventory(book) {
  inventoryBookId.value = book.id
  inventoryDialog.value = true
}

// Author / Category CRUD tabs
const editingAuthorId = ref(null)
const authorForm = ref({ name: '', biography: '' })
const editingCategoryId = ref(null)
const categoryForm = ref({ name: '', description: '' })

const bookHeaders = [
  { title: 'Title', key: 'title' },
  { title: 'ISBN-13', key: 'isbn13' },
  { title: 'Authors', key: 'authors' },
  { title: 'Inventory (Avail / Total)', key: 'copies' },
  { title: 'Shelf', key: 'shelfLocation' },
  { title: 'Actions', key: 'actions', sortable: false },
]

const authorHeaders = [
  { title: 'Name', key: 'name' },
  { title: 'Books', key: 'bookCount' },
  { title: 'Actions', key: 'actions', sortable: false },
]

const categoryHeaders = [
  { title: 'Name', key: 'name' },
  { title: 'Description', key: 'description' },
  { title: 'Books', key: 'bookCount' },
  { title: 'Actions', key: 'actions', sortable: false },
]

async function loadMeta() {
  const [a, c] = await Promise.all([catalogueApi.listAuthors({ size: 200 }), catalogueApi.listCategories({ size: 200 })])
  authors.value = a.content || []
  categories.value = c.content || []
}

async function loadBooks() {
  loading.value = true
  error.value = ''
  try {
    books.value = await catalogueApi.searchBooks({ q: q.value || undefined, page: page.value, size: 10 })
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

function openCreateBook() {
  editingBookId.value = null
  bookForm.value = {
    title: '', isbn13: '', edition: '', publisher: '', publicationYear: 2025,
    language: 'English', shelfLocation: '', description: '', coverImageUrl: '',
    authorIds: [], categoryIds: [], initialCopies: 0, accessionPrefix: '',
  }
  bookDialog.value = true
}

function openEditBook(b) {
  editingBookId.value = b.id
  bookForm.value = {
    title: b.title, isbn13: b.isbn13 || '', edition: b.edition || '', publisher: b.publisher || '',
    publicationYear: b.publicationYear, language: b.language || 'English', shelfLocation: b.shelfLocation || '',
    description: b.description || '', coverImageUrl: b.coverImageUrl || '',
    authorIds: (b.authors || []).map((a) => a.id), categoryIds: (b.categories || []).map((c) => c.id),
    initialCopies: 0, accessionPrefix: '',
  }
  bookDialog.value = true
}

function openQuickAuthor() {
  quickAuthorForm.value = { name: '', biography: '' }
  quickAuthorError.value = ''
  quickAuthorDialog.value = true
}

async function saveQuickAuthor() {
  const name = quickAuthorForm.value.name.trim()
  if (!name) {
    quickAuthorError.value = 'Author name is required.'
    return
  }
  savingQuickAuthor.value = true
  quickAuthorError.value = ''
  try {
    const created = await catalogueApi.createAuthor({
      name,
      biography: quickAuthorForm.value.biography?.trim() || null,
    })
    await loadMeta()
    if (!bookForm.value.authorIds.includes(created.id)) {
      bookForm.value.authorIds = [...bookForm.value.authorIds, created.id]
    }
    notify.success(`Author "${created.name}" created and selected.`)
    quickAuthorDialog.value = false
  } catch (err) {
    quickAuthorError.value = extractErrorMessage(err)
  } finally {
    savingQuickAuthor.value = false
  }
}

async function saveBook() {
  if (!bookForm.value.title.trim()) {
    notify.warning('Book title is required.')
    return
  }
  const initCount = Number(bookForm.value.initialCopies || 0)
  if (!editingBookId.value && (initCount < 0 || initCount > 100 || !Number.isInteger(initCount))) {
    notify.warning('Initial physical copies must be a whole number between 0 and 100.')
    return
  }
  savingBook.value = true
  try {
    const payload = {
      ...bookForm.value,
      initialCopies: editingBookId.value ? 0 : initCount,
      accessionPrefix: bookForm.value.accessionPrefix?.trim() || null,
    }
    if (editingBookId.value) {
      await catalogueApi.updateBook(editingBookId.value, payload)
      notify.success('Book updated.')
    } else {
      const created = await catalogueApi.createBook(payload)
      notify.success(
        initCount > 0
          ? `Book "${created.title}" created with ${created.totalCopies} AVAILABLE physical copies.`
          : `Book "${created.title}" created.`,
      )
    }
    bookDialog.value = false
    await loadBooks()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    savingBook.value = false
  }
}

function manageCopies(book) {
  router.push({ path: '/librarian/copies', query: { bookId: book.id } })
}

function askDelete(kind, item) {
  deleteKind.value = kind
  deleteTarget.value = item
  deleteDialog.value = true
}

async function confirmDelete() {
  if (!deleteTarget.value) return
  deleting.value = true
  try {
    if (deleteKind.value === 'book') {
      await catalogueApi.deleteBook(deleteTarget.value.id)
      notify.success('Book deleted.')
      await loadBooks()
    } else if (deleteKind.value === 'author') {
      await catalogueApi.deleteAuthor(deleteTarget.value.id)
      notify.success('Author deleted.')
      await loadMeta()
    } else {
      await catalogueApi.deleteCategory(deleteTarget.value.id)
      notify.success('Category deleted.')
      await loadMeta()
    }
    deleteDialog.value = false
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    deleting.value = false
  }
}

async function saveAuthor() {
  if (!authorForm.value.name.trim()) {
    notify.warning('Author name is required.')
    return
  }
  try {
    if (editingAuthorId.value) {
      await catalogueApi.updateAuthor(editingAuthorId.value, authorForm.value)
      notify.success('Author updated.')
    } else {
      await catalogueApi.createAuthor(authorForm.value)
      notify.success('Author added.')
    }
    editingAuthorId.value = null
    authorForm.value = { name: '', biography: '' }
    await loadMeta()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

function startEditAuthor(a) {
  editingAuthorId.value = a.id
  authorForm.value = { name: a.name, biography: a.biography || '' }
}

async function saveCategory() {
  if (!categoryForm.value.name.trim()) {
    notify.warning('Category name is required.')
    return
  }
  try {
    if (editingCategoryId.value) {
      await catalogueApi.updateCategory(editingCategoryId.value, categoryForm.value)
      notify.success('Category updated.')
    } else {
      await catalogueApi.createCategory(categoryForm.value)
      notify.success('Category added.')
    }
    editingCategoryId.value = null
    categoryForm.value = { name: '', description: '' }
    await loadMeta()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

function startEditCategory(c) {
  editingCategoryId.value = c.id
  categoryForm.value = { name: c.name, description: c.description || '' }
}

watch(q, () => { page.value = 0; loadBooks() })
watch(page, loadBooks)

onMounted(async () => { await loadMeta(); await loadBooks() })
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Books & Inventory" subtitle="Manage book titles, ISBN-13 metadata, authors, categories, and physical copy counts.">
      <template #actions>
        <v-btn color="primary" variant="flat" prepend-icon="mdi-plus" @click="openCreateBook">Add Book Title</v-btn>
      </template>
    </PageHeader>

    <v-tabs v-model="tab" color="primary" class="mb-4">
      <v-tab value="books">Book Titles ({{ books.totalElements }})</v-tab>
      <v-tab value="authors">Authors ({{ authors.length }})</v-tab>
      <v-tab value="categories">Categories ({{ categories.length }})</v-tab>
    </v-tabs>

    <template v-if="tab === 'books'">
      <v-card class="libra-card pa-4 mb-4">
        <SearchFilterBar v-model="q" placeholder="Search title, author, ISBN-13, or category..." />
      </v-card>
      <DataTableCard title="Catalogue" :headers="bookHeaders" :items="books.content" :loading="loading" :error="error" @retry="loadBooks">
        <template #item.isbn13="{ value }"><span class="tabular-nums">{{ value || '—' }}</span></template>
        <template #item.authors="{ value }">{{ (value || []).map((a) => a.name).join(', ') || '—' }}</template>
        <template #item.copies="{ item }">
          <div class="d-flex flex-column ga-1 py-1">
            <span class="tabular-nums font-weight-semibold">
              {{ item.availableCopies }} / {{ item.totalCopies }}
            </span>
            <div class="d-flex flex-wrap ga-1">
              <v-chip v-if="item.onLoanCopies > 0" size="x-small" color="info" variant="tonal" class="tabular-nums">
                {{ item.onLoanCopies }} On Loan
              </v-chip>
              <v-chip v-if="item.reservedCopies > 0" size="x-small" color="warning" variant="tonal" class="tabular-nums">
                {{ item.reservedCopies }} Reserved
              </v-chip>
              <v-chip v-if="item.lostCopies > 0" size="x-small" color="error" variant="tonal" class="tabular-nums">
                {{ item.lostCopies }} Lost
              </v-chip>
              <v-chip v-if="item.damagedCopies > 0" size="x-small" color="error" variant="tonal" class="tabular-nums">
                {{ item.damagedCopies }} Damaged
              </v-chip>
              <v-chip v-if="item.retiredCopies > 0" size="x-small" color="secondary" variant="tonal" class="tabular-nums">
                {{ item.retiredCopies }} Retired
              </v-chip>
            </div>
          </div>
        </template>
        <template #item.actions="{ item }">
          <div class="d-flex align-center ga-1">
            <v-btn size="x-small" variant="flat" color="primary" prepend-icon="mdi-tune-variant" @click="openEditInventory(item)">
              Edit Inventory
            </v-btn>
            <v-btn size="x-small" variant="tonal" color="primary" prepend-icon="mdi-barcode-scan" @click="manageCopies(item)">
              Manage Copies
            </v-btn>
            <v-btn icon size="small" variant="text" color="primary" aria-label="Edit book" @click="openEditBook(item)">
              <v-icon icon="mdi-pencil-outline" />
            </v-btn>
            <v-btn icon size="small" variant="text" color="error" aria-label="Delete book" @click="askDelete('book', item)">
              <v-icon icon="mdi-delete-outline" />
            </v-btn>
          </div>
        </template>
      </DataTableCard>
      <PaginationBar :page="books.page" :total-pages="books.totalPages" :total-elements="books.totalElements" :size="books.size" @update:page="(p) => (page = p)" />
    </template>

    <v-row v-else-if="tab === 'authors'">
      <v-col cols="12" lg="4">
        <v-card class="libra-card pa-5">
          <h2 class="text-subtitle-1 font-weight-semibold mb-3">{{ editingAuthorId ? 'Edit Author' : 'Add Author' }}</h2>
          <v-text-field v-model="authorForm.name" label="Author Name" class="mb-3" />
          <v-textarea v-model="authorForm.biography" label="Biography (optional)" rows="3" class="mb-4" />
          <div class="d-flex ga-2">
            <v-btn v-if="editingAuthorId" variant="text" @click="editingAuthorId = null; authorForm = { name: '', biography: '' }">Cancel</v-btn>
            <v-btn color="primary" variant="flat" class="flex-grow-1" @click="saveAuthor">{{ editingAuthorId ? 'Save Author' : 'Add Author' }}</v-btn>
          </div>
        </v-card>
      </v-col>
      <v-col cols="12" lg="8">
        <DataTableCard title="Authors" :headers="authorHeaders" :items="authors">
          <template #item.actions="{ item }">
            <v-btn icon size="small" variant="text" color="primary" aria-label="Edit author" @click="startEditAuthor(item)"><v-icon icon="mdi-pencil-outline" /></v-btn>
            <v-btn icon size="small" variant="text" color="error" aria-label="Delete author" @click="askDelete('author', item)"><v-icon icon="mdi-delete-outline" /></v-btn>
          </template>
        </DataTableCard>
      </v-col>
    </v-row>

    <v-row v-else>
      <v-col cols="12" lg="4">
        <v-card class="libra-card pa-5">
          <h2 class="text-subtitle-1 font-weight-semibold mb-3">{{ editingCategoryId ? 'Edit Category' : 'Add Category' }}</h2>
          <v-text-field v-model="categoryForm.name" label="Category Name" class="mb-3" />
          <v-textarea v-model="categoryForm.description" label="Description (optional)" rows="3" class="mb-4" />
          <div class="d-flex ga-2">
            <v-btn v-if="editingCategoryId" variant="text" @click="editingCategoryId = null; categoryForm = { name: '', description: '' }">Cancel</v-btn>
            <v-btn color="primary" variant="flat" class="flex-grow-1" @click="saveCategory">{{ editingCategoryId ? 'Save Category' : 'Add Category' }}</v-btn>
          </div>
        </v-card>
      </v-col>
      <v-col cols="12" lg="8">
        <DataTableCard title="Categories" :headers="categoryHeaders" :items="categories">
          <template #item.actions="{ item }">
            <v-btn icon size="small" variant="text" color="primary" aria-label="Edit category" @click="startEditCategory(item)"><v-icon icon="mdi-pencil-outline" /></v-btn>
            <v-btn icon size="small" variant="text" color="error" aria-label="Delete category" @click="askDelete('category', item)"><v-icon icon="mdi-delete-outline" /></v-btn>
          </template>
        </DataTableCard>
      </v-col>
    </v-row>

    <!-- Add / Edit Book Dialog -->
    <v-dialog v-model="bookDialog" max-width="680">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-4">{{ editingBookId ? 'Edit Book Title' : 'Add Book Title' }}</h2>
        <v-row dense>
          <v-col cols="12"><v-text-field v-model="bookForm.title" label="Title *" /></v-col>
          <v-col cols="12" sm="6"><v-text-field v-model="bookForm.isbn13" label="ISBN-13 (13 digits)" /></v-col>
          <v-col cols="12" sm="3"><v-text-field v-model="bookForm.edition" label="Edition" /></v-col>
          <v-col cols="12" sm="3"><v-text-field v-model.number="bookForm.publicationYear" type="number" label="Year" /></v-col>
          <v-col cols="12" sm="6"><v-text-field v-model="bookForm.publisher" label="Publisher" /></v-col>
          <v-col cols="12" sm="3"><v-text-field v-model="bookForm.language" label="Language" /></v-col>
          <v-col cols="12" sm="3"><v-text-field v-model="bookForm.shelfLocation" label="Shelf" /></v-col>

          <v-col cols="12" sm="6">
            <v-autocomplete
              v-model="bookForm.authorIds"
              :items="authors"
              item-title="name"
              item-value="id"
              label="Authors"
              multiple
              chips
              closable-chips
              clearable
              hide-details="auto"
            />
            <v-btn
              variant="text"
              size="small"
              color="primary"
              class="mt-1 px-1"
              prepend-icon="mdi-account-plus-outline"
              @click="openQuickAuthor"
            >
              Create New Author
            </v-btn>
          </v-col>
          <v-col cols="12" sm="6">
            <v-autocomplete
              v-model="bookForm.categoryIds"
              :items="categories"
              item-title="name"
              item-value="id"
              label="Categories"
              multiple
              chips
              closable-chips
              clearable
            />
          </v-col>

          <template v-if="!editingBookId">
            <v-col cols="12"><v-divider class="my-1" /></v-col>
            <v-col cols="12" sm="6">
              <v-text-field
                v-model.number="bookForm.initialCopies"
                type="number"
                min="0"
                max="100"
                label="Initial Physical Copies"
                hint="Creates separate AVAILABLE physical copy records"
                persistent-hint
              />
            </v-col>
            <v-col cols="12" sm="6">
              <v-text-field
                v-model="bookForm.accessionPrefix"
                label="Accession Prefix (optional)"
                placeholder="Defaults to LIB-"
                hint="Auto-generates unique accession numbers"
                persistent-hint
              />
            </v-col>
          </template>

          <v-col cols="12"><v-text-field v-model="bookForm.coverImageUrl" label="Cover Image URL (http/https only, optional)" /></v-col>
          <v-col cols="12"><v-textarea v-model="bookForm.description" label="Description" rows="2" /></v-col>
        </v-row>
        <div class="d-flex justify-end ga-2 mt-5">
          <v-btn variant="text" @click="bookDialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="savingBook" @click="saveBook">
            {{ editingBookId ? 'Save Changes' : 'Create Book' }}
          </v-btn>
        </div>
      </v-card>
    </v-dialog>

    <!-- Nested "+ Create New Author" Dialog (preserves all entered book details) -->
    <v-dialog v-model="quickAuthorDialog" max-width="460">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-1">Create New Author</h2>
        <p class="text-caption libra-muted mb-4">
          Saved directly to the database and automatically selected in the book form.
        </p>
        <v-alert v-if="quickAuthorError" type="error" variant="tonal" density="compact" rounded="lg" class="mb-3">
          {{ quickAuthorError }}
        </v-alert>
        <v-text-field
          v-model="quickAuthorForm.name"
          label="Author Name *"
          placeholder="e.g. Herbert Schildt"
          class="mb-3"
          @keydown.enter.prevent="saveQuickAuthor"
        />
        <v-textarea
          v-model="quickAuthorForm.biography"
          label="Biography (optional)"
          rows="2"
          class="mb-4"
        />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="quickAuthorDialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="savingQuickAuthor" @click="saveQuickAuthor">
            Create Author
          </v-btn>
        </div>
      </v-card>
    </v-dialog>

    <EditInventoryDialog
      v-model="inventoryDialog"
      :book-id="inventoryBookId"
      @saved="loadBooks"
    />

    <ConfirmDialog
      v-model="deleteDialog"
      :title="`Delete ${deleteKind}`"
      :message="`Delete '${deleteTarget?.title || deleteTarget?.name || ''}'? Linked records or active loans prevent deletion.`"
      confirm-text="Delete"
      confirm-color="error"
      :loading="deleting"
      @confirm="confirmDelete"
    />
  </section>
</template>
