import { useQuery } from '@tanstack/react-query'
import { accountsApi, transfersApi, formatAmount } from '../api/client'
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Cell,
} from 'recharts'

const STATUS_COLORS: Record<string, string> = {
  COMPLETED: '#22c55e',
  PENDING:   '#f59e0b',
  PROCESSING:'#3b82f6',
  FAILED:    '#ef4444',
  REVERSED:  '#8b5cf6',
}

export default function Dashboard() {
  const { data: accounts = [] } = useQuery({
    queryKey: ['accounts'],
    queryFn: accountsApi.list,
  })

  const { data: transfers = [] } = useQuery({
    queryKey: ['transfers'],
    queryFn: () => transfersApi.list(0, 100).then(r => r.content),
  })

  const totalBalance = accounts.reduce((sum, a) => sum + a.balancePaise, 0)
  const activeAccounts = accounts.filter(a => a.status === 'ACTIVE').length

  const statusCounts = transfers.reduce<Record<string, number>>((acc, t) => {
    acc[t.status] = (acc[t.status] ?? 0) + 1
    return acc
  }, {})

  const chartData = Object.entries(statusCounts).map(([status, count]) => ({ status, count }))

  const recentTransfers = [...transfers]
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    .slice(0, 5)

  return (
    <div className="space-y-8">
      <h1 className="text-2xl font-bold text-gray-900">Dashboard</h1>

      {/* KPI cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <KpiCard label="Total Balance" value={formatAmount(totalBalance)} />
        <KpiCard label="Active Accounts" value={String(activeAccounts)} />
        <KpiCard label="Total Transfers" value={String(transfers.length)} />
      </div>

      {/* Transfer status chart */}
      <div className="bg-white rounded-xl shadow-sm p-6 border border-gray-100">
        <h2 className="text-lg font-semibold mb-4">Transfer Status Breakdown</h2>
        {chartData.length === 0 ? (
          <p className="text-gray-400 text-sm">No transfers yet.</p>
        ) : (
          <ResponsiveContainer width="100%" height={220}>
            <BarChart data={chartData} barSize={40}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} />
              <XAxis dataKey="status" tick={{ fontSize: 12 }} />
              <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
              <Tooltip />
              <Bar dataKey="count" radius={[4, 4, 0, 0]}>
                {chartData.map(entry => (
                  <Cell key={entry.status} fill={STATUS_COLORS[entry.status] ?? '#6b7280'} />
                ))}
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        )}
      </div>

      {/* Recent transfers */}
      <div className="bg-white rounded-xl shadow-sm p-6 border border-gray-100">
        <h2 className="text-lg font-semibold mb-4">Recent Transfers</h2>
        {recentTransfers.length === 0 ? (
          <p className="text-gray-400 text-sm">No transfers yet.</p>
        ) : (
          <table className="w-full text-sm">
            <thead>
              <tr className="text-left text-gray-500 border-b">
                <th className="pb-2">ID</th>
                <th className="pb-2">Amount</th>
                <th className="pb-2">Status</th>
                <th className="pb-2">Date</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-50">
              {recentTransfers.map(t => (
                <tr key={t.id} className="hover:bg-gray-50">
                  <td className="py-2 font-mono text-xs text-gray-500">{t.id.slice(0, 8)}…</td>
                  <td className="py-2 font-medium">{formatAmount(t.amount, t.currency)}</td>
                  <td className="py-2">
                    <StatusBadge status={t.status} />
                  </td>
                  <td className="py-2 text-gray-500">
                    {new Date(t.createdAt).toLocaleDateString()}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  )
}

function KpiCard({ label, value }: { label: string; value: string }) {
  return (
    <div className="bg-white rounded-xl shadow-sm p-6 border border-gray-100">
      <p className="text-sm text-gray-500">{label}</p>
      <p className="text-3xl font-bold mt-1 text-gray-900">{value}</p>
    </div>
  )
}

function StatusBadge({ status }: { status: string }) {
  const colors: Record<string, string> = {
    COMPLETED:  'bg-green-100 text-green-700',
    PENDING:    'bg-yellow-100 text-yellow-700',
    PROCESSING: 'bg-blue-100 text-blue-700',
    FAILED:     'bg-red-100 text-red-700',
    REVERSED:   'bg-purple-100 text-purple-700',
  }
  return (
    <span className={`px-2 py-0.5 rounded-full text-xs font-medium ${colors[status] ?? 'bg-gray-100 text-gray-600'}`}>
      {status}
    </span>
  )
}
