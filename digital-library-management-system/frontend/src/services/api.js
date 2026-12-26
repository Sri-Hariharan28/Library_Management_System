import api from './apiClient'

export const authApi = {
  login: (payload) => api.post('/auth/login', payload).then((r) => r.data),
  register: (payload) => api.post('/auth/register', payload).then((r) => r.data),
  me: () => api.get('/auth/me').then((r) => r.data),
  updateProfile: (payload) => api.put('/auth/profile', payload).then((r) => r.data),
  changePassword: (payload) => api.post('/auth/change-password', payload).then((r) => r.data),
}

export const policyApi = {
  current: () => api.get('/policies/current').then((r) => r.data),
  update: (payload) => api.put('/admin/policies', payload).then((r) => r.data),
}

export const catalogueApi = {
  searchBooks: (params) => api.get('/books', { params }).then((r) => r.data),
  newArrivals: () => api.get('/books/new-arrivals').then((r) => r.data),
  getBook: (id) => api.get(`/books/${id}`).then((r) => r.data),
  listAuthors: (params) => api.get('/authors', { params }).then((r) => r.data),
  listCategories: (params) => api.get('/categories', { params }).then((r) => r.data),
  createBook: (payload) => api.post('/librarian/books', payload).then((r) => r.data),
  updateBook: (id, payload) => api.put(`/librarian/books/${id}`, payload).then((r) => r.data),
  deleteBook: (id) => api.delete(`/librarian/books/${id}`),
  listCopies: (params) => api.get('/librarian/copies', { params }).then((r) => r.data),
  copyByAccession: (acc) => api.get(`/librarian/copies/by-accession/${encodeURIComponent(acc)}`).then((r) => r.data),
  createCopy: (payload) => api.post('/librarian/copies', payload).then((r) => r.data),
  createCopiesBulk: (payload) => api.post('/librarian/copies/bulk', payload).then((r) => r.data),
  updateCopy: (id, payload) => api.put(`/librarian/copies/${id}`, payload).then((r) => r.data),
  retireCopy: (id) => api.post(`/librarian/copies/${id}/retire`).then((r) => r.data),
  adjustInventory: (bookId, payload) => api.put(`/librarian/books/${bookId}/inventory`, payload).then((r) => r.data),
  createAuthor: (payload) => api.post('/librarian/authors', payload).then((r) => r.data),
  updateAuthor: (id, payload) => api.put(`/librarian/authors/${id}`, payload).then((r) => r.data),
  deleteAuthor: (id) => api.delete(`/librarian/authors/${id}`),
  createCategory: (payload) => api.post('/librarian/categories', payload).then((r) => r.data),
  updateCategory: (id, payload) => api.put(`/librarian/categories/${id}`, payload).then((r) => r.data),
  deleteCategory: (id) => api.delete(`/librarian/categories/${id}`),
}

export const loanApi = {
  borrow: (bookId, notes) => api.post('/loans/borrow', { bookId, notes }).then((r) => r.data),
  myEligibility: () => api.get('/loans/my/eligibility').then((r) => r.data),
  myActive: (params) => api.get('/loans/my/active', { params }).then((r) => r.data),
  myHistory: (params) => api.get('/loans/my/history', { params }).then((r) => r.data),
  renew: (id) => api.post(`/loans/${id}/renew`).then((r) => r.data),
  checkEligibility: (collegeId) => api.get(`/librarian/circulation/eligibility/${encodeURIComponent(collegeId)}`).then((r) => r.data),
  memberActive: (memberId, params) => api.get(`/librarian/circulation/member/${memberId}/active`, { params }).then((r) => r.data),
  issue: (payload) => api.post('/librarian/circulation/issue', payload).then((r) => r.data),
  returnCopy: (payload) => api.post('/librarian/circulation/return', payload).then((r) => r.data),
  reportLostDamaged: (payload) => api.post('/librarian/circulation/lost-damaged', payload).then((r) => r.data),
  overdue: (params) => api.get('/librarian/circulation/overdue', { params }).then((r) => r.data),
}

export const reservationApi = {
  create: (bookId) => api.post('/reservations', { bookId }).then((r) => r.data),
  my: (params) => api.get('/reservations/my', { params }).then((r) => r.data),
  cancel: (id, reason) => api.post(`/reservations/${id}/cancel`, { reason }).then((r) => r.data),
  queue: (params) => api.get('/librarian/reservations', { params }).then((r) => r.data),
  expireHolds: () => api.post('/librarian/reservations/expire-holds').then((r) => r.data),
}

export const financeApi = {
  myFines: (params) => api.get('/fines/my', { params }).then((r) => r.data),
  mySummary: () => api.get('/fines/my/summary').then((r) => r.data),
  createOrder: (payload) => api.post('/payments/orders', payload).then((r) => r.data),
  verifyOrder: (orderId) => api.post(`/payments/orders/${encodeURIComponent(orderId)}/verify`).then((r) => r.data),
  myPayments: (params) => api.get('/payments/my', { params }).then((r) => r.data),
  receipt: (orderId) => api.get(`/payments/${encodeURIComponent(orderId)}`).then((r) => r.data),
  searchFines: (params) => api.get('/librarian/fines', { params }).then((r) => r.data),
  recordDeskPayment: (payload) => api.post('/librarian/payments/desk', payload).then((r) => r.data),
  allPayments: (params) => api.get('/librarian/payments', { params }).then((r) => r.data),
}

export const accountApi = {
  listMembers: (params) => api.get('/librarian/members', { params }).then((r) => r.data),
  pendingMembers: (params) => api.get('/librarian/members/pending', { params }).then((r) => r.data),
  memberByCollegeId: (collegeId) => api.get(`/librarian/members/by-college-id/${encodeURIComponent(collegeId)}`).then((r) => r.data),
  activateMember: (id) => api.post(`/librarian/members/${id}/activate`).then((r) => r.data),
  rejectMember: (id, reason) => api.post(`/librarian/members/${id}/reject`, { reason }).then((r) => r.data),
  listAccounts: (params) => api.get('/admin/accounts', { params }).then((r) => r.data),
  createLibrarian: (payload) => api.post('/admin/librarians', payload).then((r) => r.data),
  activateAccount: (id) => api.post(`/admin/accounts/${id}/activate`).then((r) => r.data),
  deactivateAccount: (id) => api.post(`/admin/accounts/${id}/deactivate`).then((r) => r.data),
}

export const overrideApi = {
  create: (payload) => api.post('/librarian/overrides', payload).then((r) => r.data),
  listForLibrarian: (params) => api.get('/librarian/overrides', { params }).then((r) => r.data),
  listForAdmin: (params) => api.get('/admin/overrides', { params }).then((r) => r.data),
  review: (id, payload) => api.post(`/admin/overrides/${id}/review`, payload).then((r) => r.data),
}

export const reportApi = {
  memberDashboard: () => api.get('/members/dashboard').then((r) => r.data),
  librarianDashboard: () => api.get('/librarian/dashboard').then((r) => r.data),
  adminDashboard: () => api.get('/admin/dashboard').then((r) => r.data),
  mostBorrowed: (params) => api.get('/librarian/reports/most-borrowed', { params }).then((r) => r.data),
  adminMostBorrowed: (params) => api.get('/admin/reports/most-borrowed', { params }).then((r) => r.data),
  noDues: (collegeId) => api.get(`/librarian/reports/no-dues/${encodeURIComponent(collegeId)}`).then((r) => r.data),
}
