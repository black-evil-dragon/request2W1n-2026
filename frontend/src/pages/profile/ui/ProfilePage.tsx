import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { PlayerRating } from '@widgets/player-rating'

export function ProfilePage() {
    const { user } = useCurrentUser()
    if (!user) return null

    return (
        <div className="max-w-xl flex flex-col gap-4">
            <h1 className="text-2xl font-semibold">Профиль</h1>

            <div className="bg-white border border-slate-200 rounded-xl p-5 flex flex-col gap-3">
                <Row
                    label="Роль"
                    value={
                        <span className="px-2 py-0.5 rounded-md text-xs font-medium bg-slate-900 text-white">
                            {user.role}
                        </span>
                    }
                />
                <Row label="ID" value={user.id} />
                <Row label="Email" value={user.email} />
                <Row label="Имя" value={user.name} />
            </div>

            <PlayerRating />
        </div>
    )
}

function Row({ label, value }: { label: string; value: React.ReactNode }) {
    return (
        <div className="flex items-center justify-between text-sm border-b border-slate-100 pb-2 last:border-0 last:pb-0">
            <span className="text-slate-500">{label}</span>
            <span className="font-medium">{value}</span>
        </div>
    )
}