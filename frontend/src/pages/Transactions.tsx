import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { transfersApi, formatAmount } from '../api/client'

const STATUS_COLORS: Record<string, string> = {
  COMPLETED:  'bg-green-100 text-green-700',
  PENDING:    'bg-yellow-100 text-yellow-700',
  PROCESSING: 'bg-blue-100 text-blue-700',
  FAILED:     'bg-red-100 text-red-700',
  REVERSED:   'bg-purple-100 text-purple-700',
}

export default function Transactions() {
  const [page, setPage] = useState(0)
  const PAGE_SIZE = 20

  const { data, isLoading } = useQuery({
    queryKey: ['transfers', page],
    queryFn: () => transfersApi.list(page, PAGE_SIZE),
    refetchInterval: 5000,
  })

  const transfers = data?.content ?? []
  const totalPages = data?.totalPages ?? 0
  const totalElements = data?.totalElements ?? 0

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Transactions</h1>
        {totalElements > 0 && (
          <span className="text-sm text-gray-500">{totalElements} total</span>
        )}
      </div>

      {isLoading ? (
        <p className="text-gray-400">Loading…</p>
      ) : transfers.length === 0 ? (
        <p className="text-gray-400">No transactions yet. Initiate a transfer from the Accounts page.</p>
      ) : (
        <>
          <div className="bg-white border border-gray-200 rounded-xl shadow-sm overflow-hidden">
            <table className="w-full text-sm">
              <thead className="bg-gray-50 border-b border-gray-200">
                <tr>
                  <th className="text-left px-4 py-3 text-gray-500 font-medium">Transfer ID</th>
                  <th className="text-left px-4 py-3 text-gray-500 font-medium">From</th>
                  <th className="text-left px-4 py-3 text-gray-500 font-medium">To</th>
                  <th className="text-right px-4 py-3 text-gray-500 font-medium">Amount</th>
                  <th className="text-left px-4 py-3 text-gray-500 font-medium">Status</th>
                  <th className="text-left px-4 py-3 text-gray-500 font-medium">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-50">
                {transfers.map(t => (
                  <tr key={t.id} className="hover:bg-gray-50 transition-colors">
                    <td className="px-4 py-3 font-mono text-xs text-gray-500">{t.id.slice(0, 8)}…</td>
                    <td className="px-4 py-3 font-mono text-xs">{t.sourceAccountId.slice(0, 8)}…</td>
                    <td className="px-4 py-3 font-mono text-xs">{t.destinationAccountId.slice(0, 8)}…</td>
                    <td className="px-4 py-3 text-right font-semibold">
                      {formatAmount(t.amount, t.currency)}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`px-2 py-0.5 rounded-full text-xs font-medium ${STATUS_COLORS[t.status] ?? 'bg-gray-100 text-gray-600'}`}>
                        {t.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-gray-500">
                      {new Date(t.createdAt).toLocaleString()}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Pagination controls */}
          {totalPages > 1 && (
            <div className="flex items-center justify-between">
              <button
                onClick={() => setPage(p => Math.max(0, p - 1))}
                disabled={page === 0}
                className="px-4 py-2 text-sm border rounded-lg disabled:opacity-40 hover:bg-gray-50 transition-colors"
              >
                ← Previous
              </button>
              <span className="text-sm text-gray-500">
                Page {page + 1} of {totalPages}
              </span>
              <button
                onClick={() => setPage(p => Math.min(totalPages - 1, p + 1))}
                disabled={page >= totalPages - 1}
                className="px-4 py-2 text-sm border rounded-lg disabled:opacity-40 hover:bg-gray-50 transition-colors"
              >
                Next →
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
