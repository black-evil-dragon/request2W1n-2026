import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useDispatch } from 'react-redux'
import { toast } from 'sonner'
import { API } from '@shared/api'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { useLogoutMutation } from '@features/logout/api'

const NAV = [
    { to: ROUTES.PROFILE, label: 'Профиль' },
    { to: ROUTES.LOBBY, label: 'Лобби' },
    { to: ROUTES.LEADERBOARD, label: 'Лидерборд' },
] as const

export function AppLayout() {
    const dispatch = useDispatch()
    const navigate = useNavigate()

    const { user } = useCurrentUser()
    const [logout] = useLogoutMutation()

    const handleLogout = async () => {
        await logout()

        toast('Вы вышли')
        navigate(ROUTES.LOGIN, { replace: true })
    }

    return (
        <div className="flex min-h-screen bg-slate-50">
            <aside className="w-60 border-r bg-white p-4 flex flex-col gap-1">
                <div className="font-semibold text-lg mb-4">КРЕПОСТЬ</div>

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

                <div className="mt-auto text-xs text-slate-500 pt-4">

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