import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import axios from 'axios'
import { accountsApi } from '../api/client'

interface Props {
  accountId: string
  onClose: () => void
}

export default function DepositModal({ accountId, onClose }: Props) {
  const qc = useQueryClient()
  const [amountRupees, setAmountRupees] = useState('')
  const [error, setError] = useState<string | null>(null)

  const mutation = useMutation({
    mutationFn: () =>
      accountsApi.deposit(accountId, Math.round(parseFloat(amountRupees) * 100)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['accounts'] })
      onClose()
    },
    onError: (err: unknown) => {
      const msg = axios.isAxiosError(err)
        ? (err.response?.data?.message ?? err.message)
        : err instanceof Error ? err.message : 'Deposit failed'
      setError(msg)
    },
  })

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    const amount = parseFloat(amountRupees)
    if (isNaN(amount) || amount <= 0) { setError('Enter a valid amount'); return }
    mutation.mutate()
  }

  return (
    <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50">
      <div className="bg-white rounded-2xl shadow-xl p-8 w-full max-w-sm">
        <h2 className="text-xl font-bold mb-1">Deposit Funds</h2>
        <p className="text-sm text-gray-500 mb-6">
          Add funds to account <span className="font-mono">{accountId.slice(0, 8)}…</span>
        </p>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="block text-sm text-gray-600 mb-1">Amount (₹)</label>
            <input
              type="number"
              min="0.01"
              step="0.01"
              autoFocus
              className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-500"
              value={amountRupees}
              onChange={e => setAmountRupees(e.target.value)}
              placeholder="e.g. 10000.00"
            />
          </div>

          {error && <p className="text-red-600 text-sm">{error}</p>}

          <div className="flex gap-3 pt-2">
            <button
              type="submit"
              disabled={mutation.isPending}
              className="flex-1 bg-green-600 hover:bg-green-700 disabled:opacity-50 text-white font-medium py-2 rounded-lg transition-colors"
            >
              {mutation.isPending ? 'Processing…' : 'Deposit'}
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
