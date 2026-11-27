import { useEffect, useRef } from 'react'
import { useRankedSearchContext } from '../model/RankedSearchContext'
import { useServerCountdown } from '../model/useServerCountdown'

export function RankedMatchDialog() {
    const { state, run, pending, error } = useRankedSearchContext()
    const dialog = useRef<HTMLDialogElement>(null)
    const seconds = useServerCountdown(state?.serverNow)
    useEffect(() => {
        if (state?.status === 'FOUND' && !dialog.current?.open) dialog.current?.showModal()
        else if (state?.status !== 'FOUND') dialog.current?.close()
    }, [state?.status])

    return (
        <dialog ref={dialog} onCancel={(event) => event.preventDefault()} aria-labelledby="match-found-title" className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-xl backdrop:bg-slate-900/40">
            {state?.status === 'FOUND' && <div className="flex flex-col gap-4">
                <h2 id="match-found-title" className="text-xl font-semibold">Соперник найден</h2>
                <p className="text-sm text-slate-600">Игрок #{state.opponentId}</p>
                <p className="text-sm tabular-nums" role="timer">На подтверждение: {seconds(state.deadline)} сек.</p>
                <p className="text-sm text-slate-500">{state.opponentAccepted ? 'Соперник готов к игре.' : 'Ожидаем подтверждения соперника.'}</p>
                {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
                <button type="button" disabled={pending || state.accepted || seconds(state.deadline) === 0}
                    className="px-4 py-2 rounded-md text-sm font-medium bg-slate-900 text-white hover:bg-slate-800 disabled:opacity-50 disabled:cursor-not-allowed transition"
                    onClick={() => state.matchId && void run({ action: 'respond', matchId: state.matchId, accept: true })}>
                    {state.accepted ? 'Вы приняли матч' : 'Принять игру'}
                </button>
                <button type="button" disabled={pending || seconds(state.deadline) === 0} className="py-2 text-sm text-red-600 disabled:opacity-50"
                    onClick={() => state.matchId && void run({ action: 'respond', matchId: state.matchId, accept: false })}>Отклонить</button>
                <p className="text-xs text-slate-500">Отказ или отсутствие ответа блокирует поиск на 30 секунд. Соперник вернётся в начало очереди.</p>
            </div>}
        </dialog>
    )
}
