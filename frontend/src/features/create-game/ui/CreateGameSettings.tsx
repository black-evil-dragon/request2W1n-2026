import { useRef, useState, type FormEvent } from "react";
import { toast } from "sonner";

import { BotDifficultySelect, useCreateGameMutation, type BotDifficulty, type FirstPlayer, type GameMode, type TurnTime } from "@entities/game";
import type { ID } from "@shared/api";

interface CreateGameSettingsProps {
    onSuccess?: (id: ID) => void
}

export const CreateGameSettings = ({ onSuccess }: CreateGameSettingsProps) => {
    const [createGame, { isLoading: creating }] = useCreateGameMutation()

    const [size, setSize] = useState(10)
    const [mode, setMode] = useState<GameMode>('LOCAL')
    const [difficulty, setDifficulty] = useState<BotDifficulty>('MEDIUM')
    const [blackDifficulty, setBlackDifficulty] = useState<BotDifficulty>('MEDIUM')
    const [redDifficulty, setRedDifficulty] = useState<BotDifficulty>('MAX')
    const [turnTime, setTurnTime] = useState<TurnTime>('UNLIMITED')
    const [bonusPointsCount, setBonusPointsCount] = useState<number | ''>(0)
    const [firstPlayer, setFirstPlayer] = useState<FirstPlayer>('RANDOM')
    const dialog = useRef<HTMLDialogElement>(null)

    const handleCreate = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault()
        if (size < 4 || size > 20) {
            toast.error('Размер поля от 4 до 20')
            return
        }
        try {
            const created = await createGame({
                size, mode, turnTime: mode === 'DEMO' ? undefined : turnTime, bonusPointsCount: bonusPointsCount || 0,
                firstPlayer: mode === 'ONLINE' ? undefined : firstPlayer,
                botDifficulty: mode === 'BOT' ? difficulty : mode === 'DEMO' ? redDifficulty : undefined,
                blackBotDifficulty: mode === 'DEMO' ? blackDifficulty : undefined,
            }).unwrap()

            dialog.current?.close()
            onSuccess?.(created.id)
        } catch {
            toast.error('Не удалось создать игру')
        }
    }


    return (<>
        <div>
            <button type="button" onClick={() => dialog.current?.showModal()}
                className="rounded-md bg-slate-900 px-4 py-2 text-sm text-white hover:bg-slate-800">
                Создать комнату
            </button>
        </div>
        <dialog ref={dialog} aria-labelledby="create-game-title"
            onCancel={event => { if (creating) event.preventDefault() }}
            className="fixed inset-0 m-auto max-h-[calc(100dvh_-_2rem)] w-[calc(100%_-_2rem)] max-w-md overflow-y-auto rounded-xl border border-slate-200 bg-white p-6 shadow-xl backdrop:bg-slate-950/40">
            <form onSubmit={handleCreate} className="flex flex-col gap-4">
                <h2 id="create-game-title" className="text-lg font-semibold">Новая комната</h2>
                <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Размер поля</span>
                    <input
                        type="number"
                        min={4}
                        max={20}
                        required
                        autoFocus
                        value={size}
                        onChange={(e) => setSize(Number(e.target.value))}
                        className="w-24 px-3 py-2 border rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                    />
                </label>

                {mode !== 'DEMO' && <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Время на ход</span>
                    <select value={turnTime} onChange={e => setTurnTime(e.target.value as TurnTime)}
                        className="rounded-md border bg-white px-3 py-2">
                        <option value="FAST">Быстрая игра · 10 сек</option>
                        <option value="STANDARD">Обычная игра · 30 сек</option>
                        <option value="LONG">Долгая игра · 60 сек</option>
                        <option value="UNLIMITED">Без времени</option>
                    </select>
                </label>}

                <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Режим</span>
                    <select
                        value={mode}
                        onChange={(e) => {
                            const next = e.target.value as GameMode
                            setMode(next)
                            setFirstPlayer(next === 'BOT' ? 'BLACK' : 'RANDOM')
                        }}
                        className="px-3 py-2 border rounded-md bg-white focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                    >
                        <option value="ONLINE">Онлайн</option>
                        <option value="LOCAL">Локально (за одним ПК)</option>
                        <option value="BOT">Против компьютера</option>
                        <option value="DEMO">Бот против бота</option>
                    </select>
                </label>

                <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Количество кладов</span>
                    <input type="number" required min={0} max={10} step={1} value={bonusPointsCount}
                        onChange={event => setBonusPointsCount(event.target.value === '' ? '' : event.target.valueAsNumber)}
                        className="w-24 rounded-md border px-3 py-2" />
                    <span className="text-xs text-slate-600">Клетка с кладом даёт 5 очков, её половина — 2.</span>
                </label>

                {mode !== 'ONLINE' && <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Кто ходит первым</span>
                    <select value={firstPlayer} onChange={event => setFirstPlayer(event.target.value as FirstPlayer)}
                        className="rounded-md border bg-white px-3 py-2">
                        <option value="RANDOM">Случайно</option>
                        <option value="BLACK">Чёрные</option>
                        <option value="RED">Красные</option>
                    </select>
                </label>}

                {mode === 'BOT' && (
                    <BotDifficultySelect value={difficulty} onChange={setDifficulty} disabled={creating} />
                )}
                {mode === 'DEMO' && <div className="grid grid-cols-2 gap-3">
                    <BotDifficultySelect value={blackDifficulty} onChange={setBlackDifficulty}
                        disabled={creating} label="Стратегия чёрных" />
                    <BotDifficultySelect value={redDifficulty} onChange={setRedDifficulty}
                        disabled={creating} label="Стратегия красных" />
                </div>}

                <div className="flex justify-end gap-2">
                    <button type="button" disabled={creating} onClick={() => dialog.current?.close()}
                        className="rounded-md border px-4 py-2 text-sm disabled:opacity-50">
                        Отмена
                    </button>
                    <button
                        type="submit"
                        disabled={creating}
                        className="px-4 py-2 text-sm bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50 transition"
                    >
                        {creating ? 'Создание...' : 'Создать игру'}
                    </button>
                </div>
            </form>
        </dialog>
    </>);
};
