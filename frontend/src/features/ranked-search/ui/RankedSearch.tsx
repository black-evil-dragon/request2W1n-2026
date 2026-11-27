import { useEffect, useRef } from 'react'
import { useRankedSearchContext } from '../model/RankedSearchContext'
import { useServerCountdown } from '../model/useServerCountdown'
import type { RankedRoom } from '../model/types'

interface Props { onMatchReady?: (room: RankedRoom) => void }

export function RankedSearch({ onMatchReady }: Props) {
    const { state, run, pending, error } = useRankedSearchContext()
    const notified = useRef<string | null>(null)
    const seconds = useServerCountdown(state?.serverNow)
    useEffect(() => {
        if (state?.status === 'ACTIVE' && state.roomId && state.matchId && state.matchId !== notified.current && onMatchReady) {
            notified.current = state.matchId
            onMatchReady({ matchId: state.matchId, roomId: state.roomId })
        }
    }, [state, onMatchReady])

    return (
        <section className="bg-white border border-slate-200 rounded-xl p-5 flex flex-col gap-4">
            <h2 className="text-lg font-semibold">Рейтинговая игра</h2>
            <p className="text-sm text-slate-500">Поле 10 × 10 · По 5 минут каждому игроку</p>
            {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
            {state?.notice && <p role="status" className="text-sm text-slate-600">{state.notice}</p>}
            {state && !state.available && <p className="text-sm text-slate-500">Рейтинговые игры пока недоступны.</p>}
            {(!state || state.status === 'IDLE') && <button type="button" disabled={!state?.available || pending}
                className="px-4 py-2 rounded-md text-sm font-medium bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 disabled:cursor-not-allowed transition"
                onClick={() => void run({ action: 'search' })}>{pending ? 'Запускаем поиск…' : 'Найти соперника'}</button>}
            {state?.status === 'SEARCHING' && <div className="flex flex-col gap-3" role="status">
                <div className="flex items-center gap-3"><span aria-hidden="true" className="size-5 rounded-full border-2 border-slate-200 border-t-emerald-600 motion-safe:animate-spin" />Ищем соперника…</div>
                <p className="text-sm text-slate-500">Место в очереди: {state.position}</p>
                <button type="button" disabled={pending} onClick={() => void run({ action: 'cancel' })} className="text-sm text-slate-600 underline disabled:opacity-50">Отменить поиск</button>
            </div>}
            {state?.status === 'COOLDOWN' && <p role="status" className="text-sm text-orange-700">Повторный поиск через {seconds(state.blockedUntil)} сек.</p>}
            {state?.status === 'ACTIVE' && <p role="status" className="text-sm text-emerald-700">Матч принят обоими игроками. Комната: <span className="font-mono break-all">{state.roomId}</span></p>}
        </section>
    )
}
