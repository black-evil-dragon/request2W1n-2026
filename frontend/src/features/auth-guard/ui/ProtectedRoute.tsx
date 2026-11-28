import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { hasRole, type Role } from '@entities/user/model/types'
import { ROUTES } from '@shared/config/routes'

interface ProtectedRouteProps {
    roles?: readonly Role[]
    children?: ReactNode
}

export function ProtectedRoute({ roles, children }: ProtectedRouteProps) {
    const location = useLocation()
    const { user, isLoading } = useCurrentUser()

    if (!user && isLoading) return <div className="p-8 text-slate-500">Загрузка...</div>
    if (!user) {
        return <Navigate to={ROUTES.LOGIN} state={{ from: location }} replace />
    }
    if (!hasRole(user, roles)) return <Navigate to={ROUTES.FORBIDDEN} replace />

    return <>{children ?? <Outlet />}</>
}
