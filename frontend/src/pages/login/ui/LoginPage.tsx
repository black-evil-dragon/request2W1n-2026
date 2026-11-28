import { useEffect, useState, type SubmitEvent } from 'react'
import { useLocation, useNavigate, type Location } from 'react-router-dom'
import { toast } from 'sonner'

import { userApi, useCurrentUser, useSignInMutation, useSignUpMutation } from '@entities/user'
import { useAppDispatch } from '@app/store'

import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { setAccessToken } from '@shared/utils/localStorage'


type AuthMode = 'signin' | 'signup'



export function LoginPage() {
    const navigate = useNavigate()
    const dispatch = useAppDispatch()
    const { state } = useLocation()
    const { isAuthenticated } = useCurrentUser()

    const [signIn, { isLoading: isSigningIn }] = useSignInMutation()
    const [signUp, { isLoading: isSigningUp }] = useSignUpMutation()

    const [mode, setMode] = useState<AuthMode>('signin')
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [confirmPassword, setConfirmPassword] = useState('')

    const isLoading = isSigningIn || isSigningUp

    useEffect(() => {
        if (isAuthenticated) {
            const from = (state as { from?: Location } | null)?.from
            const destination = from && from.pathname.startsWith('/') &&
                !from.pathname.startsWith('//') && !from.pathname.includes('\\')
                ? { pathname: from.pathname, search: from.search, hash: from.hash }
                : ROUTES.PROFILE
            navigate(destination, { replace: true })
        }
    }, [isAuthenticated, navigate, state])

    const handleModeChange = (newMode: AuthMode) => {
        setMode(newMode)
        setPassword('')
        setConfirmPassword('')
    }

    const handleSubmit = async (e: SubmitEvent) => {
        e.preventDefault()

        if (mode === 'signup' && password !== confirmPassword) {
            toast.error('Пароли не совпадают')
            return
        }

        try {
            const payload = { email: email.trim(), password }
            const response =
                mode === 'signin'
                    ? await signIn(payload).unwrap()
                    : await signUp(payload).unwrap()

            setAccessToken(response.token)
            await dispatch(userApi.util.upsertQueryData('getMe', undefined, response))

            toast.success(
                mode === 'signin'
                    ? 'Вы успешно вошли в систему'
                    : 'Регистрация прошла успешно',
            )
        } catch (err: unknown) {
            const errorMessage =
                (err as { data?: { message?: string } })?.data?.message ||
                (mode === 'signin'
                    ? 'Неверный email или пароль'
                    : 'Ошибка при регистрации')
            toast.error(errorMessage)
        }
    }

    return (
        <div className="min-h-screen flex items-center justify-center bg-slate-50 p-4">
            <div className="w-full max-w-sm bg-white p-6 rounded-2xl border border-slate-200 flex flex-col gap-5">
                <div
                    role="tablist"
                    className="grid grid-cols-2 gap-1 p-1 bg-slate-100 rounded-lg"
                >
                    <button
                        type="button"
                        role="tab"
                        aria-selected={mode === 'signin'}
                        onClick={() => handleModeChange('signin')}
                        className={cn(
                            'py-1.5 text-sm font-medium rounded-md transition',
                            mode === 'signin'
                                ? 'bg-white text-slate-900 shadow-sm'
                                : 'text-slate-500 hover:text-slate-900',
                        )}
                    >
                        Вход
                    </button>
                    <button
                        type="button"
                        role="tab"
                        aria-selected={mode === 'signup'}
                        onClick={() => handleModeChange('signup')}
                        className={cn(
                            'py-1.5 text-sm font-medium rounded-md transition',
                            mode === 'signup'
                                ? 'bg-white text-slate-900 shadow-sm'
                                : 'text-slate-500 hover:text-slate-900',
                        )}
                    >
                        Регистрация
                    </button>
                </div>

                <h1 className="text-xl font-semibold text-slate-900">
                    {mode === 'signin' ? 'Вход в аккаунт' : 'Создать аккаунт'}
                </h1>

                <form onSubmit={handleSubmit} className="flex flex-col gap-4">
                    <div className="flex flex-col gap-1.5">
                        <label
                            htmlFor="email"
                            className="text-sm font-medium text-slate-700"
                        >
                            Email
                        </label>
                        <input
                            id="email"
                            type="email"
                            required
                            autoComplete="email"
                            placeholder="name@example.com"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            disabled={isLoading}
                            className="px-3 py-2 text-sm rounded-md border border-slate-300 focus:outline-none focus:ring-2 focus:ring-slate-900 focus:border-transparent disabled:opacity-50"
                        />
                    </div>

                    <div className="flex flex-col gap-1.5">
                        <label
                            htmlFor="password"
                            className="text-sm font-medium text-slate-700"
                        >
                            Пароль
                        </label>
                        <input
                            id="password"
                            type="password"
                            required
                            minLength={6}
                            autoComplete={
                                mode === 'signin'
                                    ? 'current-password'
                                    : 'new-password'
                            }
                            placeholder="••••••••"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            disabled={isLoading}
                            className="px-3 py-2 text-sm rounded-md border border-slate-300 focus:outline-none focus:ring-2 focus:ring-slate-900 focus:border-transparent disabled:opacity-50"
                        />
                    </div>

                    {mode === 'signup' && (
                        <div className="flex flex-col gap-1.5">
                            <label
                                htmlFor="confirmPassword"
                                className="text-sm font-medium text-slate-700"
                            >
                                Повторите пароль
                            </label>
                            <input
                                id="confirmPassword"
                                type="password"
                                required
                                minLength={6}
                                autoComplete="new-password"
                                placeholder="••••••••"
                                value={confirmPassword}
                                onChange={(e) =>
                                    setConfirmPassword(e.target.value)
                                }
                                disabled={isLoading}
                                className="px-3 py-2 text-sm rounded-md border border-slate-300 focus:outline-none focus:ring-2 focus:ring-slate-900 focus:border-transparent disabled:opacity-50"
                            />
                        </div>
                    )}

                    <button
                        type="submit"
                        disabled={isLoading}
                        className="mt-1 bg-slate-900 text-white py-2 rounded-md text-sm font-medium disabled:opacity-50 hover:bg-slate-800 transition"
                    >
                        {isLoading
                            ? 'Загрузка...'
                            : mode === 'signin'
                                ? 'Войти'
                                : 'Зарегистрироваться'}
                    </button>
                </form>
            </div>
        </div>
    )
}
