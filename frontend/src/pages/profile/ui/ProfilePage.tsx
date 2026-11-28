import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useGameHistoryQuery, type GameHistoryEntry } from '@entities/game'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { buildPath } from '@shared/config/routes'

const dateFormat = new Intl.DateTimeFormat('ru-RU', { dateStyle: 'short', timeStyle: 'short' })

function opponent(game: GameHistoryEntry, userId: number) {
    switch (game.mode) {
        case 'DEMO': return 'Два бота'
        case 'BOT': return 'Компьютер'
        case 'LOCAL': return 'За одним ПК'
        case 'ONLINE': return (game.blackPlayerId === userId ? game.redPlayerEmail : game.blackPlayerEmail)
            ?? (game.status === 'WAITING' ? 'Ещё не присоединился' : '—')
    }
}

function result(game: GameHistoryEntry, userId: number) {
    const color = game.blackPlayerId === userId ? 'BLACK' : 'RED'
    if (game.status === 'WAITING') return { text: 'Ожидание', style: 'text-slate-600' }
    if (game.status === 'IN_PROGRESS') return { text: 'В игре', style: 'text-slate-600' }
    if (game.mode === 'DEMO') return { text: 'Демонстрация', style: 'text-slate-600' }
    if (game.leftBy === color) return { text: 'Покинута', style: 'text-orange-700' }
    if (game.winner === 'DRAW') return { text: 'Ничья', style: 'text-slate-600' }
    if (!game.winner) return { text: 'Отменена', style: 'text-slate-600' }
    return game.winner === color
        ? { text: 'Победа', style: 'text-green-700' }
        : { text: 'Поражение', style: 'text-red-700' }
}

export function ProfilePage() {
    const { user } = useCurrentUser()
    const [page, setPage] = useState(0)
    const { currentData: history, isFetching, isError } = useGameHistoryQuery(page, {
        skip: !user,
        refetchOnMountOrArgChange: true,
    })
    if (!user) return null

    return (
        <div className="max-w-5xl flex flex-col gap-4">
            <h1 className="text-2xl font-semibold">Профиль</h1>

            <div className="bg-white border border-slate-200 rounded-xl p-5 flex flex-col gap-3">
                {/* <Row
                    label="Роль"
                    value={
                        <span className="px-2 py-0.5 rounded-md text-xs font-medium bg-slate-900 text-white">
                            {user.role}
                        </span>
                    }
                /> */}
                <Row label="ID" value={user.id} />
                <Row label="Email" value={user.email} />
                <Row label="Рейтинг" value={history?.rating ?? (isFetching ? 'Загрузка…' : '—')} />
            </div>
            <section className="rounded-xl border border-slate-200 bg-white p-5">
                <h2 className="mb-3 text-lg font-semibold">Мои партии</h2>
                {isError && <p role="alert" className="text-sm text-red-700">Не удалось загрузить партии.</p>}
                {!history && isFetching && <p className="text-sm text-slate-600">Загрузка партий…</p>}
                {history?.games.length === 0 && <p className="text-sm text-slate-600">Партий пока нет.</p>}
                {history && history.games.length > 0 && <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                        <thead className="border-b text-slate-600">
                            <tr>
                                <th className="py-2 pr-3">ID</th>
                                <th className="pr-3">Дата и время</th>
                                <th className="pr-3">Соперник</th>
                                <th className="pr-3">Результат</th>
                                <th className="pr-3">Поле</th>
                                <th className="sr-only">Действие</th>
                            </tr>
                        </thead>
                        <tbody>
                            {history.games.map(game => {
                                const outcome = result(game, Number(user.id))
                                return <tr key={game.id} className="border-b border-slate-100 last:border-0">
                                    <td className="py-3 pr-3">#{game.id}</td>
                                    <td className="whitespace-nowrap pr-3">
                                        {game.createdAt
                                            ? <time dateTime={game.createdAt}>{dateFormat.format(new Date(game.createdAt))}</time>
                                            : '—'}
                                    </td>
                                    <td className="break-all pr-3">{opponent(game, Number(user.id))}</td>
                                    <td className="whitespace-nowrap pr-3 font-medium">
                                        <span className={outcome.style}>{outcome.text}</span>
                                        {game.ratingDelta != null && <RatingDelta game={game} userId={Number(user.id)}
                                            delta={game.ratingDelta} />}
                                    </td>
                                    <td className="pr-3">{game.size}×{game.size}</td>
                                    <td className="text-right">
                                        <Link to={buildPath.game(game.id)} aria-label={`Открыть партию ${game.id}`}
                                            className="text-blue-700 hover:underline">Открыть</Link>
                                    </td>
                                </tr>
                            })}
                        </tbody>
                    </table>
                </div>}
                {(page > 0 || history?.hasNext) && <nav aria-label="Страницы истории" className="mt-3 flex items-center gap-3 text-sm">
                    <button type="button" onClick={() => setPage(value => value - 1)}
                        disabled={page === 0 || isFetching} className="rounded-md border px-3 py-1 disabled:opacity-50">Назад</button>
                    <span>Страница {page + 1}</span>
                    <button type="button" onClick={() => setPage(value => value + 1)}
                        disabled={!history?.hasNext || isFetching} className="rounded-md border px-3 py-1 disabled:opacity-50">Далее</button>
                </nav>}
            </section>
        </div>
    )
}

function RatingDelta({ game, userId, delta }: { game: GameHistoryEntry; userId: number; delta: number }) {
    const color = game.blackPlayerId === userId ? 'BLACK' : 'RED'
    const style = delta > 0 || (delta === 0 && game.winner === color) ? 'text-green-700'
        : delta < 0 || (delta === 0 && game.winner != null && game.winner !== 'DRAW') ? 'text-red-700'
        : 'text-slate-600'
    const value = delta > 0 ? `+${delta}` : delta
    return <span className={`ml-2 tabular-nums ${style}`} aria-label={`Изменение рейтинга ${value}`}>
        {value}
    </span>
}

function Row({ label, value }: { label: string; value: React.ReactNode }) {
    return (
        <div className="flex items-center justify-between text-sm border-b border-slate-100 pb-2 last:border-0 last:pb-0">
            <span className="text-slate-500">{label}</span>
            <span className="font-medium">{value}</span>
        </div>
    )
}
