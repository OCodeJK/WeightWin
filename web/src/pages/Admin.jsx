import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { supabase } from '../lib/supabase'
import ScreensManager from '../components/ScreensManager'
import PlaylistManager from '../components/PlaylistManager'
import WinnerLog from '../components/WinnerLog'
const TABS = [
  { id: 'screens', label: 'Screens' },
  { id: 'playlists', label: 'Playlists' },
  { id: 'winners', label: 'Winner Log' },
  { id: 'settings', label: 'Settings' },
]

export default function Admin() {
  const [session, setSession] = useState(null)
  const [loading, setLoading] = useState(true)
  const [activeTab, setActiveTab] = useState('screens')
  const navigate = useNavigate()

  useEffect(() => {
    supabase.auth.getSession().then(({ data: { session } }) => {
      if (!session) navigate('/login')
      setSession(session)
      setLoading(false)
    })

    const { data: { subscription } } = supabase.auth.onAuthStateChange((_event, session) => {
      setSession(session)
      if (!session) navigate('/login')
    })

    return () => subscription.unsubscribe()
  }, [navigate])

  async function handleSignOut() {
    await supabase.auth.signOut()
  }

  if (loading) {
    return (
      <div className="flex items-center justify-center h-screen bg-dark">
        <div className="text-white/40 font-body text-lg animate-pulse">Loading…</div>
      </div>
    )
  }

  if (!session) return null

  return (
    <div className="min-h-screen bg-dark text-white font-body flex flex-col">
      <header className="border-b border-white/10 px-6 py-4 flex items-center justify-between shrink-0">
        <div className="flex items-center gap-3">
          <span className="text-2xl">🏆</span>
          <h1 className="font-heading text-gold text-xl tracking-wider">WeightWin Admin</h1>
        </div>
        <div className="flex items-center gap-4">
          <span className="text-white/30 text-sm">{session.user.email}</span>
          <button
            onClick={handleSignOut}
            className="text-sm text-white/50 hover:text-white transition-colors px-3 py-1.5 rounded-lg hover:bg-white/5"
          >
            Sign out
          </button>
        </div>
      </header>

      <div className="border-b border-white/10 px-6 shrink-0">
        <nav className="flex gap-1">
          {TABS.map(tab => (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id)}
              className={`px-4 py-3 text-sm font-medium transition-colors border-b-2 -mb-px ${
                activeTab === tab.id
                  ? 'border-gold text-gold'
                  : 'border-transparent text-white/50 hover:text-white'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </nav>
      </div>

      <main className="flex-1 p-6 max-w-5xl w-full mx-auto">
        {activeTab === 'screens' && <ScreensManager />}
        {activeTab === 'playlists' && <PlaylistManager />}
        {activeTab === 'winners' && <WinnerLog />}
        {activeTab === 'settings' && <SettingsPanel />}
      </main>
    </div>
  )
}

function SettingsPanel() {
  const [winnerDuration, setWinnerDuration] = useState(12)
  const [totalBowls, setTotalBowls] = useState(0)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)
  const [saveError, setSaveError] = useState(null)

  const [soundFile, setSoundFile] = useState(null)
  const [soundUploading, setSoundUploading] = useState(false)
  const [soundUploaded, setSoundUploaded] = useState(false)
  const [soundError, setSoundError] = useState(null)
  const [currentSoundName, setCurrentSoundName] = useState(null)

  useEffect(() => {
    supabase
      .from('settings')
      .select('key, value')
      .in('key', ['winner_duration', 'total_bowls_given', 'celebration_sound_name'])
      .then(({ data }) => {
        if (data) {
          data.forEach(row => {
            if (row.key === 'winner_duration') setWinnerDuration(Number(row.value))
            if (row.key === 'total_bowls_given') setTotalBowls(Number(row.value))
            if (row.key === 'celebration_sound_name') setCurrentSoundName(row.value)
          })
        }
        setLoading(false)
      })
  }, [])

  async function handleSoundUpload() {
    if (!soundFile) return
    setSoundUploading(true)
    setSoundError(null)
    const { error } = await supabase.storage
      .from('sounds')
      .upload('celebration', soundFile, { upsert: true, contentType: soundFile.type })
    if (error) {
      setSoundError(error.message)
      setSoundUploading(false)
      return
    }
    await supabase.from('settings').upsert(
      { key: 'celebration_sound_name', value: soundFile.name, updated_at: new Date().toISOString() },
      { onConflict: 'key' }
    )
    setCurrentSoundName(soundFile.name)
    setSoundFile(null)
    setSoundUploading(false)
    setSoundUploaded(true)
    setTimeout(() => setSoundUploaded(false), 2000)
  }

  async function handleSave() {
    setSaving(true)
    setSaveError(null)
    const { error } = await supabase.from('settings').upsert(
      [
        { key: 'winner_duration', value: String(winnerDuration), updated_at: new Date().toISOString() },
        { key: 'total_bowls_given', value: String(totalBowls), updated_at: new Date().toISOString() },
      ],
      { onConflict: 'key' }
    )
    setSaving(false)
    if (error) {
      setSaveError(error.message)
    } else {
      setSaved(true)
      setTimeout(() => setSaved(false), 2000)
    }
  }

  return (
    <div className="max-w-md">
      <h2 className="font-heading text-xl text-white mb-6">Settings</h2>
      <div className="bg-white/5 border border-white/10 rounded-2xl p-6 space-y-6">

        <div>
          <label className="block text-white/60 text-sm mb-2">
            Winner Screen Time (seconds)
          </label>
          {loading ? (
            <div className="h-12 bg-white/10 rounded-xl animate-pulse" />
          ) : (
            <>
              <div className="flex items-center gap-3">
                <input
                  type="number"
                  min="5"
                  max="60"
                  value={winnerDuration}
                  onChange={e => setWinnerDuration(Number(e.target.value))}
                  className="w-32 bg-white/10 border border-white/20 rounded-xl px-4 py-3 text-white text-xl font-bold text-center outline-none focus:border-gold transition-colors"
                />
                <span className="text-white/40 text-lg">seconds</span>
              </div>
              <p className="text-white/30 text-xs mt-2">
                How long the celebration screen stays on the TV before returning to ads.
              </p>
            </>
          )}
        </div>

        <div>
          <label className="block text-white/60 text-sm mb-2">
            Total Free Bowls Given
          </label>
          {loading ? (
            <div className="h-12 bg-white/10 rounded-xl animate-pulse" />
          ) : (
            <>
              <div className="flex items-center gap-3">
                <input
                  type="number"
                  min="0"
                  value={totalBowls}
                  onChange={e => setTotalBowls(Number(e.target.value))}
                  className="w-32 bg-white/10 border border-white/20 rounded-xl px-4 py-3 text-white text-xl font-bold text-center outline-none focus:border-gold transition-colors"
                />
                <span className="text-white/40 text-lg">bowls</span>
              </div>
              <p className="text-white/30 text-xs mt-2">
                The counter shown on the celebration screen. Auto-increments on each win — adjust here to correct the count.
              </p>
            </>
          )}
        </div>

        <div>
          <label className="block text-white/60 text-sm mb-2">Celebration Sound</label>
          <div className="space-y-2">
            <p className="text-white/40 text-xs">
              {currentSoundName ? `Current: ${currentSoundName}` : 'Current: Default (built-in)'}
            </p>
            <input
              type="file"
              accept="audio/*"
              onChange={e => setSoundFile(e.target.files[0] || null)}
              className="block text-sm text-white/50 file:mr-3 file:py-1.5 file:px-4 file:rounded-lg file:border-0 file:text-sm file:bg-white/10 file:text-white hover:file:bg-white/20 file:cursor-pointer"
            />
            {soundFile && (
              <button
                onClick={handleSoundUpload}
                disabled={soundUploading}
                className="bg-gold/20 text-gold border border-gold/30 font-heading px-6 py-2 rounded-xl hover:bg-gold/30 transition-colors disabled:opacity-50 text-sm"
              >
                {soundUploaded ? '✓ Uploaded!' : soundUploading ? 'Uploading…' : `Upload "${soundFile.name}"`}
              </button>
            )}
            {soundError && <p className="text-red-400 text-xs">Upload failed: {soundError}</p>}
            <p className="text-white/30 text-xs">
              TV app picks up the new sound on next restart. Supports MP3, OGG, WAV, M4A.
            </p>
          </div>
        </div>

        <button
          onClick={handleSave}
          disabled={saving || loading}
          className="bg-gold text-dark font-heading px-8 py-2.5 rounded-xl hover:bg-gold/90 transition-colors disabled:opacity-50"
        >
          {saved ? '✓ Saved!' : saving ? 'Saving…' : 'Save Changes'}
        </button>
        {saveError && (
          <p className="text-red-400 text-xs mt-2">Save failed: {saveError}</p>
        )}
      </div>
    </div>
  )
}
