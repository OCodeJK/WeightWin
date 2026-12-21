import { useState } from 'react'
import { supabase } from '../lib/supabase'

export default function TriggerWin() {
  const [triggering, setTriggering] = useState(false)
  const [result, setResult] = useState(null)

  async function handleTrigger() {
    setTriggering(true)
    setResult(null)
    const { error } = await supabase.from('win_events').insert({ guessed_weight: 0 })
    setTriggering(false)
    if (error) {
      setResult('error')
    } else {
      setResult('success')
      setTimeout(() => setResult(null), 3000)
    }
  }

  return (
    <div className="flex flex-col items-center justify-center py-16">
      <h2 className="font-heading text-xl text-white mb-2">Cashier — Trigger Win</h2>
      <p className="text-white/40 text-sm font-body mb-12">
        Press the button when a customer wins a free bowl.
      </p>
      <button
        onClick={handleTrigger}
        disabled={triggering}
        className="bg-win text-white font-heading text-3xl px-20 py-10 rounded-3xl hover:bg-win/90 active:scale-95 transition-all disabled:opacity-50 shadow-lg shadow-win/20"
      >
        {triggering ? 'Sending…' : '🏆  TRIGGER WIN'}
      </button>

      {result === 'success' && (
        <p className="text-green-400 mt-8 text-lg font-body animate-pulse">
          ✓ Win triggered — TV should react now!
        </p>
      )}
      {result === 'error' && (
        <p className="text-red-400 mt-8 text-lg font-body">
          Failed to trigger. Check your Supabase connection.
        </p>
      )}
    </div>
  )
}
