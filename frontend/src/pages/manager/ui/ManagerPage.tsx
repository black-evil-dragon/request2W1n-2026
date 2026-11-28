import { useCurrentUser } from '@entities/user/model/useCurrentUser'

export function ManagerPage() {
    const { user } = useCurrentUser()

    return (
        <div className="max-w-xl flex flex-col gap-4">
            <h1 className="text-2xl font-semibold">Панель менеджера</h1>
            <p className="text-slate-600">
                Доступно ролям <b>manager</b> и <b>admin</b>. Ты вошёл как{' '}
                <span className="px-2 py-0.5 rounded-md text-xs font-medium bg-slate-900 text-white">
                    {user?.role}
                </span>
            </p>

            <div className="bg-white border border-slate-200 rounded-xl p-5 text-sm text-slate-500">
                Здесь могли бы быть заявки, брони, управление офисами.
            </div>
        </div>
    )
}