<script setup>
import { computed, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'
import { useRoute } from 'vue-router'
import AppSidebar from '@/components/common/AppSidebar.vue'
import AppTopBar from '@/components/common/AppTopBar.vue'

const { lgAndUp } = useDisplay()
const route = useRoute()

const drawerOpen = ref(lgAndUp.value)
const rail = ref(false)

watch(lgAndUp, (desktop) => {
  drawerOpen.value = desktop
})

const navGroups = [
  {
    title: 'Overview',
    items: [
      { label: 'Dashboard', icon: 'mdi-view-dashboard-outline', to: '/librarian/dashboard' },
    ],
  },
  {
    title: 'Catalogue',
    items: [
      { label: 'Books & Inventory', icon: 'mdi-book-multiple-outline', to: '/librarian/books' },
      { label: 'Physical Copies', icon: 'mdi-barcode-scan', to: '/librarian/copies' },
    ],
  },
  {
    title: 'Operations',
    items: [
      { label: 'Issue / Return', icon: 'mdi-swap-horizontal', to: '/librarian/circulation' },
      { label: 'Reservation Requests', icon: 'mdi-bookmark-multiple-outline', to: '/librarian/reservations' },
      { label: 'Member Management', icon: 'mdi-account-group-outline', to: '/librarian/members' },
      { label: 'Pending Activations', icon: 'mdi-account-clock-outline', to: '/librarian/activations' },
      { label: 'Overdue Returns', icon: 'mdi-alert-circle-outline', to: '/librarian/overdue' },
    ],
  },
  {
    title: 'Accounts & Analytics',
    items: [
      { label: 'Fines & Payments', icon: 'mdi-currency-inr', to: '/librarian/fines' },
      { label: 'Lost & Damaged Books', icon: 'mdi-book-alert-outline', to: '/librarian/lost-damaged' },
      { label: 'Override Requests', icon: 'mdi-shield-plus-outline', to: '/librarian/overrides' },
      { label: 'Reports & Analytics', icon: 'mdi-chart-bar', to: '/librarian/reports' },
      { label: 'Profile', icon: 'mdi-account-outline', to: '/librarian/profile' },
    ],
  },
]

const contextTitle = computed(() => route.meta.title || 'Dashboard')
</script>

<template>
  <v-layout class="min-h-screen">
    <a href="#main-content" class="skip-link">Skip to main content</a>

    <AppSidebar
      v-model="drawerOpen"
      v-model:rail="rail"
      portal-label="College Library"
      role-badge="LIBRARIAN"
      :groups="navGroups"
    />

    <AppTopBar
      portal-label="Librarian Desk"
      role-label="Librarian"
      profile-path="/librarian/profile"
      :rail="rail"
      @toggle-drawer="drawerOpen = !drawerOpen"
      @toggle-rail="rail = !rail"
    >
      <template #context>{{ contextTitle }}</template>
    </AppTopBar>

    <v-main id="main-content" class="bg-background">
      <div class="pa-4 pa-sm-6">
        <router-view />
      </div>
    </v-main>
  </v-layout>
</template>
