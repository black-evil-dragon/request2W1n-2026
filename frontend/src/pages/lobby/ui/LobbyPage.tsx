import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import {
    useListGamesQuery,
    useCreateGameMutation,
    useJoinGameMutation,
} from '@entities/game/api'
import type { Game, GameMode } from '@entities/game/model/types'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { buildPath } from '@shared/config/routes'

export function LobbyPage() {
    const navigate = useNavigate()
    const { user, isAuthenticated } = useCurrentUser()

    const [joinGame] = useJoinGameMutation()
    const [createGame, { isLoading: creating }] = useCreateGameMutation()

    // Состояние для создания игры
    const [size, setSize] = useState(10)
    const [mode, setMode] = useState<GameMode>('ONLINE')

    // Состояние для фильтров списка
    const [filterStatus, setFilterStatus] = useState<string>('')
    const [filterMode, setFilterMode] = useState<string>('')
    const [filterMine, setFilterMine] = useState<boolean>(false)

    const { data: games = [], isLoading, isError, refetch } = useListGamesQuery(
        {
            status: (filterStatus as any) || undefined,
            mode: (filterMode as any) || undefined,
            mine: filterMine || undefined,
        },
        { skip: !isAuthenticated }
    )

    const handleCreate = async () => {
        if (size < 4 || size > 20) {
            toast.error('Размер поля от 4 до 20')
            return
        }
        try {
            const created = await createGame({ size, mode }).unwrap()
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
        }
    }

    const myId = user ? Number(user.id) : null

    return (
        <div className="max-w-5xl flex flex-col gap-6">
            <div className="flex items-end justify-between gap-4">
                <h1 className="text-2xl font-semibold">Лобби</h1>
                <button onClick={() => refetch()} className="text-sm text-slate-500 hover:text-slate-900">
                    Обновить
                </button>
            </div>

            {/* Панель создания игры */}
            <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-wrap items-end gap-3 shadow-sm">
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
                    </select>
                </label>

                <button
                    onClick={handleCreate}
                    disabled={creating}
                    className="px-4 py-2 text-sm bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50 transition"
                >
                    {creating ? 'Создание...' : 'Создать игру'}
                </button>
            </div>

            {/* Панель фильтров */}
            <div className="flex flex-wrap items-center gap-3">
                <select
                    value={filterStatus}
                    onChange={(e) => setFilterStatus(e.target.value)}
                    className="px-3 py-1.5 text-sm border rounded-md bg-white"
                >
                    <option value="">Любой статус</option>
                    <option value="WAITING">Ожидание (WAITING)</option>
                    <option value="IN_PROGRESS">В процессе (IN_PROGRESS)</option>
                    <option value="FINISHED">Завершены (FINISHED)</option>
                </select>

                <select
                    value={filterMode}
                    onChange={(e) => setFilterMode(e.target.value)}
                    className="px-3 py-1.5 text-sm border rounded-md bg-white"
                >
                    <option value="">Любой режим</option>
                    <option value="ONLINE">Онлайн</option>
                    <option value="LOCAL">Локально</option>
                </select>

                <label className="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                    <input
                        type="checkbox"
                        checked={filterMine}
                        onChange={(e) => setFilterMine(e.target.checked)}
                        className="rounded border-slate-300 text-slate-900 focus:ring-slate-900"
                    />
                    Только мои игры
                </label>
            </div>

            {/* Таблица игр */}
            <div className="bg-white border border-slate-200 rounded-xl overflow-hidden shadow-sm">
                {isLoading && <div className="p-6 text-sm text-slate-500">Загрузка...</div>}
                {isError && <div className="p-6 text-sm text-red-600">Не удалось загрузить список</div>}
                {!isLoading && !isError && games.length === 0 && (
                    <div className="p-6 text-sm text-slate-500">Игр не найдено</div>
                )}
                {games.length > 0 && (
                    <table className="w-full text-sm text-left">
                        <thead className="bg-slate-50 text-slate-500 border-b border-slate-200">
                            <tr>
                                <th className="px-4 py-3 font-medium">ID</th>
                                <th className="px-4 py-3 font-medium">Чёрные</th>
                                <th className="px-4 py-3 font-medium">Красные</th>
                                <th className="px-4 py-3 font-medium">Поле</th>
                                <th className="px-4 py-3 font-medium">Режим</th>
                                <th className="px-4 py-3 font-medium">Статус</th>
                                <th className="px-4 py-3" />
                            </tr>
                        </thead>
                        <tbody>
                            {games.map((g) => {
                                const isMine = g.blackPlayerId === myId || g.redPlayerId === myId
                                // Присоединиться можно только к ONLINE игре в статусе WAITING
                                const canJoin = g.mode === 'ONLINE' && g.status === 'WAITING' && !isMine
                                const canOpen = isMine || g.status !== 'WAITING'

                                return (
                                    <tr key={g.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/50">
                                        <td className="px-4 py-3 text-slate-400">#{g.id}</td>
                                        <td className="px-4 py-3">{g.blackPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-3">{g.redPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-3 text-slate-500">
                                            {g.size}×{g.size}
                                        </td>
                                        <td className="px-4 py-3 text-slate-500">{g.mode}</td>
                                        <td className="px-4 py-3">
                                            <span
                                                className={
                                                    g.status === 'WAITING'
                                                        ? 'px-2 py-1 rounded text-xs font-medium bg-amber-100 text-amber-700'
                                                        : g.status === 'IN_PROGRESS'
                                                            ? 'px-2 py-1 rounded text-xs font-medium bg-blue-100 text-blue-700'
                                                            : 'px-2 py-1 rounded text-xs font-medium bg-slate-100 text-slate-600'
                                                }
                                            >
                                                {g.status}
                                            </span>
                                        </td>
                                        <td className="px-4 py-3 text-right">
                                            {canJoin && (
                                                <button
                                                    onClick={() => handleJoin(g)}
                                                    className="text-sm font-medium text-blue-600 hover:underline"
                                                >
                                                    Присоединиться
                                                </button>
                                            )}
                                            {!canJoin && canOpen && (
                                                <button
                                                    onClick={() => navigate(buildPath.game(g.id))}
                                                    className="text-sm font-medium text-slate-600 hover:underline"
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
        </div>
    )
}