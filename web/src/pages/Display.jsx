import { useEffect, useRef, useState } from 'react'
import { useParams } from 'react-router-dom'
import { supabase } from '../lib/supabase'
import AdSlideshow from '../components/AdSlideshow'
import CelebrationOverlay from '../components/CelebrationOverlay'

const WIN_COOLDOWN_MS = 15000

export default function Display() {
  const { id } = useParams()
  const screenCode = id ?? null
  const [playlist, setPlaylist] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [winEvent, setWinEvent] = useState(null)
  const [winKey, setWinKey] = useState(0)
  const lastWinAt = useRef(0)

  // Shared handler for both sources. Ref pattern so effects never capture a stale version.
  const triggerWinRef = useRef(null)
  triggerWinRef.current = (payload) => {
    const now = Date.now()
    if (now - lastWinAt.current < WIN_COOLDOWN_MS) return
    lastWinAt.current = now
    setWinEvent(payload)
    setWinKey(k => k + 1)
  }

  useEffect(() => {
    if (!id) {
      setError('No screen ID in URL. Use: /tv/1')
      setLoading(false)
      return
    }

    async function init() {
      const { data: screen, error: screenErr } = await supabase
        .from('screens')
        .select('id')
        .eq('screen_code', screenCode)
        .single()

      if (screenErr || !screen) {
        setError(`Screen "${screenCode}" not found in database`)
        setLoading(false)
        return
      }

      const { data: items } = await supabase
        .from('playlists')
        .select('*')
        .eq('screen_id', screen.id)
        .order('order', { ascending: true })

      setPlaylist(items || [])
      setLoading(false)
    }

    init()
  }, [screenCode])

  // Source 1: Supabase Realtime broadcast channel
  useEffect(() => {
    const channel = supabase.channel('win-events')
    channel
      .on('broadcast', { event: 'win' }, ({ payload }) => {
        triggerWinRef.current(payload)
      })
      .subscribe()

    return () => {
      supabase.removeChannel(channel)
    }
  }, [])

  // Source 2: POS WebSocket server
  useEffect(() => {
    const wsUrl = import.meta.env.VITE_POS_WS_URL
    const wsEvent = import.meta.env.VITE_POS_WS_EVENT
    if (!wsUrl || !wsEvent) return

    let ws
    let reconnectTimer
    let mounted = true

    function connect() {
      try {
        ws = new WebSocket(wsUrl)
      } catch {
        return // invalid URL — don't retry
      }

      ws.onmessage = (e) => {
        try {
          const msg = JSON.parse(e.data)
          if (msg.event === wsEvent) triggerWinRef.current(msg)
        } catch {}
      }

      ws.onclose = () => {
        if (mounted) reconnectTimer = setTimeout(connect, 3000)
      }

      ws.onerror = () => ws.close()
    }

    connect()

    return () => {
      mounted = false
      clearTimeout(reconnectTimer)
      ws?.close()
    }
  }, [])

  if (loading) {
    return (
      <div className="flex items-center justify-center h-screen bg-dark">
        <div className="text-white/40 text-2xl font-body animate-pulse">Loading...</div>
      </div>
    )
  }

  if (error) {
    return (
      <div className="flex flex-col items-center justify-center h-screen bg-dark gap-6">
        <div className="text-7xl">📺</div>
        <p className="text-white/60 font-body text-xl text-center px-8 max-w-md">{error}</p>
      </div>
    )
  }

  return (
    <div className="relative w-full h-screen overflow-hidden bg-dark cursor-none no-scrollbar">
      <AdSlideshow items={playlist} paused={winEvent !== null} />
      {winEvent && (
        <CelebrationOverlay
          key={winKey}
          event={winEvent}
          onDismiss={() => setWinEvent(null)}
        />
      )}
    </div>
  )
}
