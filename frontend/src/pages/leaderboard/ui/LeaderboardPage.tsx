import { useGetLeaderboardQuery } from '@entities/leaderboard/api'

export function LeaderboardPage() {
    const { data = [], isLoading, isError } = useGetLeaderboardQuery()

    return (
        <div className="max-w-3xl flex flex-col gap-6">
            <h1 className="text-2xl font-semibold">Лидерборд</h1>

            <div className="bg-white border border-slate-200 rounded-xl overflow-hidden">
                {isLoading && <div className="p-6 text-sm text-slate-500">Загрузка...</div>}
                {isError && <div className="p-6 text-sm text-red-600">Не удалось загрузить рейтинг</div>}
                {!isLoading && !isError && data.length === 0 && (
                    <div className="p-6 text-sm text-slate-500">Пока пусто</div>
                )}
                {data.length > 0 && (
                    <table className="w-full text-sm">
                        <thead className="bg-slate-50 text-slate-500">
                            <tr>
                                <th className="text-left px-4 py-2 font-medium w-12">#</th>
                                <th className="text-left px-4 py-2 font-medium">Игрок</th>
                                <th className="text-right px-4 py-2 font-medium">Победы</th>
                                <th className="text-right px-4 py-2 font-medium">Поражения</th>
                                <th className="text-right px-4 py-2 font-medium">Рейтинг</th>
                                <th className="text-right px-4 py-2 font-medium">Ср. территория</th>
                            </tr>
                        </thead>
                        <tbody>
                            {data.map((row, i) => (
                                <tr key={row.playerId} className="border-t border-slate-100">
                                    <td className="px-4 py-2 text-slate-400">{i + 1}</td>
                                    <td className="px-4 py-2 font-medium">{row.name}</td>
                                    <td className="px-4 py-2 text-right text-emerald-600">{row.wins}</td>
                                    <td className="px-4 py-2 text-right text-red-600">{row.losses}</td>
                                    <td className="px-4 py-2 text-right font-medium">{row.rating}</td>
                                    <td className="px-4 py-2 text-right text-slate-500">
                                        {row.territoryAvg.toFixed(1)}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                )}
            </div>
        </div>
    )
}