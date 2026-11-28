import { Link } from 'react-router-dom'
import { useEffect } from 'react'
import { toast } from 'sonner'

import { ROUTES } from '@shared/config/routes'


export function ForbiddenPage() {

    useEffect(() => {
        toast.error('Недостаточно прав')
    }, [])

    return (
        <div className="flex flex-col items-center justify-center py-20 gap-3">
            <h1 className="text-5xl font-bold">403</h1>
            <p className="text-slate-600">Нет доступа к этой странице</p>
            <Link to={ROUTES.PROFILE} className="text-sm text-blue-600 hover:underline">
                К профилю
            </Link>
        </div>
    )
}