<script setup>
import { ref, onMounted } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import StatusBadge from '@/components/common/StatusBadge.vue'
import { authApi } from '@/services/api'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notifications'
import { extractErrorMessage } from '@/services/apiClient'

const authStore = useAuthStore()
const notify = useNotificationStore()

const profile = ref({ fullName: '', department: '' })
const savingProfile = ref(false)

const pwd = ref({ currentPassword: '', newPassword: '', confirmNewPassword: '' })
const savingPwd = ref(false)
const pwdForm = ref(null)

onMounted(async () => {
  try {
    const me = await authStore.fetchCurrentUser()
    if (me) {
      profile.value.fullName = me.fullName || ''
      profile.value.department = me.department || ''
    }
  } catch {
    if (authStore.user) {
      profile.value.fullName = authStore.user.fullName || ''
      profile.value.department = authStore.user.department || ''
    }
  }
})

async function saveProfile() {
  savingProfile.value = true
  try {
    const updated = await authApi.updateProfile(profile.value)
    authStore.user = updated
    notify.success('Profile updated.')
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    savingProfile.value = false
  }
}

async function savePassword() {
  const valid = await pwdForm.value?.validate()
  if (!valid?.valid) return
  savingPwd.value = true
  try {
    await authApi.changePassword(pwd.value)
    pwd.value = { currentPassword: '', newPassword: '', confirmNewPassword: '' }
    notify.success('Password updated successfully.')
  } catch (err) {
    notify.error(extractErrorMessage(err))
  } finally {
    savingPwd.value = false
  }
}
</script>

<template>
  <section class="libra-main-container">
    <PageHeader title="Profile & Account Settings" subtitle="Manage your personal information and password." />

    <v-row>
      <v-col cols="12" lg="6">
        <v-card class="libra-card pa-6 h-100">
          <div class="d-flex align-center justify-space-between mb-5">
            <h2 class="text-subtitle-1 font-weight-semibold mb-0">Account Information</h2>
            <StatusBadge v-if="authStore.user?.accountStatus" :status="authStore.user.accountStatus" />
          </div>

          <v-form @submit.prevent="saveProfile">
            <div class="mb-4">
              <label class="d-block text-body-2 font-weight-medium mb-1">Full Name</label>
              <v-text-field v-model="profile.fullName" prepend-inner-icon="mdi-account-outline" />
            </div>
            <div class="mb-4">
              <label class="d-block text-body-2 font-weight-medium mb-1">Email Address</label>
              <v-text-field :model-value="authStore.user?.email" disabled prepend-inner-icon="mdi-email-outline" />
            </div>
            <v-row dense class="mb-4">
              <v-col cols="12" sm="6">
                <label class="d-block text-body-2 font-weight-medium mb-1">College / Staff ID</label>
                <v-text-field :model-value="authStore.user?.collegeId || '—'" disabled />
              </v-col>
              <v-col cols="12" sm="6">
                <label class="d-block text-body-2 font-weight-medium mb-1">Role / Type</label>
                <v-text-field :model-value="authStore.user?.memberType ? `${authStore.user.role} · ${authStore.user.memberType}` : authStore.user?.role" disabled />
              </v-col>
            </v-row>
            <div class="mb-5">
              <label class="d-block text-body-2 font-weight-medium mb-1">Department</label>
              <v-text-field v-model="profile.department" prepend-inner-icon="mdi-domain" />
            </div>
            <v-btn type="submit" color="primary" variant="flat" :loading="savingProfile">
              Save Changes
            </v-btn>
          </v-form>
        </v-card>
      </v-col>

      <v-col cols="12" lg="6">
        <v-card class="libra-card pa-6 h-100">
          <h2 class="text-subtitle-1 font-weight-semibold mb-5">Change Password</h2>
          <v-alert
            v-if="authStore.user?.mustChangePassword"
            type="warning"
            variant="tonal"
            rounded="lg"
            density="comfortable"
            class="mb-4"
          >
            Please change your initial password to secure your account.
          </v-alert>
          <v-form ref="pwdForm" @submit.prevent="savePassword">
            <div class="mb-4">
              <label class="d-block text-body-2 font-weight-medium mb-1">Current Password</label>
              <v-text-field v-model="pwd.currentPassword" type="password" :rules="[(v) => !!v || 'Required']" />
            </div>
            <div class="mb-4">
              <label class="d-block text-body-2 font-weight-medium mb-1">New Password</label>
              <v-text-field v-model="pwd.newPassword" type="password" :rules="[(v) => (v || '').length >= 8 || 'Min 8 characters']" />
            </div>
            <div class="mb-5">
              <label class="d-block text-body-2 font-weight-medium mb-1">Confirm New Password</label>
              <v-text-field v-model="pwd.confirmNewPassword" type="password" :rules="[(v) => v === pwd.newPassword || 'Passwords must match']" />
            </div>
            <v-btn type="submit" color="primary" variant="flat" :loading="savingPwd">
              Update Password
            </v-btn>
          </v-form>
        </v-card>
      </v-col>
    </v-row>
  </section>
</template>
