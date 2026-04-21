import { useState } from 'react'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { accountsApi, formatAmount } from '../api/client'
import TransferModal from '../components/TransferModal'
import DepositModal from '../components/DepositModal'

export default function Accounts() {
  const qc = useQueryClient()
  const [showCreate, setShowCreate] = useState(false)
  const [transferTarget, setTransferTarget] = useState<string | null>(null)
  const [depositTarget, setDepositTarget] = useState<string | null>(null)
  const [ownerName, setOwnerName] = useState('')
  const [currency, setCurrency] = useState('INR')

  const { data: accounts = [], isLoading } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountsApi.list,
  })

  const createMutation = useMutation({
    mutationFn: () => accountsApi.create({ ownerName, currency }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['accounts'] })
      setShowCreate(false)
      setOwnerName('')
    },
  })

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Accounts</h1>
        <button
          onClick={() => setShowCreate(true)}
          className="bg-blue-600 hover:bg-blue-700 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
        >
          + New Account
        </button>
      </div>

      {/* Create account form */}
      {showCreate && (
        <div className="bg-white border border-gray-200 rounded-xl p-6 shadow-sm space-y-4">
          <h2 className="font-semibold text-lg">Create Account</h2>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="block text-sm text-gray-600 mb-1">Owner Name</label>
              <input
                className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                value={ownerName}
                onChange={e => setOwnerName(e.target.value)}
                placeholder="e.g. Alice Kumar"
              />
            </div>
            <div>
              <label className="block text-sm text-gray-600 mb-1">Currency</label>
              <select
                className="w-full border rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
                value={currency}
                onChange={e => setCurrency(e.target.value)}
              >
                <option value="INR">INR</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
            </div>
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => createMutation.mutate()}
              disabled={!ownerName.trim() || createMutation.isPending}
              className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              {createMutation.isPending ? 'Creating…' : 'Create'}
            </button>
            <button
              onClick={() => setShowCreate(false)}
              className="text-sm text-gray-500 hover:text-gray-700 px-4 py-2"
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      {/* Account list */}
      {isLoading ? (
        <p className="text-gray-400">Loading accounts…</p>
      ) : accounts.length === 0 ? (
        <p className="text-gray-400">No accounts yet. Create one above.</p>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {accounts.map(account => (
            <div key={account.id} className="bg-white border border-gray-200 rounded-xl p-5 shadow-sm">
              <div className="flex items-start justify-between mb-3">
                <div>
                  <p className="font-semibold text-gray-900">{account.ownerName}</p>
                  <p className="text-xs text-gray-400 font-mono mt-0.5">{account.id.slice(0, 8)}…</p>
                </div>
                <StatusPill status={account.status} />
              </div>
              <p className="text-2xl font-bold text-blue-700">
                {formatAmount(account.balancePaise, account.currency)}
              </p>
              <p className="text-xs text-gray-400 mt-1">{account.currency}</p>
              <div className="mt-4 flex gap-2">
                <button
                  onClick={() => setDepositTarget(account.id)}
                  className="flex-1 border border-green-600 text-green-700 hover:bg-green-50 text-sm font-medium px-3 py-1.5 rounded-lg transition-colors"
                >
                  Deposit
                </button>
                <button
                  onClick={() => setTransferTarget(account.id)}
                  className="flex-1 border border-blue-600 text-blue-600 hover:bg-blue-50 text-sm font-medium px-3 py-1.5 rounded-lg transition-colors"
                >
                  Transfer
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {depositTarget && (
        <DepositModal
          accountId={depositTarget}
          onClose={() => setDepositTarget(null)}
        />
      )}

      {transferTarget && (
        <TransferModal
          sourceAccountId={transferTarget}
          accounts={accounts}
          onClose={() => setTransferTarget(null)}
        />
      )}
    </div>
  )
}

function StatusPill({ status }: { status: string }) {
  const colors: Record<string, string> = {
    ACTIVE:    'bg-green-100 text-green-700',
    SUSPENDED: 'bg-yellow-100 text-yellow-700',
    CLOSED:    'bg-gray-100 text-gray-500',
  }
  return (
    <span className={`text-xs px-2 py-0.5 rounded-full font-medium ${colors[status] ?? 'bg-gray-100 text-gray-600'}`}>
      {status}
    </span>
  )
}
