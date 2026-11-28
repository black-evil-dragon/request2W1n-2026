import { useEffect, useState, type FormEvent } from 'react'
import { useGameReplayQuery } from '@entities/game/api'
import type { Game, ReplayFrame } from '@entities/game/model/types'

const PAGE_SIZE = 100
const STEP_MS = 200
const buttonStyle = 'rounded-md border px-3 py-2 text-sm hover:bg-slate-50 disabled:opacity-50'

export function useGameReplay(game: Game) {
    const [step, setStep] = useState<number | null>(null)
    const [playing, setPlaying] = useState(false)
    const [previousFrame, setPreviousFrame] = useState<ReplayFrame>()
    const after = Math.floor(Math.max(0, (step ?? 0) - 1) / PAGE_SIZE) * PAGE_SIZE
    const query = useGameReplayQuery({ id: game.id, after }, { skip: step === null })
    const frame = query.currentData?.frames.find(item => item.number === step)
    const total = query.currentData?.totalTurns ?? game.turnNumber
    const ready = step === 0 ? Boolean(query.currentData) : Boolean(frame)

    useEffect(() => {
        if (frame) setPreviousFrame(frame)
    }, [frame])

    useEffect(() => {
        if (!playing || step === null || step >= total || !ready) return
        const timer = window.setTimeout(() => {
            setStep(step + 1)
            if (step + 1 === total) setPlaying(false)
        }, STEP_MS)
        return () => window.clearTimeout(timer)
    }, [playing, step, total, ready])

    const display = step === null || step === 0 ? undefined : frame ?? previousFrame
    const board = step === null ? game : {
        ...game,
        points: display?.board.points ?? [],
        walls: display?.board.walls ?? [],
        currentTurn: display?.nextTurn ?? query.currentData?.frames[0]?.actor ?? game.currentTurn,
        blackScore: display?.blackScore ?? 0,
        redScore: display?.redScore ?? 0,
    }

    const start = () => {
        if (step === null || step === total) setStep(0)
        setPlaying(true)
    }
    const jump = (target: number | null) => {
        setPlaying(false)
        setStep(target)
    }

    return { board, step, playing, frame, total, start, jump, pause: () => setPlaying(false),
        isError: query.isError, refetch: query.refetch, loading: step !== null && !ready }
}

const areaFormat = new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 2 })

export function GameReplayControls({ replay }: { replay: ReturnType<typeof useGameReplay> }) {
    const [target, setTarget] = useState('')
    const { step, total, frame, playing } = replay
    const jump = (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault()
        const number = Number(target)
        if (target !== '' && Number.isInteger(number) && number >= 0 && number <= total) replay.jump(number)
    }
    const actor = frame?.actor === 'RED' ? 'Красные' : 'Чёрные'

    return <section aria-labelledby="game-replay-title" className="flex flex-col gap-3 rounded-xl border border-slate-200 bg-white p-4">
        <h2 id="game-replay-title" className="font-semibold">Повтор партии</h2>
        <button type="button" className={buttonStyle} onClick={playing ? replay.pause : replay.start}>
            {playing ? 'Пауза' : step === null || step === total ? 'Воспроизвести партию' : 'Продолжить'}
        </button>
        <form onSubmit={jump} className="flex flex-wrap items-end gap-2">
            <label className="flex min-w-20 flex-1 flex-col gap-1 text-sm">
                Номер хода
                <input type="number" min={0} max={total} required value={target}
                    onChange={event => setTarget(event.target.value)}
                    className="w-full rounded-md border px-2 py-2" />
            </label>
            <button className={buttonStyle}>Перейти</button>
        </form>
        {step !== null && <div className="flex flex-wrap gap-2">
            <button type="button" aria-label="Предыдущий ход" className={buttonStyle} disabled={step === 0}
                onClick={() => replay.jump(step - 1)}>←</button>
            <button type="button" aria-label="Следующий ход" className={buttonStyle} disabled={step === total}
                onClick={() => replay.jump(step + 1)}>→</button>
            <button type="button" className={buttonStyle} onClick={() => replay.jump(null)}>Финальное поле</button>
        </div>}
        {replay.isError ? <div role="alert" className="text-sm text-red-700">
            Не удалось загрузить ход. <button type="button" onClick={replay.refetch} className="underline">Повторить</button>
        </div> : <div className="min-h-10 text-sm text-slate-600" aria-live={playing ? 'off' : 'polite'}>
            {step === null ? 'Финальное поле' : replay.loading ? `Загрузка хода ${step}…`
                : step === 0 ? 'Начальная позиция'
                    : frame && <><p>Ход {frame.number} из {total}</p>
                        <p>{frame.wallArea != null ? `${actor} построили стену площадью ${areaFormat.format(frame.wallArea)}`
                                : `${actor} поставили точку`}</p></>}
        </div>}
    </section>
}
