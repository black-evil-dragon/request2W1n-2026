import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useDispatch } from 'react-redux'
import { toast } from 'sonner'
import { API } from '@shared/api'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { useOnlinePlayersQuery } from '@entities/user/api'
import { useLogoutMutation } from '@features/logout/api'
import { useListGamesQuery } from '@entities/game/api'
import { buildPath, ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { clearAccessToken } from '@shared/utils/localStorage'

const NAV = [
    { to: ROUTES.PROFILE, label: 'Профиль' },
    { to: ROUTES.LOBBY, label: 'Лобби' },
    { to: ROUTES.LEADERBOARD, label: 'Рейтинг' },
] as const

export function AppLayout() {
    const dispatch = useDispatch()
    const navigate = useNavigate()
    const { isAuthenticated } = useCurrentUser()
    const [logout, { isLoading: loggingOut }] = useLogoutMutation()
    const { data: onlinePlayers, isError: presenceFailed } = useOnlinePlayersQuery(undefined, {
        skip: !isAuthenticated,
        pollingInterval: 20000,
        refetchOnMountOrArgChange: true,
    })

    // Запрашиваем только свои игры. RTK Query закэширует результат.
    const { data: myGames = [] } = useListGamesQuery(
        { mine: true, limit: 20 },
        { skip: !isAuthenticated }
    )

    // Оставляем только те, что ещё не завершены
    const activeGames = myGames.filter((g) => g.status !== 'FINISHED')

    const handleLogout = async () => {
        try {
            await logout().unwrap()
            clearAccessToken()
            dispatch(API.util.resetApiState())
            navigate(ROUTES.LOGIN, { replace: true })
            toast('Вы вышли')
        } catch {
            toast.error('Не удалось выйти')
        }
    }

    return (
        <div className="flex min-h-screen bg-slate-50">
            <aside className="w-64 border-r bg-white p-4 flex flex-col">
                <div className="font-bold text-lg mb-4 px-3">КРЕПОСТЬ<span style={{ color: "#dc2626"}}>.</span></div>
                <div className="mb-3 px-3 text-sm text-slate-600">
                    Игроков онлайн <span className="font-semibold tabular-nums">
                        {!presenceFailed && onlinePlayers ? onlinePlayers.count : '—'}
                    </span>
                </div>

                <div className="flex flex-col gap-1">
                    {NAV.map((item) => (
                        <NavLink
                            key={item.to}
                            to={item.to}
                            end
                            className={({ isActive }) =>
                                cn(
                                    'px-3 py-2 rounded-md text-sm transition-colors',
                                    isActive ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-100',
                                )
                            }
                        >
                            {item.label}
                        </NavLink>
                    ))}
                </div>

                <div className="mt-8 flex flex-col gap-2 flex-1 overflow-hidden">
                    <div className="px-3 text-xs font-semibold text-slate-400 uppercase tracking-wider">
                        Мои активные игры
                    </div>
                    {activeGames.length === 0 ? (
                        <div className="px-3 text-sm text-slate-400 italic">Нет активных партий</div>
                    ) : (
                        <div className="flex flex-col gap-1 overflow-y-auto pr-1">
                            {activeGames.map((g) => (
                                <NavLink
                                    key={g.id}
                                    to={buildPath.game(g.id)}
                                    className={({ isActive }) =>
                                        cn(
                                            'px-3 py-2 rounded-md text-sm flex items-center justify-between transition-colors',
                                            isActive ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-100',
                                        )
                                    }
                                >
                                    <span className="flex items-center gap-2">
                                        <span className="w-2 h-2 rounded-full bg-slate-300" />
                                        Партия #{g.id}
                                    </span>
                                    <span className="text-[10px] uppercase text-slate-400 bg-slate-100 px-1.5 py-0.5 rounded">
                                        {g.size}×{g.size}
                                    </span>
                                </NavLink>
                            ))}
                        </div>
                    )}
                </div>

                <div className="mt-auto pt-4 border-t border-slate-100">
                    <div className="text-xs text-slate-500 px-3 mb-2">
                    </div>
                    <button
                        onClick={handleLogout}
                        disabled={loggingOut}
                        className="w-full text-left px-3 py-2 rounded-md text-sm text-red-600 hover:bg-red-50 transition-colors"
                    >
                        Выйти
                    </button>
                </div>
            </aside>

            <main className="flex-1 p-8 overflow-y-auto h-screen">
                <Outlet />
            </main>
        </div>
    )
}
