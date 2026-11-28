import { useEffect, useState } from 'react'
import type { Game } from '@entities/game/model/types'

export function useTurnClock({ turnDeadline, serverTime }: Game) {
    const [seconds, setSeconds] = useState<number | null>(null)

    useEffect(() => {
        if (!turnDeadline || !serverTime) {
            setSeconds(null)
            return
        }
        const localDeadline = Date.now() + Date.parse(turnDeadline) - Date.parse(serverTime)
        const update = () => setSeconds(Math.max(0, Math.ceil((localDeadline - Date.now()) / 1000)))
        update()
        const timer = window.setInterval(update, 125)
        return () => window.clearInterval(timer)
    }, [turnDeadline, serverTime])

    return turnDeadline ? seconds : null
}
