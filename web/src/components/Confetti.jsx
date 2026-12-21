import { useEffect } from 'react'
import confetti from 'canvas-confetti'

const COLORS = ['#F5C518', '#22E87A', '#ffffff', '#FF6B6B', '#4ECDC4', '#FFE66D']

function burst(origin) {
  confetti({
    particleCount: 120,
    spread: 90,
    startVelocity: 45,
    origin,
    colors: COLORS,
    ticks: 200,
  })
}

export default function Confetti() {
  useEffect(() => {
    burst({ x: 0.5, y: 0.3 })

    const timers = [
      setTimeout(() => burst({ x: 0.2, y: 0.5 }), 400),
      setTimeout(() => burst({ x: 0.8, y: 0.5 }), 700),
      setTimeout(() => burst({ x: 0.5, y: 0.6 }), 1200),
    ]

    const interval = setInterval(() => {
      burst({ x: Math.random(), y: Math.random() * 0.5 })
    }, 2500)

    return () => {
      timers.forEach(clearTimeout)
      clearInterval(interval)
      confetti.reset()
    }
  }, [])

  return null
}
