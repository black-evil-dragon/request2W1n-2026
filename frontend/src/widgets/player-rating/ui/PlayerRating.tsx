import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useGetRatingQuery, useGetRatedHistoryQuery } from '@entities/rating'
import { apiErrorMessage } from '@shared/lib/apiErrorMessage'
import { ROUTES } from '@shared/config/routes'

const outcomes = {
    WIN: { label: 'ПОБЕДА', color: 'text-emerald-700' },
    LOSS: { label: 'ПОРАЖЕНИЕ', color: 'text-red-600' },
    ABANDONED: { label: 'ПОКИНУТА', color: 'text-orange-600' },
    DRAW: { label: 'НИЧЬЯ', color: 'text-slate-600' },
}

export function PlayerRating() {
    const [page, setPage] = useState(0)
    const rating = useGetRatingQuery(undefined, { pollingInterval: 10000 })
    const history = useGetRatedHistoryQuery(page, { skip: !rating.data, pollingInterval: 10000 })

    return (
        <section className="bg-white border border-slate-200 rounded-xl p-5 flex flex-col gap-4" aria-labelledby="rating-title">
            <div className="flex items-center justify-between gap-4">
                <h2 id="rating-title" className="text-lg font-semibold">Рейтинг</h2>
                <Link to={ROUTES.RANKED} className="text-sm text-emerald-700 hover:underline">Рейтинговая игра</Link>
            </div>
            {rating.isLoading && <p className="text-sm text-slate-500">Загрузка рейтинга…</p>}
            {rating.error && <p role="status" className="text-sm text-slate-500">{apiErrorMessage(rating.error, 'Не удалось загрузить рейтинг.')}</p>}
            {rating.data && <>
                <div>
                    <p className="text-2xl font-semibold tabular-nums">{rating.data.calibrating ? 'На калибровке' : rating.data.rating}</p>
                    <p className="mt-1 text-sm text-slate-500">{rating.data.calibrating
                        ? `Завершено ${rating.data.played} из ${rating.data.required} рейтинговых игр`
                        : `Рейтинговых игр: ${rating.data.played}`}</p>
                </div>
                <p className="text-xs text-slate-500">Обычные партии и игры с компьютером не меняют рейтинг.</p>
                <h3 className="text-sm font-medium">Рейтинговые матчи</h3>
                {history.error && <p role="alert" className="text-sm text-red-600">Не удалось загрузить историю.</p>}
                {history.data?.length === 0 && <p className="text-sm text-slate-500">На этой странице пока нет матчей.</p>}
                <ul className="divide-y divide-slate-100" aria-label="История рейтинговых матчей">
                    {history.data?.map((match) => <li key={match.matchId} className="py-3 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
                        <span className="font-mono text-xs text-slate-500" title={match.matchId}>#{match.matchId.slice(0, 8)}</span>
                        <span className={`font-medium ${outcomes[match.result].color}`}>{outcomes[match.result].label}</span>
                        <span className="text-slate-600">Площадь: {match.area}</span>
                        {match.ratingDelta !== null && <span className={`ml-auto font-medium tabular-nums ${match.ratingDelta >= 0 ? 'text-emerald-700' : 'text-red-600'}`}>
                            {match.ratingDelta > 0 ? '+' : ''}{match.ratingDelta}
                        </span>}
                    </li>)}
                </ul>
                {(page > 0 || history.data?.length === 20) && <div className="flex items-center justify-between text-sm">
                    <button type="button" disabled={page === 0 || history.isFetching} onClick={() => setPage(page - 1)} className="disabled:opacity-40">Назад</button>
                    <span>Страница {page + 1}</span>
                    <button type="button" disabled={history.data?.length !== 20 || history.isFetching} onClick={() => setPage(page + 1)} className="disabled:opacity-40">Далее</button>
                </div>}
            </>}
        </section>
    )
}
