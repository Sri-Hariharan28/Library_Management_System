<script setup>
import { ref } from 'vue'
import ThemeToggle from '@/components/common/ThemeToggle.vue'
import { useAuthStore } from '@/stores/auth'
import { extractErrorMessage } from '@/services/apiClient'
import libraMark from '@/assets/libra-mark.svg'

const authStore = useAuthStore()
const formRef = ref(null)
const errorMsg = ref('')
const submittedUser = ref(null)
const showPassword = ref(false)

const form = ref({
  collegeId: '',
  fullName: '',
  email: '',
  department: '',
  memberType: 'STUDENT',
  password: '',
  confirmPassword: '',
})

const memberTypes = [
  { title: 'Student (3 books · 14 days)', value: 'STUDENT' },
  { title: 'Faculty (10 books · 30 days)', value: 'FACULTY' },
]

const required = (label) => (val) => Boolean(val && String(val).trim()) || `${label} is required`
const validEmail = (val) => /.+@.+\..+/.test(String(val || '').trim()) || 'Enter a valid email address'
const minPass = (val) => String(val || '').length >= 8 || 'Password must be at least 8 characters'
const matchPass = (val) => val === form.value.password || 'Passwords do not match'

async function onSubmit() {
  errorMsg.value = ''
  const result = await formRef.value?.validate()
  if (!result?.valid) return
  try {
    submittedUser.value = await authStore.register({
      collegeId: form.value.collegeId.trim(),
      fullName: form.value.fullName.trim(),
      email: form.value.email.trim(),
      department: form.value.department.trim(),
      memberType: form.value.memberType,
      password: form.value.password,
      confirmPassword: form.value.confirmPassword,
    })
  } catch (err) {
    errorMsg.value = extractErrorMessage(err, 'Registration failed. Please check your details.')
  }
}
</script>

