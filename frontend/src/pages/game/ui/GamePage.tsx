import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'

import { useGetGameQuery, useFinishGameMutation } from '@entities/game/api'
import { useGameInteraction } from '@features/game-interaction/model/useGameInteraction'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { Board } from '@entities/game/ui/Board'
import type { Game } from '@entities/game/model/types'
import { COLOR_HEX } from '@shared/config'
import { GameStep } from '@entities/game/ui/GameStep'




const GameContent = ({ game }: { game: Game }) => {
    const navigate = useNavigate()

    const { user } = useCurrentUser()
    const [finishGame] = useFinishGameMutation()

    const { draft, handleClick, reset, canReset, isMyTurn, myColor } = useGameInteraction(game, user)

    const { status } = game

    const handleFinish = async () => {
        if (!confirm('Завершить партию?')) return
        try {
            await finishGame(game.id).unwrap()
            toast('Партия завершена')
        } catch {
            toast.error('Не удалось завершить')
        }
    }

    return (<div className="flex gap-6 max-w-6xl mx-auto">
        <div className="flex-1 flex justify-center">
            <Board
                game={game}
                disabled={!isMyTurn}
                onIntersectionClick={handleClick}
                draftPath={draft.kind === 'wall' ? draft.path : undefined}
                draftStart={draft.kind === 'wall' ? draft.start : null}
                draftColor={myColor ?? undefined}
            />
        </div>

        <aside className="w-72 flex flex-col gap-4">
            <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-col gap-3">
                <h2 className="font-semibold">Партия #{game.id}</h2>
                <div className="text-sm flex flex-col gap-1">
                    <div className="flex justify-between">
                        <span className="text-slate-500">Режим</span>
                        <span className="font-medium">{game.mode}</span>
                    </div>
                    <div className="flex justify-between">
                        <span className="text-slate-500">Поле</span>
                        <span className="font-medium">{game.size}×{game.size}</span>
                    </div>
                    <div className="flex justify-between items-center">
                        <span className="text-slate-500">Чёрные</span>
                        <span className="font-medium truncate max-w-[140px]">
                            {game.blackPlayerEmail ?? '—'}
                        </span>
                    </div>
                    <div className="flex justify-between items-center">
                        <span className="text-slate-500">Красные</span>
                        <span className="font-medium truncate max-w-[140px]">
                            {game.redPlayerEmail ?? '—'}
                        </span>
                    </div>
                </div>
            </div>

            {status == 'IN_PROGRESS' && <GameStep game={game} isMyTurn={isMyTurn} myColor={myColor} />}

            {status != 'WAITING' && <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-col gap-2">
                <span className="text-sm text-slate-500">Счёт</span>
                <div className="flex justify-between text-sm">
                    <span className="flex items-center gap-1.5">
                        <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.BLACK }} />
                        Чёрные
                    </span>
                    <span className="font-medium">{game.blackScore.toFixed(1)}</span>
                </div>
                <div className="flex justify-between text-sm">
                    <span className="flex items-center gap-1.5">
                        <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.RED }} />
                        Красные
                    </span>
                    <span className="font-medium">{game.redScore.toFixed(1)}</span>
                </div>
            </div>}

            {status == 'WAITING' && <p
                className="px-4 py-2 text-sm text-center opacity-40"
            >
                Ожидание второго игрока
            </p>}

            <div className="mt-auto flex flex-col gap-2">
                <button
                    onClick={reset}
                    disabled={!canReset}
                    className="px-4 py-2 text-sm border border-slate-200 rounded-md hover:bg-slate-100 disabled:opacity-40 transition"
                >
                    Отменить стену
                </button>
                <button
                    onClick={handleFinish}
                    disabled={game.status === 'FINISHED'}
                    className={cn(
                        'px-4 py-2 text-sm rounded-md transition',
                        'bg-red-50 text-red-600 hover:bg-red-100 disabled:opacity-40',
                    )}
                >
                    Завершить партию
                </button>
                <button
                    onClick={() => navigate(ROUTES.LOBBY)}
                    className="px-4 py-2 text-sm border border-slate-200 rounded-md hover:bg-slate-100 transition"
                >
                    В лобби
                </button>
            </div>
        </aside>
    </div>)
}

export function GamePage() {
    const { gameId } = useParams<{ gameId: string }>()
    const navigate = useNavigate()


    const id = Number(gameId)
    const { data: game, isLoading, isError } = useGetGameQuery(id, { skip: !id })

    console.log(id);
    if (!gameId || Number.isNaN(id)) {
        navigate(ROUTES.LOBBY, { replace: true })
        return null
    }

    if (isLoading) {
        return <div className="p-8 text-slate-500">Загрузка партии...</div>
    }

    if (isError || !game) {
        return (
            <div className="p-8 flex flex-col gap-3">
                <div className="text-red-600">Не удалось загрузить партию</div>
                <button
                    onClick={() => navigate(ROUTES.LOBBY)}
                    className="text-sm text-blue-600 hover:underline self-start"
                >
                    В лобби
                </button>
            </div>
        )
    }

    return (
        <GameContent game={game} />
    )
}