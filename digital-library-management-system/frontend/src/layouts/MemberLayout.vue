<script setup>
import { computed, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import { useRoute, useRouter } from 'vue-router'
import AppSidebar from '@/components/common/AppSidebar.vue'
import AppTopBar from '@/components/common/AppTopBar.vue'

const { lgAndUp } = useDisplay()
const route = useRoute()
const router = useRouter()

const drawerOpen = ref(lgAndUp.value)
const rail = ref(false)
const quickQuery = ref('')

watch(lgAndUp, (desktop) => {
  drawerOpen.value = desktop
})

const navGroups = [
  {
    items: [
      { label: 'Dashboard', icon: 'mdi-view-dashboard-outline', to: '/member/dashboard' },
      { label: 'Explore Books', icon: 'mdi-bookshelf', to: '/member/catalogue' },
      { label: 'My Borrowed Books', icon: 'mdi-book-open-page-variant-outline', to: '/member/loans' },
      { label: 'My Reservations', icon: 'mdi-bookmark-outline', to: '/member/reservations' },
      { label: 'Fines & Payments', icon: 'mdi-currency-inr', to: '/member/fines' },
      { label: 'Reading History', icon: 'mdi-history', to: '/member/history' },
      { label: 'Profile', icon: 'mdi-account-outline', to: '/member/profile' },
    ],
  },
]

const contextTitle = computed(() => route.meta.title || 'Dashboard')

function onQuickSearch() {
  const q = quickQuery.value.trim()
  router.push(q ? { path: '/member/catalogue', query: { q } } : '/member/catalogue')
}
</script>

<template>
  <v-layout class="min-h-screen">
    <a href="#main-content" class="skip-link">Skip to main content</a>

    <AppSidebar
      v-model="drawerOpen"
      v-model:rail="rail"
      portal-label="College Library Portal"
      role-badge="MEMBER"
      :groups="navGroups"
    />

    <AppTopBar
      portal-label="Member Portal"
      role-label="Member"
      profile-path="/member/profile"
      :rail="rail"
      @toggle-drawer="drawerOpen = !drawerOpen"
      @toggle-rail="rail = !rail"
    >
      <template #context>{{ contextTitle }}</template>
      <template #search>
        <v-text-field
          v-model="quickQuery"
          placeholder="Search books, authors, ISBN..."
          prepend-inner-icon="mdi-magnify"
          density="compact"
          hide-details
          single-line
          aria-label="Search catalogue"
          @keydown.enter="onQuickSearch"
        />
      </template>
    </AppTopBar>

    <v-main id="main-content" class="bg-background">
      <div class="pa-4 pa-sm-6">
        <router-view />
      </div>
    </v-main>
  </v-layout>
</template>
