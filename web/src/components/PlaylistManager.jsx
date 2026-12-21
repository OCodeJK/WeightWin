import { useEffect, useState } from 'react'
import { supabase } from '../lib/supabase'
import {
  DndContext,
  closestCenter,
  KeyboardSensor,
  PointerSensor,
  useSensor,
  useSensors,
} from '@dnd-kit/core'
import {
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
  arrayMove,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'

function SortableItem({ item, onDelete, onDurationChange }) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: item.id,
  })

  return (
    <div
      ref={setNodeRef}
      style={{
        transform: CSS.Transform.toString(transform),
        transition,
        opacity: isDragging ? 0.4 : 1,
        zIndex: isDragging ? 50 : 'auto',
      }}
      className="flex items-center gap-3 bg-white/5 border border-white/10 rounded-xl px-4 py-3 hover:border-white/20 transition-colors"
    >
      {/* Drag handle */}
      <button
        {...attributes}
        {...listeners}
        className="cursor-grab active:cursor-grabbing text-white/20 hover:text-white/50 transition-colors p-1 shrink-0 touch-none"
        aria-label="Drag to reorder"
      >
        <svg width="16" height="16" viewBox="0 0 16 16" fill="currentColor">
          <circle cx="5" cy="4" r="1.5" /><circle cx="11" cy="4" r="1.5" />
          <circle cx="5" cy="8" r="1.5" /><circle cx="11" cy="8" r="1.5" />
          <circle cx="5" cy="12" r="1.5" /><circle cx="11" cy="12" r="1.5" />
        </svg>
      </button>

      {item.media_type === 'video' ? (
        <video
          src={item.image_url}
          className="w-20 h-12 object-cover rounded-lg shrink-0 bg-white/10"
          muted
          preload="metadata"
        />
      ) : (
        <img
          src={item.image_url}
          alt={item.label}
          className="w-20 h-12 object-cover rounded-lg shrink-0 bg-white/10"
        />
      )}

      <div className="flex-1 min-w-0">
        <div className="text-white text-sm font-medium truncate">{item.label}</div>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        <input
          type="number"
          min="1"
          max="300"
          value={item.duration_seconds}
          onChange={e => onDurationChange(item.id, Number(e.target.value))}
          className="w-16 bg-white/10 border border-white/20 rounded-lg px-2 py-1.5 text-white text-sm text-center outline-none focus:border-gold transition-colors font-body"
        />
        <span className="text-white/30 text-xs">sec</span>
      </div>

      <button
        onClick={() => onDelete(item.id)}
        className="text-red-400/60 hover:text-red-400 transition-colors shrink-0 text-sm px-2 py-1"
      >
        Remove
      </button>
    </div>
  )
}

