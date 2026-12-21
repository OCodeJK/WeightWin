import { useEffect, useState } from 'react'
import Confetti from './Confetti'

export default function CelebrationOverlay({ event, onDismiss }) {
  const duration = event.duration ?? 12
  const [timeLeft, setTimeLeft] = useState(duration)

  useEffect(() => {
    const interval = setInterval(() => {
      setTimeLeft(prev => {
        if (prev <= 1) {
          clearInterval(interval)
          onDismiss()
          return 0
        }
        return prev - 1
      })
    }, 1000)

    return () => clearInterval(interval)
  }, [onDismiss])

  const progress = (timeLeft / duration) * 100

  return (
    <div className="absolute inset-0 z-50 flex flex-col items-center justify-center bg-dark animate-fade-in">
      <Confetti />

      {/* Radial glow behind content */}
      <div
        className="absolute inset-0 pointer-events-none"
        style={{
          background:
            'radial-gradient(ellipse 80% 60% at 50% 50%, rgba(245,197,24,0.12) 0%, transparent 70%)',
        }}
      />

      <div className="relative z-10 flex flex-col items-center text-center px-12 animate-scale-in">
        {/* Trophy */}
        <div className="text-[10rem] leading-none mb-4 drop-shadow-[0_0_60px_rgba(245,197,24,0.6)]">
          🏆
        </div>

        {/* Congratulations */}
        <h1 className="font-heading text-gold uppercase tracking-widest text-[clamp(3rem,10vw,8rem)] leading-none mb-4 drop-shadow-[0_0_30px_rgba(245,197,24,0.5)]">
          Congratulations
        </h1>

        {/* Free meal banner */}
        <div className="bg-win/10 border-2 border-win/50 rounded-2xl px-10 py-4 mb-10">
          <p className="font-heading text-win text-[clamp(2rem,6vw,5rem)] tracking-widest uppercase">
            YOUR FOOD IS FREE!
          </p>
        </div>

        {/* Weight stats */}
        <div className="flex gap-16 justify-center font-body">
          <Stat label="Your Guess" value={`${event.guessed_weight}g`} color="text-gold" />
        </div>
      </div>

      {/* Countdown bar */}
      <div className="absolute bottom-8 left-8 right-8">
        <div className="flex justify-between items-center text-white/30 font-body text-sm mb-2">
          <span>Returning to ads in…</span>
          <span className="tabular-nums">{timeLeft}s</span>
        </div>
        <div className="h-1.5 bg-white/10 rounded-full overflow-hidden">
          <div
            className="h-full bg-gold rounded-full transition-all ease-linear"
            style={{ width: `${progress}%`, transitionDuration: '1s' }}
          />
        </div>
      </div>
    </div>
  )
}

function Stat({ label, value, color }) {
  return (
    <div className="text-center">
      <div className="text-white/40 text-sm uppercase tracking-widest mb-1">{label}</div>
      <div className={`font-heading text-[clamp(1.5rem,3vw,2.5rem)] ${color}`}>{value}</div>
    </div>
  )
}
