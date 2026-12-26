import { createRouter, createWebHistory } from 'vue-router'
import MemberLayout from '@/layouts/MemberLayout.vue'
import LibrarianLayout from '@/layouts/LibrarianLayout.vue'
import AdminLayout from '@/layouts/AdminLayout.vue'
import { useAuthStore, dashboardRouteForRole, ROLES } from '@/stores/auth'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', name: 'login', component: () => import('@/pages/auth/LoginPage.vue'), meta: { title: 'Sign In', publicOnly: true } },
  { path: '/register', name: 'register', component: () => import('@/pages/auth/RegisterPage.vue'), meta: { title: 'Member Registration', publicOnly: true } },
  { path: '/forbidden', name: 'forbidden', component: () => import('@/pages/auth/ForbiddenPage.vue'), meta: { title: 'Access Denied' } },

  {
    path: '/member',
    component: MemberLayout,
    redirect: '/member/dashboard',
    meta: { requiresAuth: true, roles: [ROLES.MEMBER] },
    children: [
      { path: 'dashboard', name: 'member-dashboard', component: () => import('@/pages/member/MemberDashboardPage.vue'), meta: { title: 'Dashboard' } },
      { path: 'catalogue', name: 'member-catalogue', component: () => import('@/pages/member/CataloguePage.vue'), meta: { title: 'Explore Books' } },
      { path: 'books/:bookId', name: 'member-book-details', component: () => import('@/pages/member/BookDetailsPage.vue'), meta: { title: 'Book Details' } },
      { path: 'loans', name: 'member-loans', component: () => import('@/pages/member/MyLoansPage.vue'), meta: { title: 'My Borrowed Books' } },
      { path: 'reservations', name: 'member-reservations', component: () => import('@/pages/member/ReservationsPage.vue'), meta: { title: 'My Reservations' } },
      { path: 'fines', name: 'member-fines', component: () => import('@/pages/member/FinesAndPaymentsPage.vue'), meta: { title: 'Fines & Payments' } },
      { path: 'payments', redirect: '/member/fines' },
      { path: 'payments/callback', name: 'member-payment-callback', component: () => import('@/pages/member/PaymentCallbackPage.vue'), meta: { title: 'Payment Verification' } },
      { path: 'history', name: 'member-history', component: () => import('@/pages/member/ReadingHistoryPage.vue'), meta: { title: 'Reading History' } },
      { path: 'profile', name: 'member-profile', component: () => import('@/pages/auth/ProfilePage.vue'), meta: { title: 'Profile' } },
    ],
  },

  {
    path: '/librarian',
    component: LibrarianLayout,
    redirect: '/librarian/dashboard',
    meta: { requiresAuth: true, roles: [ROLES.LIBRARIAN, ROLES.ADMIN] },
    children: [
      { path: 'dashboard', name: 'librarian-dashboard', component: () => import('@/pages/librarian/LibrarianDashboardPage.vue'), meta: { title: 'Dashboard' } },
      { path: 'books', name: 'librarian-books', component: () => import('@/pages/librarian/BookManagementPage.vue'), meta: { title: 'Books & Inventory' } },
      { path: 'copies', name: 'librarian-copies', component: () => import('@/pages/librarian/CopyManagementPage.vue'), meta: { title: 'Physical Copies' } },
      { path: 'circulation', name: 'librarian-circulation', component: () => import('@/pages/librarian/IssueReturnPage.vue'), meta: { title: 'Issue / Return' } },
      { path: 'lost-damaged', name: 'librarian-lost-damaged', component: () => import('@/pages/librarian/LostDamagedPage.vue'), meta: { title: 'Lost & Damaged Books' } },
      { path: 'reservations', name: 'librarian-reservations', component: () => import('@/pages/librarian/ReservationManagementPage.vue'), meta: { title: 'Reservation Requests' } },
      { path: 'members', name: 'librarian-members', component: () => import('@/pages/librarian/MemberManagementPage.vue'), meta: { title: 'Member Management' } },
      { path: 'activations', name: 'librarian-activations', component: () => import('@/pages/librarian/PendingActivationsPage.vue'), meta: { title: 'Pending Activations' } },
      { path: 'overdue', name: 'librarian-overdue', component: () => import('@/pages/librarian/OverdueReturnsPage.vue'), meta: { title: 'Overdue Returns' } },
      { path: 'fines', name: 'librarian-fines', component: () => import('@/pages/librarian/FineManagementPage.vue'), meta: { title: 'Fines & Payments' } },
      { path: 'overrides', name: 'librarian-overrides', component: () => import('@/pages/librarian/LibrarianOverridesPage.vue'), meta: { title: 'Override Requests' } },
      { path: 'reports', name: 'librarian-reports', component: () => import('@/pages/librarian/LibrarianReportsPage.vue'), meta: { title: 'Reports & Analytics' } },
      { path: 'profile', name: 'librarian-profile', component: () => import('@/pages/auth/ProfilePage.vue'), meta: { title: 'Profile' } },
    ],
  },

  {
    path: '/admin',
    component: AdminLayout,
    redirect: '/admin/dashboard',
    meta: { requiresAuth: true, roles: [ROLES.ADMIN] },
    children: [
      { path: 'dashboard', name: 'admin-dashboard', component: () => import('@/pages/admin/AdminDashboardPage.vue'), meta: { title: 'Dashboard' } },
      { path: 'members', name: 'admin-members', component: () => import('@/pages/admin/AccountManagementPage.vue'), meta: { title: 'Member Management', fixedRole: 'MEMBER' } },
      { path: 'librarians', name: 'admin-librarians', component: () => import('@/pages/admin/AccountManagementPage.vue'), meta: { title: 'Librarian Management', fixedRole: 'LIBRARIAN' } },
      { path: 'accounts', name: 'admin-accounts', component: () => import('@/pages/admin/AccountManagementPage.vue'), meta: { title: 'Account Management' } },
      { path: 'policies', name: 'admin-policies', component: () => import('@/pages/admin/PolicyManagementPage.vue'), meta: { title: 'Library Policies' } },
      { path: 'overrides', name: 'admin-overrides', component: () => import('@/pages/admin/OverrideApprovalsPage.vue'), meta: { title: 'Override Approvals' } },
      { path: 'reports', name: 'admin-reports', component: () => import('@/pages/admin/AdminReportsPage.vue'), meta: { title: 'Reports & Analytics' } },
      { path: 'profile', name: 'admin-profile', component: () => import('@/pages/auth/ProfilePage.vue'), meta: { title: 'Profile' } },
    ],
  },

  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/pages/auth/NotFoundPage.vue'), meta: { title: 'Page Not Found' } },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.publicOnly && auth.isAuthenticated) {
    return dashboardRouteForRole(auth.role)
  }
  const requiresAuth = to.matched.some((r) => r.meta.requiresAuth)
  if (requiresAuth && !auth.isAuthenticated) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  const roleRecord = [...to.matched].reverse().find((r) => r.meta.roles)
  if (roleRecord && !roleRecord.meta.roles.includes(auth.role)) {
    return '/forbidden'
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} — LIBRA` : 'LIBRA — Digital Library Management System'
})

export default router