<template>
  <v-main class="bg-background min-h-screen">
    <div class="d-flex min-h-screen flex-column align-center justify-center pa-4 pa-sm-8 position-relative">
      <div class="position-absolute" style="top: 16px; right: 16px;">
        <ThemeToggle />
      </div>

      <div class="w-100" style="max-width: 580px;">
        <div class="d-flex align-center justify-center ga-3 mb-6">
          <img :src="libraMark" alt="LIBRA" width="40" height="40" style="background: #064E46; border-radius: 10px;" />
          <div>
            <div class="text-h6 font-weight-bold" style="line-height: 1.1; letter-spacing: 0.04em;">LIBRA</div>
            <div class="text-caption libra-muted">Engineering College Digital Library</div>
          </div>
        </div>

        <v-card v-if="submittedUser" class="libra-card pa-8 text-center">
          <v-avatar color="warning" variant="tonal" size="64" rounded="lg" class="mb-4">
            <v-icon icon="mdi-account-clock-outline" size="32" />
          </v-avatar>
          <h1 class="text-h5 font-weight-semibold">Pending Librarian Activation</h1>
          <p class="text-body-2 libra-muted mt-2 mb-5">
            Thank you, <strong>{{ submittedUser.fullName }}</strong> ({{ submittedUser.collegeId }}).
            Your registration request has been saved with status <strong>Pending Activation</strong>.
            You will be able to sign in once a Librarian activates your account.
          </p>
          <v-btn color="primary" variant="flat" to="/login" prepend-icon="mdi-login">
            Return to Sign In
          </v-btn>
        </v-card>

        <v-card v-else class="libra-card pa-6 pa-sm-8">
          <header class="mb-5">
            <h1 class="text-h5 font-weight-semibold">Member Registration</h1>
            <p class="text-body-2 libra-muted mt-1 mb-0">
              Register with your college details to request a library membership.
            </p>
          </header>

          <v-alert
            type="warning"
            variant="tonal"
            border="start"
            rounded="lg"
            density="comfortable"
            class="mb-5"
          >
            Newly registered accounts require <strong>librarian activation</strong> before signing in.
          </v-alert>

          <v-alert
            v-if="errorMsg"
            type="error"
            variant="tonal"
            border="start"
            rounded="lg"
            class="mb-5"
            closable
            @click:close="errorMsg = ''"
          >
            {{ errorMsg }}
          </v-alert>

          <v-form ref="formRef" @submit.prevent="onSubmit">
            <v-row dense>
              <v-col cols="12" sm="6">
                <label for="reg-college-id" class="d-block text-body-2 font-weight-medium mb-1">College ID</label>
                <v-text-field
                  id="reg-college-id"
                  v-model="form.collegeId"
                  placeholder="e.g. CS2026-001"
                  prepend-inner-icon="mdi-card-account-details-outline"
                  :rules="[required('College ID')]"
                />
              </v-col>

              <v-col cols="12" sm="6">
                <label for="reg-member-type" class="d-block text-body-2 font-weight-medium mb-1">Member Type</label>
                <v-select
                  id="reg-member-type"
                  v-model="form.memberType"
                  :items="memberTypes"
                  item-title="title"
                  item-value="value"
                  prepend-inner-icon="mdi-account-school-outline"
                  :rules="[required('Member Type')]"
                />
              </v-col>

              <v-col cols="12" class="mt-2">
                <label for="reg-name" class="d-block text-body-2 font-weight-medium mb-1">Full Name</label>
                <v-text-field
                  id="reg-name"
                  v-model="form.fullName"
                  placeholder="Enter your full name"
                  autocomplete="name"
                  prepend-inner-icon="mdi-account-outline"
                  :rules="[required('Full Name')]"
                />
              </v-col>

              <v-col cols="12" sm="6" class="mt-2">
                <label for="reg-email" class="d-block text-body-2 font-weight-medium mb-1">Email Address</label>
                <v-text-field
                  id="reg-email"
                  v-model="form.email"
                  type="email"
                  placeholder="name@college.edu"
                  autocomplete="email"
                  prepend-inner-icon="mdi-email-outline"
                  :rules="[required('Email'), validEmail]"
                />
              </v-col>

              <v-col cols="12" sm="6" class="mt-2">
                <label for="reg-department" class="d-block text-body-2 font-weight-medium mb-1">Department</label>
                <v-text-field
                  id="reg-department"
                  v-model="form.department"
                  placeholder="e.g. Computer Science"
                  prepend-inner-icon="mdi-domain"
                  :rules="[required('Department')]"
                />
              </v-col>

              <v-col cols="12" sm="6" class="mt-2">
                <label for="reg-password" class="d-block text-body-2 font-weight-medium mb-1">Password</label>
                <v-text-field
                  id="reg-password"
                  v-model="form.password"
                  :type="showPassword ? 'text' : 'password'"
                  placeholder="Min. 8 characters"
                  autocomplete="new-password"
                  prepend-inner-icon="mdi-lock-outline"
                  :append-inner-icon="showPassword ? 'mdi-eye-off-outline' : 'mdi-eye-outline'"
                  :rules="[required('Password'), minPass]"
                  @click:append-inner="showPassword = !showPassword"
                />
              </v-col>

              <v-col cols="12" sm="6" class="mt-2">
                <label for="reg-confirm" class="d-block text-body-2 font-weight-medium mb-1">Confirm Password</label>
                <v-text-field
                  id="reg-confirm"
                  v-model="form.confirmPassword"
                  :type="showPassword ? 'text' : 'password'"
                  placeholder="Re-enter password"
                  autocomplete="new-password"
                  prepend-inner-icon="mdi-lock-check-outline"
                  :rules="[required('Confirmation'), matchPass]"
                />
              </v-col>
            </v-row>

            <v-btn
              type="submit"
              color="primary"
              variant="flat"
              size="large"
              block
              class="mt-6"
              :loading="authStore.loading"
            >
              Submit Registration Request
            </v-btn>
          </v-form>

          <div class="text-center text-body-2 mt-6">
            <span class="libra-muted">Already have an activated account?</span>
            <router-link to="/login" class="text-primary font-weight-semibold ml-1 text-decoration-none">
              Sign In
            </router-link>
          </div>
        </v-card>
      </div>
    </div>
  </v-main>
</template>
