<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import ThemeToggle from '@/components/common/ThemeToggle.vue'
import { useAuthStore, dashboardRouteForRole } from '@/stores/auth'
import { extractErrorMessage } from '@/services/apiClient'
import libraMark from '@/assets/libra-mark.svg'

const email = ref('')
const password = ref('')
const showPassword = ref(false)
const formRef = ref(null)
const errorMsg = ref('')

const router = useRouter()
const authStore = useAuthStore()

const required = (label) => (val) => Boolean(val && String(val).trim()) || `${label} is required`
const validEmail = (val) => /.+@.+\..+/.test(String(val || '').trim()) || 'Enter a valid email address'

async function onSubmit() {
  errorMsg.value = ''
  const result = await formRef.value?.validate()
  if (!result?.valid) return
  try {
    const user = await authStore.login(email.value.trim(), password.value)
    router.push(dashboardRouteForRole(user.role))
  } catch (err) {
    errorMsg.value = extractErrorMessage(err, 'Unable to sign in. Check your credentials.')
  }
}
</script>

<template>
  <v-main class="bg-background min-h-screen">
    <div class="d-flex min-h-screen flex-column flex-lg-row">
      <!-- Desktop Brand Panel -->
      <aside
        class="d-none d-lg-flex flex-column justify-space-between pa-12 libra-sidebar-chrome"
        style="width: 44%; max-width: 560px;"
      >
        <div class="d-flex align-center ga-3">
          <img :src="libraMark" alt="LIBRA" width="42" height="42" />
          <div>
            <div class="text-h6 font-weight-bold text-white" style="letter-spacing: 0.05em;">
              LIBRA
            </div>
            <div class="text-caption" style="color: rgba(255, 255, 255, 0.72);">
              Engineering College Digital Library
            </div>
          </div>
        </div>

        <div class="my-auto py-8">
          <div
            class="d-inline-block px-3 py-1 rounded-pill text-caption font-weight-semibold mb-5"
            style="background: rgba(221, 244, 238, 0.16); color: #DDF4EE;"
          >
            CODETHON · Capstone TTT-JFS-03
          </div>
          <h1 class="text-h3 font-weight-bold text-white" style="letter-spacing: -0.02em; line-height: 1.18;">
            Modern college library operations, unified.
          </h1>
          <p class="text-body-1 mt-4 mb-0" style="color: rgba(255, 255, 255, 0.78); max-width: 420px;">
            Manage catalogues, OPAC search, FIFO reservations, circulation, Cashfree fine payments, and borrowing policies across Member, Librarian, and Admin portals.
          </p>
        </div>

        <div class="d-flex flex-wrap ga-6 text-caption" style="color: rgba(255, 255, 255, 0.76);">
          <div class="d-flex align-center ga-2">
            <v-icon icon="mdi-book-education-outline" size="16" color="accent" />
            <span>Students: 3 books · 14 days</span>
          </div>
          <div class="d-flex align-center ga-2">
            <v-icon icon="mdi-school-outline" size="16" color="accent" />
            <span>Faculty: 10 books · 30 days</span>
          </div>
        </div>
      </aside>

      <!-- Sign In Panel -->
      <section class="flex-grow-1 d-flex flex-column justify-center align-center pa-4 pa-sm-8 position-relative">
        <div class="position-absolute" style="top: 16px; right: 16px;">
          <ThemeToggle />
        </div>

        <div class="w-100" style="max-width: 440px;">
          <div class="d-flex d-lg-none align-center justify-center ga-3 mb-6">
            <img :src="libraMark" alt="LIBRA" width="38" height="38" style="background: #064E46; border-radius: 10px;" />
            <div class="text-h6 font-weight-bold" style="letter-spacing: 0.04em;">LIBRA</div>
          </div>

          <v-card class="libra-card pa-6 pa-sm-8">
            <header class="mb-6">
              <h2 class="text-h5 font-weight-semibold">Sign in to LIBRA</h2>
              <p class="text-body-2 libra-muted mt-1 mb-0">
                Enter your registered email and password to access your portal.
              </p>
            </header>

            <v-alert
              v-if="errorMsg"
              type="error"
              variant="tonal"
              border="start"
              rounded="lg"
              class="mb-4"
              closable
              @click:close="errorMsg = ''"
            >
              {{ errorMsg }}
            </v-alert>

            <v-form ref="formRef" @submit.prevent="onSubmit">
              <div class="mb-4">
                <label for="login-email" class="d-block text-body-2 font-weight-medium mb-1">
                  Email Address
                </label>
                <v-text-field
                  id="login-email"
                  v-model="email"
                  type="email"
                  placeholder="name@college.edu"
                  autocomplete="username"
                  prepend-inner-icon="mdi-email-outline"
                  :rules="[required('Email'), validEmail]"
                />
              </div>

              <div class="mb-6">
                <label for="login-password" class="d-block text-body-2 font-weight-medium mb-1">
                  Password
                </label>
                <v-text-field
                  id="login-password"
                  v-model="password"
                  :type="showPassword ? 'text' : 'password'"
                  placeholder="Enter your password"
                  autocomplete="current-password"
                  prepend-inner-icon="mdi-lock-outline"
                  :append-inner-icon="showPassword ? 'mdi-eye-off-outline' : 'mdi-eye-outline'"
                  :rules="[required('Password')]"
                  @click:append-inner="showPassword = !showPassword"
                />
              </div>

              <v-btn
                type="submit"
                color="primary"
                variant="flat"
                size="large"
                block
                :loading="authStore.loading"
              >
                Sign In
              </v-btn>
            </v-form>

            <div class="text-center text-body-2 mt-6">
              <span class="libra-muted">New student or faculty member?</span>
              <router-link to="/register" class="text-primary font-weight-semibold ml-1 text-decoration-none">
                Register Account
              </router-link>
            </div>
          </v-card>

          <p class="text-caption libra-muted text-center mt-4 mb-0">
            Admin accounts are provisioned securely via server bootstrap. Librarian accounts are created by Admin.
          </p>
        </div>
      </section>
    </div>
  </v-main>
</template>
