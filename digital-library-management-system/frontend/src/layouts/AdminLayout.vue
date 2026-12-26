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
    items: [
      { label: 'Dashboard', icon: 'mdi-view-dashboard-outline', to: '/admin/dashboard' },
      { label: 'Member Management', icon: 'mdi-account-group-outline', to: '/admin/members' },
      { label: 'Librarian Management', icon: 'mdi-account-tie-outline', to: '/admin/librarians' },
      { label: 'Account Management', icon: 'mdi-account-cog-outline', to: '/admin/accounts' },
      { label: 'Library Policies', icon: 'mdi-file-cog-outline', to: '/admin/policies' },
      { label: 'Override Approvals', icon: 'mdi-shield-check-outline', to: '/admin/overrides' },
      { label: 'Reports & Analytics', icon: 'mdi-chart-areaspline', to: '/admin/reports' },
      { label: 'Profile', icon: 'mdi-account-outline', to: '/admin/profile' },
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
      portal-label="Administration"
      role-badge="ADMIN"
      :groups="navGroups"
    />

    <AppTopBar
      portal-label="Admin Console"
      role-label="Administrator"
      profile-path="/admin/profile"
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
