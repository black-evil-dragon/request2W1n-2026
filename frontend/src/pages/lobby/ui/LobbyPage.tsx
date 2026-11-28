import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import {
    useListGamesQuery,
    useCreateGameMutation,
    useJoinGameMutation,
} from '@entities/game/api'
import type { BotDifficulty, Game, GameMode } from '@entities/game/model/types'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { buildPath } from '@shared/config/routes'
import { BotDifficultySelect } from '@entities/game/ui/BotDifficultySelect'
import { BotDemoTab } from './BotDemoTab'

export function LobbyPage() {
    const navigate = useNavigate()
    const [joinGame] = useJoinGameMutation()

    const { user, isAuthenticated } = useCurrentUser()
    const { data: games = [], isLoading, isError, refetch } = useListGamesQuery(undefined, { skip: !isAuthenticated })
    const [createGame, { isLoading: creating }] = useCreateGameMutation()

    const [size, setSize] = useState(10)
    const [mode, setMode] = useState<GameMode>('ONLINE')
    const [difficulty, setDifficulty] = useState<BotDifficulty>('MEDIUM')
    const [view, setView] = useState<'lobby' | 'demo'>('lobby')


    const handleCreate = async () => {
        if (size < 4 || size > 20) {
            toast.error('Размер поля от 4 до 20')
            return
        }
        try {
            const created = await createGame({ size, mode, botDifficulty: mode === 'BOT' ? difficulty : undefined }).unwrap()
            navigate(buildPath.game(created.id))
        } catch {
            toast.error('Не удалось создать игру')
        }
    }

    const handleJoin = async (game: Game) => {
        try {
            await joinGame(game.id).unwrap()
            navigate(buildPath.game(game.id))
        } catch {
            toast.error('Не удалось присоединиться')
            navigate(buildPath.game(game.id))
        }
    }

    const myId = user ? Number(user.id) : null

    return (
        <div className="max-w-4xl flex flex-col gap-6">
            <div className="flex items-end justify-between gap-4">
                <nav aria-label="Разделы игры" className="flex flex-wrap gap-2">
                    <button aria-pressed={view === 'lobby'} onClick={() => setView('lobby')}
                        className="rounded-md border px-3 py-2 text-sm aria-pressed:bg-slate-900 aria-pressed:text-white">Лобби</button>
                    <button aria-pressed={view === 'demo'} onClick={() => setView('demo')}
                        className="rounded-md border px-3 py-2 text-sm aria-pressed:bg-slate-900 aria-pressed:text-white">Стратегия компьютера</button>
                </nav>
                <button hidden={view !== 'lobby'} onClick={() => refetch()} className="text-sm text-slate-500 hover:text-slate-900">
                    Обновить
                </button>
            </div>

            {view === 'demo' ? <BotDemoTab /> : <>
            <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-wrap items-end gap-3">
                <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Размер поля</span>
                    <input
                        type="number"
                        min={4}
                        max={20}
                        value={size}
                        onChange={(e) => setSize(Number(e.target.value))}
                        className="w-24 px-3 py-2 border rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                    />
                </label>

                <label className="flex flex-col gap-1 text-sm">
                    <span className="text-slate-500">Режим</span>
                    <select
                        value={mode}
                        onChange={(e) => setMode(e.target.value as GameMode)}
                        className="px-3 py-2 border rounded-md bg-white focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                    >
                        <option value="ONLINE">Онлайн</option>
                        <option value="LOCAL">Локально (за одним ПК)</option>
                        <option value="BOT">Против компьютера</option>
                    </select>
                </label>

                {mode === 'BOT' && <BotDifficultySelect value={difficulty} onChange={setDifficulty} disabled={creating} />}

                <button
                    onClick={handleCreate}
                    disabled={creating}
                    className="px-4 py-2 text-sm bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50 transition"
                >
                    {creating ? 'Создание...' : 'Создать игру'}
                </button>
            </div>

            <div className="bg-white border border-slate-200 rounded-xl overflow-hidden">
                {isLoading && <div className="p-6 text-sm text-slate-500">Загрузка...</div>}
                {isError && <div className="p-6 text-sm text-red-600">Не удалось загрузить список</div>}
                {!isLoading && !isError && games.length === 0 && (
                    <div className="p-6 text-sm text-slate-500">Активных партий нет</div>
                )}
                {games.length > 0 && (
                    <table className="w-full text-sm">
                        <thead className="bg-slate-50 text-slate-500">
                            <tr>
                                <th className="text-left px-4 py-2 font-medium">ID</th>
                                <th className="text-left px-4 py-2 font-medium">Чёрные</th>
                                <th className="text-left px-4 py-2 font-medium">Красные</th>
                                <th className="text-left px-4 py-2 font-medium">Поле</th>
                                <th className="text-left px-4 py-2 font-medium">Режим</th>
                                <th className="text-left px-4 py-2 font-medium">Статус</th>
                                <th className="px-4 py-2" />
                            </tr>
                        </thead>
                        <tbody>
                            {games.map((g) => {
                                const isMine = g.blackPlayerId === myId || g.redPlayerId === myId
                                const canJoin = g.mode === 'ONLINE' && !isMine
                                const canOpen = isMine || g.mode === 'LOCAL'

                                return (
                                    <tr key={g.id} className="border-t border-slate-100">
                                        <td className="px-4 py-2 text-slate-400">#{g.id}</td>
                                        <td className="px-4 py-2">{g.blackPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-2">{g.redPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-2 text-slate-500">
                                            {g.size}×{g.size}
                                        </td>
                                        <td className="px-4 py-2 text-slate-500">{g.mode}</td>
                                        <td className="px-4 py-2">
                                            <span
                                                className={
                                                    g.status === 'WAITING'
                                                        ? 'px-2 py-0.5 rounded text-xs bg-amber-100 text-amber-700'
                                                        : g.status === 'IN_PROGRESS'
                                                            ? 'px-2 py-0.5 rounded text-xs bg-blue-100 text-blue-700'
                                                            : 'px-2 py-0.5 rounded text-xs bg-slate-100 text-slate-600'
                                                }
                                            >
                                                {g.status}
                                            </span>
                                        </td>
                                        <td className="px-4 py-2 text-right">
                                            {canJoin && (
                                                <button
                                                    onClick={() => handleJoin(g)}
                                                    className="text-sm text-blue-600 hover:underline"
                                                >
                                                    Присоединиться
                                                </button>
                                            )}
                                            {!canJoin && canOpen && (
                                                <button
                                                    onClick={() => navigate(buildPath.game(g.id))}
                                                    className="text-sm text-slate-600 hover:underline"
                                                >
                                                    Открыть
                                                </button>
                                            )}
                                        </td>
                                    </tr>
                                )
                            })}
                        </tbody>
                    </table>
                )}
            </div>
            </>}
        </div>
    )
}