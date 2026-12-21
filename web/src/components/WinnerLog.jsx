import { useEffect, useState } from 'react'
import { supabase } from '../lib/supabase'

export default function WinnerLog() {
  const [winners, setWinners] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    supabase
      .from('winners')
      .select('*')
      .order('created_at', { ascending: false })
      .limit(200)
      .then(({ data }) => {
        setWinners(data || [])
        setLoading(false)
      })
  }, [])

  if (loading) {
    return <div className="text-white/40 font-body animate-pulse">Loading winners…</div>
  }

  return (
    <div>
      <div className="flex items-baseline gap-4 mb-6">
        <h2 className="font-heading text-xl text-white">Winner Log</h2>
        {winners.length > 0 && (
          <span className="text-white/30 text-sm font-body">{winners.length} total</span>
        )}
      </div>

      {winners.length === 0 ? (
        <div className="py-16 text-center border border-dashed border-white/10 rounded-2xl">
          <div className="text-5xl mb-4">🏆</div>
          <p className="text-white/30 font-body">No winners yet</p>
          <p className="text-white/20 font-body text-sm mt-1">
            Use the cashier app to log a winning guess
          </p>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-white/10">
          <table className="w-full text-sm font-body">
            <thead>
              <tr className="border-b border-white/10 bg-white/[0.03]">
                <th className="px-4 py-3 text-left text-white/40 font-medium">Date & Time</th>
                <th className="px-4 py-3 text-right text-white/40 font-medium">Guess</th>
              </tr>
            </thead>
            <tbody>
              {winners.map((winner, i) => (
                <tr
                  key={winner.id}
                  className={`border-b border-white/[0.05] hover:bg-white/[0.03] transition-colors ${
                    i % 2 === 1 ? 'bg-white/[0.02]' : ''
                  }`}
                >
                  <td className="px-4 py-3 text-white/40 whitespace-nowrap">
                    {new Date(winner.created_at).toLocaleString()}
                  </td>
                  <td className="px-4 py-3 text-right text-gold tabular-nums">
                    {winner.guessed_weight}g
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
