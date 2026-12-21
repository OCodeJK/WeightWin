import { useEffect, useRef, useState } from 'react'

export default function AdSlideshow({ items, paused }) {
  const [currentIndex, setCurrentIndex] = useState(0)
  const [visible, setVisible] = useState(true)
  const videoRef = useRef(null)

  const current = items[currentIndex]
  const isVideo = current?.media_type === 'video'

  // Image timer — videos advance via onEnded instead
  useEffect(() => {
    if (items.length === 0 || paused || isVideo) return

    const duration = (current?.duration_seconds ?? 10) * 1000
    const timer = setTimeout(() => {
      setVisible(false)
      setTimeout(() => {
        setCurrentIndex(prev => (prev + 1) % items.length)
        setVisible(true)
      }, 400)
    }, duration)

    return () => clearTimeout(timer)
  }, [currentIndex, items, paused, isVideo, current])

  // Play/pause video when the current item or paused state changes
  useEffect(() => {
    if (!isVideo || !videoRef.current) return
    if (paused) {
      videoRef.current.pause()
    } else {
      videoRef.current.currentTime = 0
      videoRef.current.play().catch(() => {})
    }
  }, [currentIndex, isVideo, paused])

  if (items.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center w-full h-full bg-dark gap-6">
        <div className="text-8xl opacity-20">🖼️</div>
        <p className="text-white/20 font-body text-2xl">No ads configured</p>
        <p className="text-white/10 font-body text-base">
          Add images via the Admin panel → Playlists
        </p>
      </div>
    )
  }

  const sharedClass = `w-full h-full object-cover transition-opacity duration-400 ${
    visible ? 'opacity-100' : 'opacity-0'
  }`

  return (
    <div className="relative w-full h-full overflow-hidden">
      {isVideo ? (
        <video
          ref={videoRef}
          key={current.id}
          src={current.image_url}
          autoPlay
          muted
          playsInline
          onEnded={() => {
            setVisible(false)
            setTimeout(() => {
              setCurrentIndex(prev => (prev + 1) % items.length)
              setVisible(true)
            }, 400)
          }}
          className={sharedClass}
          style={{ transitionDuration: '400ms' }}
        />
      ) : (
        <img
          key={current.id}
          src={current.image_url}
          alt=""
          className={sharedClass}
          style={{ transitionDuration: '400ms' }}
        />
      )}
      <div className="absolute inset-0 bg-gradient-to-b from-black/10 via-transparent to-black/20 pointer-events-none" />
    </div>
  )
}