export default function PlaylistManager() {
  const [screens, setScreens] = useState([])
  const [selectedScreen, setSelectedScreen] = useState(null)
  const [items, setItems] = useState([])
  const [loadingItems, setLoadingItems] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [label, setLabel] = useState('')
  const [error, setError] = useState(null)

  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates })
  )

  useEffect(() => {
    supabase
      .from('screens')
      .select('*')
      .order('created_at')
      .then(({ data }) => {
        setScreens(data || [])
        if (data?.length > 0) setSelectedScreen(data[0])
      })
  }, [])

  useEffect(() => {
    if (!selectedScreen) return
    setLoadingItems(true)
    supabase
      .from('playlists')
      .select('*')
      .eq('screen_id', selectedScreen.id)
      .order('order', { ascending: true })
      .then(({ data }) => {
        setItems(data || [])
        setLoadingItems(false)
      })
  }, [selectedScreen])

  async function handleUpload(e) {
    const file = e.target.files?.[0]
    if (!file || !selectedScreen) return

    setUploading(true)
    setError(null)

    const mediaType = file.type.startsWith('video/') ? 'video' : 'image'
    const ext = file.name.split('.').pop()
    const fileName = `${selectedScreen.screen_code}/${Date.now()}.${ext}`

    const { data: uploaded, error: uploadError } = await supabase.storage
      .from('advertisments')
      .upload(fileName, file, { cacheControl: '3600', upsert: false })

    if (uploadError) {
      setError('Upload failed: ' + uploadError.message)
      setUploading(false)
      return
    }

    const { data: { publicUrl } } = supabase.storage
      .from('advertisments')
      .getPublicUrl(uploaded.path)

    const newOrder = items.length

    const { data: inserted } = await supabase
      .from('playlists')
      .insert({
        screen_id: selectedScreen.id,
        label: label.trim() || file.name,
        duration_seconds: 10,
        order: newOrder,
        image_url: publicUrl,
        media_type: mediaType,
      })
      .select()
      .single()

    if (inserted) setItems(prev => [...prev, inserted])
    setLabel('')
    setUploading(false)
    e.target.value = ''
  }

  async function handleDelete(id) {
    if (!confirm('Remove this item from the playlist?')) return
    const item = items.find(i => i.id === id)
    if (item) {
      const parts = item.image_url.split('/advertisments/')
      if (parts[1]) {
        await supabase.storage.from('advertisments').remove([parts[1]])
      }
    }
    await supabase.from('playlists').delete().eq('id', id)
    setItems(prev => prev.filter(i => i.id !== id))
  }

  async function handleDurationChange(id, value) {
    setItems(prev => prev.map(i => i.id === id ? { ...i, duration_seconds: value } : i))
    await supabase.from('playlists').update({ duration_seconds: value }).eq('id', id)
  }

  async function handleDragEnd({ active, over }) {
    if (!over || active.id === over.id) return

    const oldIndex = items.findIndex(i => i.id === active.id)
    const newIndex = items.findIndex(i => i.id === over.id)
    const reordered = arrayMove(items, oldIndex, newIndex).map((item, i) => ({
      ...item,
      order: i,
    }))

    setItems(reordered)
    await Promise.all(
      reordered.map(item =>
        supabase.from('playlists').update({ order: item.order }).eq('id', item.id)
      )
    )
  }

  if (screens.length === 0) {
    return (
      <div>
        <h2 className="font-heading text-xl text-white mb-4">Playlists</h2>
        <p className="text-white/30 font-body text-sm py-8 text-center border border-dashed border-white/10 rounded-2xl">
          Add screens first, then configure their playlists here
        </p>
      </div>
    )
  }

  return (
    <div>
      <h2 className="font-heading text-xl text-white mb-6">Playlists</h2>

      {/* Screen tabs */}
      <div className="flex gap-2 flex-wrap mb-6">
        {screens.map(screen => (
          <button
            key={screen.id}
            onClick={() => setSelectedScreen(screen)}
            className={`px-4 py-2 rounded-xl text-sm font-medium transition-colors ${
              selectedScreen?.id === screen.id
                ? 'bg-gold text-dark'
                : 'bg-white/10 text-white/60 hover:text-white hover:bg-white/15'
            }`}
          >
            {screen.name}
          </button>
        ))}
      </div>

      {/* Upload row */}
      <div className="flex gap-3 items-end mb-6 flex-wrap">
        <div className="flex-1 min-w-[160px]">
          <label className="block text-white/40 text-xs mb-1.5 uppercase tracking-wider">Label (optional)</label>
          <input
            value={label}
            onChange={e => setLabel(e.target.value)}
            placeholder="Ad name"
            className="w-full bg-white/10 border border-white/20 rounded-xl px-4 py-2.5 text-white placeholder-white/30 outline-none focus:border-gold transition-colors font-body text-sm"
          />
        </div>
        <label
          className={`flex items-center gap-2 px-6 py-2.5 rounded-xl font-heading text-sm cursor-pointer transition-all ${
            uploading
              ? 'bg-gold/40 text-dark/50 cursor-not-allowed'
              : 'bg-gold text-dark hover:bg-gold/90 active:scale-95'
          }`}
        >
          {uploading ? 'Uploading…' : '+ Upload Media'}
          <input
            type="file"
            accept="image/*,video/*"
            onChange={handleUpload}
            disabled={uploading}
            className="hidden"
          />
        </label>
      </div>

      {error && (
        <p className="text-red-400 text-sm bg-red-500/10 px-4 py-2 rounded-lg mb-4 font-body">
          {error}
        </p>
      )}

      {/* Playlist items */}
      {loadingItems ? (
        <div className="space-y-2">
          {[1, 2, 3].map(i => (
            <div key={i} className="h-16 bg-white/5 rounded-xl animate-pulse" />
          ))}
        </div>
      ) : items.length === 0 ? (
        <p className="text-white/20 font-body text-sm py-10 text-center border border-dashed border-white/10 rounded-2xl">
          No media yet — upload an image or video to get started
        </p>
      ) : (
        <>
          <p className="text-white/30 text-xs font-body mb-3">
            Drag to reorder · {items.length} item{items.length !== 1 ? 's' : ''}
          </p>
          <DndContext
            sensors={sensors}
            collisionDetection={closestCenter}
            onDragEnd={handleDragEnd}
          >
            <SortableContext
              items={items.map(i => i.id)}
              strategy={verticalListSortingStrategy}
            >
              <div className="space-y-2">
                {items.map(item => (
                  <SortableItem
                    key={item.id}
                    item={item}
                    onDelete={handleDelete}
                    onDurationChange={handleDurationChange}
                  />
                ))}
              </div>
            </SortableContext>
          </DndContext>
        </>
      )}
    </div>
  )
}
