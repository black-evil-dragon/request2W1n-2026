import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useDispatch } from 'react-redux'
import { API } from '@shared/api'
import { clearCompetitiveSession } from '@shared/api/authenticatedQuery'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { hasRole, ROLES } from '@entities/user/model/types'

export function AppLayout() {
    const dispatch = useDispatch()
    const navigate = useNavigate()
    const { user } = useCurrentUser()

    const handleLogout = () => {
        clearCompetitiveSession()
        dispatch(API.util.resetApiState())
        navigate(ROUTES.LOGIN, { replace: true })
    }

    return (
        <div className="flex min-h-screen bg-slate-50">
            <aside className="w-60 border-r bg-white p-4 flex flex-col gap-1">
                <div className="font-semibold text-lg mb-4">RE.QUE$T2W1N</div>

                <NavLink
                    to={ROUTES.PROFILE}
                    className={({ isActive }) =>
                        cn(
                            'px-3 py-2 rounded-md text-sm transition-colors',
                            isActive ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-100',
                        )
                    }
                >
                    Профиль
                </NavLink>

                <NavLink
                    to={ROUTES.RANKED}
                    className={({ isActive }) => cn(
                        'px-3 py-2 rounded-md text-sm transition-colors',
                        isActive ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-100',
                    )}
                >
                    Рейтинговая игра
                </NavLink>

                {hasRole(user, [ROLES.ADMIN, ROLES.MANAGER]) && (
                    <NavLink
                        to={ROUTES.MANAGER}
                        className={({ isActive }) =>
                            cn(
                                'px-3 py-2 rounded-md text-sm transition-colors',
                                isActive ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-100',
                            )
                        }
                    >
                        Панель менеджера
                    </NavLink>
                )}

                <div className="mt-auto text-xs text-slate-500 pt-4">
                    {user?.name ?? '...'}
                    <div className="text-slate-400">Роль: {user?.role ?? '...'}</div>
                </div>

                <button
                    onClick={handleLogout}
                    className="mt-2 px-3 py-2 rounded-md text-sm bg-red-50 text-red-600 hover:bg-red-100 transition"
                >
                    Выйти
                </button>
            </aside>

            <main className="flex-1 p-8">
                <Outlet />
            </main>
        </div>
    )
}
