import axios from 'axios'

export const api = axios.create({
  baseURL: '/api/v1',
  headers: { 'Content-Type': 'application/json', 'X-API-Key': 'demo-key' },
})

// Attach JWT from localStorage on every request
api.interceptors.request.use(config => {
  const token = localStorage.getItem('payments_jwt')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export interface Account {
  id: string
  ownerName: string
  currency: string
  status: string
  balancePaise: number
  createdAt: string
}

export interface Transfer {
  id: string
  idempotencyKey: string
  sourceAccountId: string
  destinationAccountId: string
  amount: number
  currency: string
  status: string
  failureReason: string | null
  createdAt: string
  updatedAt: string
}

export interface LedgerEntry {
  id: string
  accountId: string
  transferId: string
  entryType: 'DEBIT' | 'CREDIT'
  amount: number
  currency: string
  description: string
  createdAt: string
}

export interface PageResponse<T> {
  content: T[]
  totalElements: number
  page: number
  size: number
  totalPages: number
}

export interface ScheduledTransfer {
  id: string
  sourceAccountId: string
  destinationAccountId: string
  amountPaise: number
  currency: string
  cronExpression: string
  nextRunAt: string
  status: string
  createdAt: string
}

export const accountsApi = {
  list: () => api.get<Account[]>('/accounts').then(r => r.data),
  get: (id: string) => api.get<Account>(`/accounts/${id}`).then(r => r.data),
  create: (data: { ownerName: string; currency: string }) =>
    api.post<Account>('/accounts', data).then(r => r.data),
  deposit: (id: string, amountPaise: number, currency = 'INR') =>
    api.post<Account>(`/accounts/${id}/deposit`, { amountPaise, currency }).then(r => r.data),
}

export const transfersApi = {
  list: (page = 0, size = 20) =>
    api.get<PageResponse<Transfer>>('/transfers', { params: { page, size } }).then(r => r.data),
  get: (id: string) => api.get<Transfer>(`/transfers/${id}`).then(r => r.data),
  initiate: (idempotencyKey: string, data: {
    sourceAccountId: string
    destinationAccountId: string
    amountPaise: number
    currency: string
  }) =>
    api.post<Transfer>('/transfers', data, {
      headers: { 'Idempotency-Key': idempotencyKey },
    }).then(r => r.data),
}

export const ledgerApi = {
  getEntries: (accountId: string) =>
    api.get<LedgerEntry[]>(`/ledger/accounts/${accountId}/entries`).then(r => r.data),
  getBalance: (accountId: string) =>
    api.get<{ accountId: string; balancePaise: number }>(
      `/ledger/accounts/${accountId}/balance`
    ).then(r => r.data),
}

export const scheduledTransfersApi = {
  listForAccount: (sourceAccountId: string) =>
    api.get<ScheduledTransfer[]>(`/scheduled-transfers/account/${sourceAccountId}`).then(r => r.data),
  create: (data: {
    sourceAccountId: string
    destinationAccountId: string
    amountPaise: number
    currency: string
    cronExpression: string
  }) => api.post<ScheduledTransfer>('/scheduled-transfers', data).then(r => r.data),
  cancel: (id: string) =>
    api.delete<ScheduledTransfer>(`/scheduled-transfers/${id}`).then(r => r.data),
}

/** Format paise to a readable currency string */
export function formatAmount(paise: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(paise / 100)
}
