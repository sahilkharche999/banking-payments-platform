import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import axios from 'axios'
import { transfersApi, type Account } from '../api/client'

interface Props {
  sourceAccountId: string
  accounts: Account[]
  onClose: () => void
}

export default function TransferModal({ sourceAccountId, accounts, onClose }: Props) {
  const qc = useQueryClient()
  const [destAccountId, setDestAccountId] = useState('')
  const [amountRupees, setAmountRupees] = useState('')
  const [error, setError] = useState<string | null>(null)

  const destinations = accounts.filter(a => a.id !== sourceAccountId && a.status === 'ACTIVE')

  const mutation = useMutation({
    mutationFn: () =>
      transfersApi.initiate(crypto.randomUUID(), {
        sourceAccountId,
        destinationAccountId: destAccountId,
        amountPaise: Math.round(parseFloat(amountRupees) * 100),
        currency: 'INR',
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['accounts'] })
      qc.invalidateQueries({ queryKey: ['transfers'] })
      onClose()
    },
    onError: (err: unknown) => {
      const msg = axios.isAxiosError(err)
        ? (err.response?.data?.message ?? err.message)
        : err instanceof Error ? err.message : 'Transfer failed'
      setError(msg)
    },
  })

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    if (!destAccountId) { setError('Select a destination account'); return }
    const amount = parseFloat(amountRupees)
    if (isNaN(amount) || amount <= 0) { setError('Enter a valid amount'); return }
    mutation.mutate()
  }

  return (
    <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50">
      <div className="bg-white rounded-2xl shadow-xl p-8 w-full max-w-md">
        <h2 className="text-xl font-bold mb-6">Initiate Transfer</h2>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm text-gray-600 mb-1">Destination Account</label>
            <select
              className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
              value={destAccountId}
              onChange={e => setDestAccountId(e.target.value)}
            >
              <option value="">Select account…</option>
              {destinations.map(a => (
                <option key={a.id} value={a.id}>
                  {a.ownerName} ({a.id.slice(0, 8)}…)
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="block text-sm text-gray-600 mb-1">Amount (₹)</label>
            <input
              type="number"
              min="0.01"
              step="0.01"
              className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
              value={amountRupees}
              onChange={e => setAmountRupees(e.target.value)}
              placeholder="e.g. 500.00"
            />
          </div>

          {error && <p className="text-red-600 text-sm">{error}</p>}

          <div className="flex gap-3 pt-2">
            <button
              type="submit"
              disabled={mutation.isPending}
              className="flex-1 bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-medium py-2 rounded-lg transition-colors"
            >
              {mutation.isPending ? 'Processing…' : 'Send Money'}
            </button>
            <button
              type="button"
              onClick={onClose}
              className="flex-1 border border-gray-300 text-gray-600 hover:bg-gray-50 font-medium py-2 rounded-lg transition-colors"
            >
              Cancel
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
