<script setup>
import { useDisplay } from 'vuetify'
import { useRouter } from 'vue-router'
import ThemeToggle from './ThemeToggle.vue'
import { useAuthStore } from '@/stores/auth'

defineProps({
  portalLabel: {
    type: String,
    required: true,
  },
  roleLabel: {
    type: String,
    required: true,
  },
  profilePath: {
    type: String,
    default: '/login',
  },
  rail: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['toggle-drawer', 'toggle-rail'])
const { lgAndUp } = useDisplay()
const router = useRouter()
const authStore = useAuthStore()

function logout() {
  authStore.clearSession()
  router.push('/login')
}
</script>

<template>
  <v-app-bar
    flat
    height="64"
    color="surface"
    class="no-print"
    style="border-bottom: 1px solid rgb(var(--v-theme-outline));"
  >
    <div class="d-flex align-center ga-2 px-2 px-sm-4 w-100">
      <v-btn
        v-if="!lgAndUp"
        icon
        variant="text"
        size="small"
        class="libra-touch-target"
        aria-label="Toggle navigation menu"
        @click="emit('toggle-drawer')"
      >
        <v-icon icon="mdi-menu" />
      </v-btn>

      <v-btn
        v-else
        icon
        variant="text"
        size="small"
        :aria-label="rail ? 'Expand sidebar' : 'Collapse sidebar'"
        @click="emit('toggle-rail')"
      >
        <v-icon :icon="rail ? 'mdi-dock-left' : 'mdi-menu-open'" />
      </v-btn>

      <div class="d-flex align-center ga-2 text-body-2 overflow-hidden">
        <span class="font-weight-semibold text-truncate">{{ portalLabel }}</span>
        <span class="libra-muted d-none d-sm-inline">/</span>
        <span class="libra-muted d-none d-sm-inline text-truncate">
          <slot name="context">Dashboard</slot>
        </span>
      </div>

      <v-spacer />

      <div v-if="$slots.search" class="d-none d-md-flex mr-2" style="width: 280px;">
        <slot name="search" />
      </div>

      <ThemeToggle />

      <v-menu location="bottom end">
        <template #activator="{ props: menuProps }">
          <v-btn
            v-bind="menuProps"
            variant="text"
            class="px-2 ml-1"
            aria-label="Account menu"
          >
            <v-avatar color="primary-soft" size="34" class="mr-sm-2">
              <v-icon icon="mdi-account-outline" size="18" color="on-primary-soft" />
            </v-avatar>
            <span class="d-none d-md-inline text-body-2 font-weight-medium">
              {{ authStore.user?.fullName || roleLabel }}
            </span>
            <v-icon icon="mdi-chevron-down" size="18" class="ml-1 d-none d-md-inline" />
          </v-btn>
        </template>

        <v-card class="libra-card pa-2" min-width="220">
          <div class="px-3 py-2">
            <div class="text-body-2 font-weight-semibold">
              {{ authStore.user?.fullName || 'Not signed in' }}
            </div>
            <div class="text-caption libra-muted">{{ authStore.user?.email || roleLabel }}</div>
          </div>
          <v-divider class="my-1" />
          <v-list density="compact" class="py-0">
            <v-list-item
              v-if="authStore.isAuthenticated"
              prepend-icon="mdi-account-cog-outline"
              title="Profile & Password"
              rounded="md"
              :to="profilePath"
            />
            <v-list-item
              prepend-icon="mdi-logout"
              :title="authStore.isAuthenticated ? 'Logout' : 'Go to Sign In'"
              rounded="md"
              @click="logout"
            />
          </v-list>
        </v-card>
      </v-menu>
    </div>
  </v-app-bar>
</template>
