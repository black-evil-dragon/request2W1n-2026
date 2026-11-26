import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useLazyGetMeQuery, setMockRole } from '@entities/user/api'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { ROLES, type Role } from '@entities/user/model/types'
import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { toast } from 'sonner'

const ROLE_OPTIONS: Array<{ value: Role; label: string }> = [
    { value: ROLES.ADMIN, label: 'Admin' },
    { value: ROLES.MANAGER, label: 'Manager' },
    { value: ROLES.USER, label: 'User' },
]

export function LoginPage() {
    const navigate = useNavigate()
    const { isAuthenticated } = useCurrentUser()
    const [trigger, { isLoading }] = useLazyGetMeQuery()
    const [role, setRole] = useState<Role>(ROLES.ADMIN)

    useEffect(() => {
        if (isAuthenticated) navigate(ROUTES.PROFILE, { replace: true })
    }, [isAuthenticated, navigate])

    const handleLogin = async () => {
        setMockRole(role)
        await trigger()
        toast.success(`Вошли как ${role}`)
        navigate(ROUTES.PROFILE, { replace: true })
    }

    return (
        <div className="min-h-screen flex items-center justify-center bg-slate-50 p-4">
            <div className="w-full max-w-sm bg-white p-6 rounded-2xl border border-slate-200 flex flex-col gap-4">
                <h1 className="text-xl font-semibold">Вход</h1>

                <div className="flex flex-col gap-2">
                    <span className="text-sm text-slate-600">Роль (для демо)</span>
                    <div className="grid grid-cols-3 gap-1 p-1 bg-slate-100 rounded-md">
                        {ROLE_OPTIONS.map((opt) => (
                            <button
                                key={opt.value}
                                type="button"
                                onClick={() => setRole(opt.value)}
                                className={cn(
                                    'py-1.5 text-xs font-medium rounded transition',
                                    role === opt.value
                                        ? 'bg-white text-slate-900 shadow-sm'
                                        : 'text-slate-500 hover:text-slate-900',
                                )}
                            >
                                {opt.label}
                            </button>
                        ))}
                    </div>
                </div>

                <button
                    onClick={handleLogin}
                    disabled={isLoading}
                    className="bg-slate-900 text-white py-2 rounded-md font-medium disabled:opacity-50 hover:bg-slate-800 transition"
                >
                    {isLoading ? 'Загрузка...' : 'Войти'}
                </button>
            </div>
        </div>
    )
}