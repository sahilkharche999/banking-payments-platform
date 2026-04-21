import { useState } from 'react'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { accountsApi, scheduledTransfersApi, formatAmount } from '../api/client'

const CRON_PRESETS = [
  { label: 'Every hour',    value: '0 * * * *'   },
  { label: 'Daily 9am',     value: '0 9 * * *'   },
  { label: 'Weekly Monday', value: '0 9 * * MON' },
  { label: 'Monthly 1st',   value: '0 9 1 * *'   },
]

export default function ScheduledTransfers() {
  const qc = useQueryClient()
  const [showCreate, setShowCreate] = useState(false)
  const [sourceAccountId, setSourceAccountId] = useState('')
  const [destinationAccountId, setDestinationAccountId] = useState('')
  const [amountStr, setAmountStr] = useState('')
  const [cron, setCron] = useState('0 9 * * *')
  const [currency, setCurrency] = useState('INR')
  const [error, setError] = useState<string | null>(null)

  const { data: accounts = [] } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountsApi.list,
  })

  const { data: scheduled = [], isLoading } = useQuery({
    queryKey: ['scheduled-transfers', sourceAccountId],
    queryFn: () => scheduledTransfersApi.listForAccount(sourceAccountId),
    enabled: !!sourceAccountId,
  })

  const createMutation = useMutation({
    mutationFn: () => {
      const amountPaise = Math.round(parseFloat(amountStr) * 100)
      return scheduledTransfersApi.create({
        sourceAccountId,
        destinationAccountId,
        amountPaise,
        currency,
        cronExpression: cron,
      })
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['scheduled-transfers'] })
      setShowCreate(false)
      setAmountStr('')
      setError(null)
    },
    onError: (e: unknown) => {
      setError(e instanceof Error ? e.message : 'Failed to create scheduled transfer')
    },
  })

  const cancelMutation = useMutation({
    mutationFn: (id: string) => scheduledTransfersApi.cancel(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['scheduled-transfers'] }),
  })

  const STATUS_COLORS: Record<string, string> = {
    ACTIVE:    'bg-green-100 text-green-700',
    PAUSED:    'bg-yellow-100 text-yellow-700',
    CANCELLED: 'bg-gray-100 text-gray-500',
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Scheduled Transfers</h1>
        <button
          onClick={() => setShowCreate(true)}
          className="bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
        >
          + New Schedule
        </button>
      </div>

      {showCreate && (
        <div className="bg-white border border-gray-200 rounded-xl p-6 shadow-sm space-y-4">
          <h2 className="font-semibold text-lg">Create Scheduled Transfer</h2>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm text-gray-600 mb-1">From Account</label>
              <select
                className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                value={sourceAccountId}
                onChange={e => setSourceAccountId(e.target.value)}
              >
                <option value="">Select account…</option>
                {accounts.map(a => (
                  <option key={a.id} value={a.id}>
                    {a.ownerName} — {formatAmount(a.balancePaise, a.currency)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm text-gray-600 mb-1">To Account</label>
              <select
                className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                value={destinationAccountId}
                onChange={e => setDestinationAccountId(e.target.value)}
              >
                <option value="">Select account…</option>
                {accounts.filter(a => a.id !== sourceAccountId).map(a => (
                  <option key={a.id} value={a.id}>{a.ownerName}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-sm text-gray-600 mb-1">Amount</label>
              <div className="flex gap-2">
                <input
                  type="number"
                  min="0.01"
                  step="0.01"
                  className="flex-1 border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                  value={amountStr}
                  onChange={e => setAmountStr(e.target.value)}
                  placeholder="0.00"
                />
                <select
                  className="border rounded-lg px-2 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                  value={currency}
                  onChange={e => setCurrency(e.target.value)}
                >
                  <option>INR</option>
                  <option>USD</option>
                  <option>EUR</option>
                </select>
              </div>
            </div>
            <div>
              <label className="block text-sm text-gray-600 mb-1">Schedule</label>
              <select
                className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 mb-1"
                value={cron}
                onChange={e => setCron(e.target.value)}
              >
                {CRON_PRESETS.map(p => (
                  <option key={p.value} value={p.value}>{p.label}</option>
                ))}
                <option value="custom">Custom…</option>
              </select>
              <input
                className="w-full border rounded-lg px-3 py-2 text-sm font-mono focus:outline-none focus:ring-2 focus:ring-blue-500"
                value={cron}
                onChange={e => setCron(e.target.value)}
                placeholder="cron expression"
              />
            </div>
          </div>
          {error && <p className="text-red-600 text-sm">{error}</p>}
          <div className="flex gap-2">
            <button
              onClick={() => createMutation.mutate()}
              disabled={!sourceAccountId || !destinationAccountId || !amountStr || createMutation.isPending}
              className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              {createMutation.isPending ? 'Scheduling…' : 'Create Schedule'}
            </button>
            <button
              onClick={() => { setShowCreate(false); setError(null) }}
              className="text-sm text-gray-500 hover:text-gray-700 px-4 py-2"
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      <div>
        <label className="block text-sm text-gray-600 mb-2">View schedules for account</label>
        <select
          className="border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500 w-72"
          value={sourceAccountId}
          onChange={e => setSourceAccountId(e.target.value)}
        >
          <option value="">Select account…</option>
          {accounts.map(a => (
            <option key={a.id} value={a.id}>{a.ownerName}</option>
          ))}
        </select>
      </div>

      {!sourceAccountId ? null : isLoading ? (
        <p className="text-gray-400">Loading…</p>
      ) : scheduled.length === 0 ? (
        <p className="text-gray-400">No scheduled transfers for this account.</p>
      ) : (
        <div className="bg-white border border-gray-200 rounded-xl shadow-sm overflow-hidden">
          <table className="w-full text-sm">
            <thead className="bg-gray-50 border-b border-gray-200">
              <tr>
                <th className="text-left px-4 py-3 text-gray-500 font-medium">To</th>
                <th className="text-right px-4 py-3 text-gray-500 font-medium">Amount</th>
                <th className="text-left px-4 py-3 text-gray-500 font-medium">Cron</th>
                <th className="text-left px-4 py-3 text-gray-500 font-medium">Next Run</th>
                <th className="text-left px-4 py-3 text-gray-500 font-medium">Status</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-50">
              {scheduled.map(s => (
                <tr key={s.id} className="hover:bg-gray-50 transition-colors">
                  <td className="px-4 py-3 font-mono text-xs text-gray-500">{s.destinationAccountId.slice(0, 8)}…</td>
                  <td className="px-4 py-3 text-right font-semibold">{formatAmount(s.amountPaise, s.currency)}</td>
                  <td className="px-4 py-3 font-mono text-xs">{s.cronExpression}</td>
                  <td className="px-4 py-3 text-gray-500">{new Date(s.nextRunAt).toLocaleString()}</td>
                  <td className="px-4 py-3">
                    <span className={`px-2 py-0.5 rounded-full text-xs font-medium ${STATUS_COLORS[s.status] ?? 'bg-gray-100 text-gray-600'}`}>
                      {s.status}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right">
                    {s.status === 'ACTIVE' && (
                      <button
                        onClick={() => cancelMutation.mutate(s.id)}
                        disabled={cancelMutation.isPending}
                        className="text-xs text-red-600 hover:text-red-800 disabled:opacity-50"
                      >
                        Cancel
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
