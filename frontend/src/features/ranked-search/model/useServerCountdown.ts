import { useEffect, useState } from 'react'

export function useServerCountdown(serverNow: string | undefined) {
    const [tick, setTick] = useState({ source: serverNow, elapsed: 0 })
    useEffect(() => {
        const start = Date.now()
        const timer = window.setInterval(() => setTick({ source: serverNow, elapsed: Date.now() - start }), 250)
        return () => window.clearInterval(timer)
    }, [serverNow])
    const elapsed = tick.source === serverNow ? tick.elapsed : 0
    const now = serverNow ? Date.parse(serverNow) + elapsed : 0
    return (until: string | null) => until ? Math.max(0, Math.ceil((Date.parse(until) - now) / 1000)) : 0
}
