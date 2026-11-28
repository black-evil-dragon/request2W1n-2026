import { useState } from 'react'
import { usePlayBotDemoMutation } from '@entities/game/api'
import type { BotDemo, DemoPosition } from '@entities/game/model/types'
import { Board } from '@entities/game/ui/Board'

const scenarios = {
    capture: { title: 'Захват территории', description: 'Красные могут замкнуть стену и забрать чёрную точку внутри.' },
    block: { title: 'Блокировка захвата', description: 'У чёрных есть возможность замкнуть стену. Компьютер ищет, где её перекрыть.' },
} as const

export function BotDemoTab() {
    const [position, setPosition] = useState<DemoPosition>('capture')
    const [demo, setDemo] = useState<BotDemo | null>(null)
    const [step, setStep] = useState(0)
    const [request, { isLoading, isError, reset }] = usePlayBotDemoMutation()

    const load = async () => {
        try {
            setDemo(await request(position).unwrap())
            setStep(0)
        } catch {
            setDemo(null)
        }
    }

    const boundary = demo?.turn.move.boundary ?? []
    const lastStep = Math.max(1, boundary.length)
    const isDone = step === lastStep
    const move = demo?.turn.move
    const point = move?.x != null && move.y != null ? { x: move.x, y: move.y } : null
    const features = demo?.turn.features

    return (
        <section className="rounded-xl border border-slate-200 bg-white p-4 sm:p-6">
            <div className="flex flex-wrap items-end justify-between gap-4">
                <div>
                    <h1 className="text-xl font-semibold">Стратегия компьютера</h1>
                    <p className="mt-1 text-sm text-slate-600">Максимальный уровень сравнивает захват, блокировку ответа и развитие своих точек.</p>
                </div>
                <label className="flex flex-col gap-1 text-sm">
                    Позиция
                    <select value={position} disabled={isLoading} className="rounded-md border p-2"
                        onChange={(event) => {
                            setPosition(event.target.value as DemoPosition)
                            setDemo(null)
                            reset()
                        }}>
                        {Object.entries(scenarios).map(([id, scenario]) => <option key={id} value={id}>{scenario.title}</option>)}
                    </select>
                </label>
            </div>
            <p className="mt-3 text-sm text-slate-600">{scenarios[position].description}</p>
            <div className="mt-4 flex flex-wrap gap-2">
                <button onClick={load} disabled={isLoading}
                    className="rounded-md bg-slate-900 px-4 py-2 text-sm text-white disabled:opacity-50">
                    {isLoading ? 'Компьютер выбирает ход…' : demo ? 'Заново рассчитать ход' : 'Рассчитать ход'}
                </button>
                {demo && <>
                    <button onClick={() => setStep((value) => Math.min(value + 1, lastStep))} disabled={isDone || isLoading}
                        className="rounded-md border px-4 py-2 text-sm disabled:opacity-50">Следующий шаг</button>
                    <button onClick={() => setStep(0)} disabled={step === 0 || isLoading}
                        className="rounded-md border px-4 py-2 text-sm disabled:opacity-50">К исходной позиции</button>
                </>}
            </div>
            {isError && <p role="alert" className="mt-4 text-sm text-red-700">Не удалось получить ход. Проверьте, что сервис бота запущен.</p>}
            {demo && <div className="mt-4 grid gap-5 md:grid-cols-[minmax(0,1fr)_16rem]">
                <Board game={isDone ? demo.turn.game : demo.before} disabled draftColor="RED"
                    draftPath={step > 0 && !isDone ? boundary.slice(0, step) : undefined}
                    previewPoint={step > 0 && !isDone ? point ?? undefined : undefined}
                    highlightPoint={step > 0 ? point : null} />
                <aside aria-live="polite" className="rounded-lg bg-slate-50 p-4 text-sm">
                    <h2 className="font-semibold">{isDone ? 'Оценка хода' : 'Ход красных'}</h2>
                    <p className="my-2 text-slate-600">{step === 0 ? 'Исходная позиция' : isDone ? 'Ход выполнен' : 'Компьютер строит стену'}</p>
                    {step > 0 && features && <dl className="grid grid-cols-[1fr_auto] gap-2">
                        <dt>Прирост своей площади</dt><dd>{features.gain}</dd>
                        <dt>Снятая площадь соперника</dt><dd>{features.removed}</dd>
                        <dt>Перекрытый захват</dt><dd>{features.threat}</dd>
                        <dt>Соседние свои точки</dt><dd>{features.friendly}</dd>
                    </dl>}
                </aside>
            </div>}
        </section>
    )
}
