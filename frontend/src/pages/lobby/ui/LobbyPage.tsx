import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'

import { GameFilters } from '@widgets/game-filters'
import { CreateGameSettings } from '@features/create-game'

import type { Game, GameMode, GameStatus } from '@entities/game'
import {
    gameModeLabels,
    gameStatusLabels,
    useJoinGameMutation,
    useListGamesQuery
} from '@entities/game'
import { useCurrentUser } from '@entities/user'

import type { ID } from '@shared/api'
import { buildPath } from '@shared/config/routes'
import { BotDemoTab } from './BotDemoTab'



export function LobbyPage() {
    const navigate = useNavigate()
    const { user, isAuthenticated } = useCurrentUser()

    const [joinGame] = useJoinGameMutation()
    const [view, setView] = useState<'lobby' | 'demo'>('lobby')

    const [filters, setFilters] = useState<{
        status: GameStatus | ''
        mode: GameMode | ''
        mine: boolean
    }>({
        status: '',
        mode: '',
        mine: false,
    })

    const { data: games = [], isLoading, isError, refetch } = useListGamesQuery(
        {
            status: filters.status || undefined,
            mode: filters.mode || undefined,
            mine: filters.mine || undefined,
        },
        { skip: !isAuthenticated || view !== 'lobby' }
    )

    const handleCreate = async (id: ID) => {
        navigate(buildPath.game(id))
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
            {/* Панель создания игры */}
            <CreateGameSettings onSuccess={handleCreate}/>

            {/* Панель фильтров */}
            <GameFilters
                status={filters.status}
                mode={filters.mode}
                mine={filters.mine}
                onChange={setFilters}
            />

            {/* Таблица игр */}
            <div className="bg-white border border-slate-200 rounded-xl overflow-x-auto shadow-sm">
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
                                <th className="min-w-36 whitespace-nowrap px-4 py-3 font-medium">Статус</th>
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
                                        <td className="px-4 py-3">{g.mode === 'DEMO' ? 'Компьютер' : g.blackPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-3">{g.mode === 'BOT' || g.mode === 'DEMO' ? 'Компьютер' : g.redPlayerEmail ?? '—'}</td>
                                        <td className="px-4 py-3 text-slate-500">
                                            {g.size}×{g.size}
                                        </td>
                                        <td className="px-4 py-3 text-slate-500">{gameModeLabels[g.mode]}</td>
                                        <td className="whitespace-nowrap px-4 py-3">
                                            <span
                                                className={
                                                    g.status === 'WAITING'
                                                        ? 'px-2 py-1 rounded text-xs font-medium bg-amber-100 text-amber-700'
                                                        : g.status === 'IN_PROGRESS'
                                                            ? 'px-2 py-1 rounded text-xs font-medium bg-blue-100 text-blue-700'
                                                            : 'px-2 py-1 rounded text-xs font-medium bg-slate-100 text-slate-600'
                                                }
                                            >
                                                {gameStatusLabels[g.status]}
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
            </>}
        </div>
    )
}
