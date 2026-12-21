import { useEffect, useState } from 'react'
import { supabase } from '../lib/supabase'

export default function ScreensManager() {
  const [screens, setScreens] = useState([])
  const [loading, setLoading] = useState(true)
  const [name, setName] = useState('')
  const [code, setCode] = useState('')
  const [adding, setAdding] = useState(false)
  const [copied, setCopied] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    fetchScreens()
  }, [])

  async function fetchScreens() {
    const { data } = await supabase.from('screens').select('*').order('created_at')
    setScreens(data || [])
    setLoading(false)
  }

  async function handleAdd(e) {
    e.preventDefault()
    if (!name.trim() || !code.trim()) return
    setAdding(true)
    setError(null)

    const { error } = await supabase.from('screens').insert({
      name: name.trim(),
      screen_code: code.trim(),
    })

    if (error) {
      setError(error.message.includes('unique') ? 'Screen code already exists.' : error.message)
    } else {
      setName('')
      setCode('')
      await fetchScreens()
    }
    setAdding(false)
  }

  async function handleDelete(screen) {
    if (!confirm(`Delete "${screen.name}" and all its playlist items?`)) return
    await supabase.from('screens').delete().eq('id', screen.id)
    fetchScreens()
  }

  function copyDisplayUrl(screenCode) {
    const url = `${window.location.origin}/tv/${screenCode}`
    navigator.clipboard.writeText(url)
    setCopied(screenCode)
    setTimeout(() => setCopied(null), 2000)
  }

  if (loading) {
    return <div className="text-white/40 font-body animate-pulse">Loading screens…</div>
  }

  return (
    <div>
      <h2 className="font-heading text-xl text-white mb-6">Screens</h2>

      <form onSubmit={handleAdd} className="flex gap-3 mb-8 flex-wrap">
        <input
          value={name}
          onChange={e => setName(e.target.value)}
          placeholder="Screen name (e.g. TV Near Entrance)"
          className="flex-1 min-w-[200px] bg-white/10 border border-white/20 rounded-xl px-4 py-2.5 text-white placeholder-white/30 outline-none focus:border-gold transition-colors font-body"
        />
        <input
          value={code}
          onChange={e => setCode(e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, '_'))}
          placeholder="screen_code"
          className="w-44 bg-white/10 border border-white/20 rounded-xl px-4 py-2.5 text-white placeholder-white/30 outline-none focus:border-gold transition-colors font-mono text-sm"
        />
        <button
          type="submit"
          disabled={adding || !name || !code}
          className="bg-gold text-dark font-heading px-6 py-2.5 rounded-xl hover:bg-gold/90 transition-colors disabled:opacity-40"
        >
          {adding ? 'Adding…' : 'Add Screen'}
        </button>
      </form>

      {error && (
        <p className="text-red-400 text-sm bg-red-500/10 px-4 py-2 rounded-lg mb-4 font-body">
          {error}
        </p>
      )}

      <div className="space-y-3">
        {screens.length === 0 && (
          <p className="text-white/30 font-body text-sm py-8 text-center border border-dashed border-white/10 rounded-2xl">
            No screens yet — add one above to get started
          </p>
        )}
        {screens.map(screen => (
          <div
            key={screen.id}
            className="flex items-center gap-4 bg-white/5 border border-white/10 rounded-2xl px-5 py-4 group hover:border-white/20 transition-colors"
          >
            <div className="w-2 h-2 rounded-full bg-win animate-pulse" />
            <div className="flex-1 min-w-0">
              <div className="text-white font-medium truncate">{screen.name}</div>
              <div className="text-white/30 text-xs font-mono mt-0.5">{screen.screen_code}</div>
            </div>
            <div className="flex gap-2 shrink-0">
              <button
                onClick={() => copyDisplayUrl(screen.screen_code)}
                className="text-sm px-3 py-1.5 rounded-lg border border-white/20 text-white/60 hover:text-white hover:border-white/40 transition-colors font-body"
              >
                {copied === screen.screen_code ? '✓ Copied!' : 'Copy URL'}
              </button>
              <button
                onClick={() => handleDelete(screen)}
                className="text-sm px-3 py-1.5 rounded-lg border border-red-500/20 text-red-400/70 hover:text-red-400 hover:border-red-500/40 hover:bg-red-500/5 transition-colors font-body"
              >
                Delete
              </button>
            </div>
          </div>
        ))}
      </div>

      {screens.length > 0 && (
        <p className="text-white/20 text-xs font-body mt-4">
          Display URL pattern: <span className="font-mono">{window.location.origin}/tv/1</span>
        </p>
      )}
    </div>
  )
}
