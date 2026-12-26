<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/common/PageHeader.vue'
import SearchFilterBar from '@/components/common/SearchFilterBar.vue'
import DataTableCard from '@/components/common/DataTableCard.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import ConfirmDialog from '@/components/common/ConfirmDialog.vue'
import { accountApi } from '@/services/api'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const route = useRoute()
const authStore = useAuthStore()
const notify = useNotificationStore()

const fixedRole = computed(() => route.meta.fixedRole || null)
const title = computed(() => route.meta.title || 'Account Management')

const loading = ref(true)
const error = ref('')
const q = ref('')
const status = ref(null)
const roleFilter = ref(fixedRole.value)
const page = ref(0)
const result = ref({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 })

const createDialog = ref(false)
const saving = ref(false)
const libForm = ref({ fullName: '', email: '', department: 'Library', staffId: '', password: '' })

const statusDialog = ref(false)
const statusTarget = ref(null)
const nextAction = ref('deactivate')

const headers = [
  { title: 'Name', key: 'fullName' },
  { title: 'Email', key: 'email' },
  { title: 'ID', key: 'collegeId' },
  { title: 'Role', key: 'role' },
  { title: 'Type', key: 'memberType' },
  { title: 'Status', key: 'accountStatus' },
  { title: 'Actions', key: 'actions', sortable: false },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    result.value = await accountApi.listAccounts({
      role: fixedRole.value || roleFilter.value || undefined,
      status: status.value || undefined,
      q: q.value || undefined,
      page: page.value,
      size: 10,
    })
  } catch (err) {
    error.value = extractErrorMessage(err)
  } finally {
    loading.value = false
  }
}

async function createLibrarian() {
  saving.value = true
  try {
    await accountApi.createLibrarian(libForm.value)
    notify.success('Librarian account created successfully.')
    createDialog.value = false
    libForm.value = { fullName: '', email: '', department: 'Library', staffId: '', password: '' }
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    saving.value = false
  }
}

async function confirmStatusChange() {
  if (!statusTarget.value) return
  try {
    if (nextAction.value === 'deactivate') {
      await accountApi.deactivateAccount(statusTarget.value.id)
      notify.info(`Deactivated ${statusTarget.value.fullName}.`)
    } else {
      await accountApi.activateAccount(statusTarget.value.id)
      notify.success(`Activated ${statusTarget.value.fullName}.`)
    }
    statusDialog.value = false
    await load()
  } catch (err) {
    notify.error(extractErrorMessage(err))
  }
}

watch(fixedRole, (r) => { roleFilter.value = r; page.value = 0; load() })
watch([q, status, roleFilter], () => { page.value = 0; load() })
watch(page, load)
onMounted(load)
</script>

<template>
  <section class="libra-main-container">
    <PageHeader :title="title" subtitle="Manage member and librarian accounts. Password hashes are never exposed.">
      <template #actions>
        <v-btn color="primary" variant="flat" prepend-icon="mdi-account-plus-outline" @click="createDialog = true">
          Create Librarian
        </v-btn>
      </template>
    </PageHeader>

    <v-card class="libra-card pa-4 mb-4">
      <SearchFilterBar v-model="q" placeholder="Search name, email, College/Staff ID, or department...">
        <template #filters>
          <v-select v-if="!fixedRole" v-model="roleFilter" :items="['MEMBER', 'LIBRARIAN', 'ADMIN']" label="Role" clearable density="compact" style="min-width: 150px;" />
          <v-select v-model="status" :items="['ACTIVE', 'PENDING_ACTIVATION', 'DEACTIVATED', 'REJECTED']" label="Status" clearable density="compact" style="min-width: 190px;" />
        </template>
      </SearchFilterBar>
    </v-card>

    <DataTableCard title="Accounts" :headers="headers" :items="result.content" :loading="loading" :error="error" @retry="load">
      <template #item.collegeId="{ value }"><span class="tabular-nums">{{ value || '—' }}</span></template>
      <template #item.memberType="{ value }">{{ value || '—' }}</template>
      <template #item.accountStatus="{ value }"><StatusBadge :status="value" size="x-small" /></template>
      <template #item.actions="{ item }">
        <v-btn
          v-if="item.accountStatus !== 'DEACTIVATED' && item.id !== authStore.user?.id"
          size="small"
          variant="tonal"
          color="error"
          @click="statusTarget = item; nextAction = 'deactivate'; statusDialog = true"
        >
          Deactivate
        </v-btn>
        <v-btn
          v-else-if="item.accountStatus === 'DEACTIVATED' || item.accountStatus === 'PENDING_ACTIVATION'"
          size="small"
          variant="tonal"
          color="success"
          @click="statusTarget = item; nextAction = 'activate'; statusDialog = true"
        >
          Activate
        </v-btn>
      </template>
    </DataTableCard>
    <PaginationBar :page="result.page" :total-pages="result.totalPages" :total-elements="result.totalElements" :size="result.size" @update:page="(p) => (page = p)" />

    <v-dialog v-model="createDialog" max-width="520">
      <v-card class="libra-card pa-6">
        <h2 class="text-h6 font-weight-semibold mb-4">Create Librarian Account</h2>
        <v-text-field v-model="libForm.fullName" label="Full Name *" class="mb-3" />
        <v-text-field v-model="libForm.email" type="email" label="Email *" class="mb-3" />
        <v-row dense class="mb-3">
          <v-col cols="12" sm="6"><v-text-field v-model="libForm.staffId" label="Staff ID (optional)" /></v-col>
          <v-col cols="12" sm="6"><v-text-field v-model="libForm.department" label="Department" /></v-col>
        </v-row>
        <v-text-field v-model="libForm.password" type="password" label="Temporary Password (min 8 chars) *" class="mb-5" />
        <div class="d-flex justify-end ga-2">
          <v-btn variant="text" @click="createDialog = false">Cancel</v-btn>
          <v-btn color="primary" variant="flat" :loading="saving" @click="createLibrarian">Create Account</v-btn>
        </div>
      </v-card>
    </v-dialog>

    <ConfirmDialog
      v-model="statusDialog"
      :title="nextAction === 'deactivate' ? 'Deactivate Account' : 'Activate Account'"
      :message="`Are you sure you want to ${nextAction} '${statusTarget?.fullName || ''}'?`"
      :confirm-color="nextAction === 'deactivate' ? 'error' : 'success'"
      :confirm-text="nextAction === 'deactivate' ? 'Deactivate' : 'Activate'"
      @confirm="confirmStatusChange"
    />
  </section>
</template>
