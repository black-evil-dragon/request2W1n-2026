import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'

import { useGetGameQuery, useFinishGameMutation, useLeaveGameMutation, usePlayBotTurnMutation, useSetBotDifficultyMutation } from '@entities/game/api'
import { useGameInteraction } from '@features/game-interaction/model/useGameInteraction'
import { useCurrentUser } from '@entities/user/model/useCurrentUser'
import { ROUTES } from '@shared/config/routes'
import { cn } from '@shared/lib/cn'
import { Board } from '@entities/game/ui/Board'
import { BotDifficultySelect, botDifficultyLabels } from '@entities/game/ui/BotDifficultySelect'
import type { BotDifficulty, BotTurn, Game } from '@entities/game/model/types'
import { GameSidebarCard, GameStatisticsCard, GameStep } from '@entities/game'
import { GameReplayControls, useGameReplay } from './GameReplayControls'
import { useTurnClock } from './useTurnClock'
import { useGameStream } from './useGameStream'

const BOT_HIGHLIGHT_MS = 900

const GameContent = ({ game }: { game: Game }) => {
    const navigate = useNavigate()

    const { user } = useCurrentUser()
    const [finishGame] = useFinishGameMutation()
    const [leaveGame, { isLoading: leaving }] = useLeaveGameMutation()
    const participant = user != null &&
        (game.blackPlayerId === Number(user.id) || game.redPlayerId === Number(user.id))
    const replay = useGameReplay(game)
    const seconds = useTurnClock(game)

    const { draft, handleClick, reset, canReset, isMyTurn, myColor } = useGameInteraction(game, user)

    const { status } = game
    const [playBot, { isLoading: botPlaying }] = usePlayBotTurnMutation()
    const [changeDifficulty, { isLoading: difficultyChanging }] = useSetBotDifficultyMutation()
    const [botResult, setBotResult] = useState<BotTurn | null>(null)
    const lastBotVersion = useRef(-1)
    const [failedVersion, setFailedVersion] = useState<number | null>(null)
    const [demoPlaying, setDemoPlaying] = useState(false)
    const [demoSpeed, setDemoSpeed] = useState(750)
    const demo = game.mode === 'DEMO'
    const botTurn = status === 'IN_PROGRESS' && participant && seconds !== 0 &&
        (demo ? demoPlaying : game.mode === 'BOT' && game.currentTurn === 'RED')
    const { id, version } = game
    const delay = demo ? demoSpeed : 550

    useEffect(() => {
        if (!botTurn || botPlaying || difficultyChanging || failedVersion === version ||
            lastBotVersion.current > version) return
        const timer = window.setTimeout(() => {
            void playBot({ id, version }).unwrap()
                .then(result => {
                    lastBotVersion.current = result.game.version
                    setBotResult(result)
                })
                .catch(() => setFailedVersion(version))
        }, delay)
        return () => window.clearTimeout(timer)
    }, [botTurn, botPlaying, id, version, playBot, difficultyChanging, failedVersion, delay])

    useEffect(() => {
        if (!botResult || botResult.game.version !== version ||
            botResult.move.x == null || botResult.move.y == null) return

        const timer = window.setTimeout(() => setBotResult(null), BOT_HIGHLIGHT_MS)
        return () => window.clearTimeout(timer)
    }, [botResult, version])

    const handleDifficulty = async (difficulty: BotDifficulty) => {
        try {
            await changeDifficulty({ id, difficulty }).unwrap()
            setFailedVersion(null)
        } catch {
            toast.error('Не удалось изменить уровень')
        }
    }

    const handleFinish = async () => {
        if (!confirm('Завершить партию?')) return
        try {
            const result = await finishGame(game.id).unwrap()
            toast(result.status === 'FINISHED' ? 'Партия завершена'
                : game.mode === 'BOT' ? 'Компьютер предложил продолжить' : 'Предложение обновлено')
        } catch {
            toast.error('Не удалось завершить')
        }
    }

    const handleLeave = async () => {
        if (!confirm('Покинуть игру? Партия завершится, а в профиле она будет отмечена как покинутая.')) return
        try {
            await leaveGame(game.id).unwrap()
            navigate(ROUTES.PROFILE)
        } catch {
            toast.error('Не удалось покинуть партию')
        }
    }

    return (<div className="mx-auto flex max-w-6xl flex-col items-start gap-6 lg:flex-row">
        <div className="flex w-full min-w-0 flex-1 flex-col items-center gap-3 lg:w-auto">
            <GameStatisticsCard game={replay.board} />
            <Board
                game={replay.board}
                disabled={!isMyTurn || seconds === 0}
                onIntersectionClick={handleClick}
                draftPath={draft.kind === 'wall' ? draft.path : undefined}
                draftStart={draft.kind === 'wall' ? draft.start : null}
                draftColor={myColor ?? undefined}
                previewPoint={draft.kind === 'wall' && draft.place ? draft.start : undefined}
                highlightPoint={botResult?.move.x != null && botResult.move.y != null &&
                    status === 'IN_PROGRESS' && botResult.game.version === game.version
                        ? { x: botResult.move.x, y: botResult.move.y } : null}
            />
        </div>

        <aside className="flex w-full flex-col gap-4 lg:w-72">
            <GameSidebarCard game={game} />

            {status === 'IN_PROGRESS' && game.turnDeadline && (
                <div role="timer" aria-label="Время до конца хода"
                    className={cn('rounded-xl border border-slate-200 bg-white p-4 font-medium tabular-nums',
                        seconds != null && seconds <= 5 && 'text-red-700')}>
                    Время на ход {seconds ?? '…'} сек
                </div>
            )}

            {game.mode === 'BOT' && game.botDifficulty && <div className="rounded-xl border border-slate-200 bg-white p-4">
                <BotDifficultySelect value={game.botDifficulty} onChange={handleDifficulty}
                    disabled={status !== 'IN_PROGRESS' || difficultyChanging || game.blackPlayerId !== Number(user?.id)} />
                <div aria-live="polite" className="mt-2 min-h-5 text-sm text-slate-600">
                    {botTurn && (failedVersion === version
                        ? <button onClick={() => setFailedVersion(null)} className="text-blue-700 underline">
                            Повторить ход компьютера
                        </button>
                        : botPlaying ? 'Компьютер думает…' : 'Ход компьютера')}
                </div>
            </div>}

            {demo && <section aria-label="Управление демонстрацией"
                className="flex flex-col gap-3 rounded-xl border border-slate-200 bg-white p-4 text-sm">
                {game.blackBotDifficulty && <p>Чёрные · {botDifficultyLabels[game.blackBotDifficulty]}</p>}
                {game.botDifficulty && <p>Красные · {botDifficultyLabels[game.botDifficulty]}</p>}
                {participant && status === 'IN_PROGRESS' && <>
                    <label className="flex flex-col gap-1">
                        Скорость демонстрации
                        <select value={demoSpeed} onChange={event => setDemoSpeed(Number(event.target.value))}
                            className="rounded-md border bg-white px-3 py-2">
                            <option value={250}>Быстро · 0,25 сек</option>
                            <option value={750}>Обычно · 0,75 сек</option>
                            <option value={1500}>Медленно · 1,5 сек</option>
                            <option value={3000}>Для объяснения · 3 сек</option>
                        </select>
                    </label>
                    <button type="button" className="rounded-md bg-slate-900 px-3 py-2 text-white"
                        onClick={() => {
                            setFailedVersion(null)
                            setDemoPlaying(!demoPlaying || failedVersion === version)
                        }}>
                        {failedVersion === version ? 'Повторить ход' : demoPlaying ? 'Пауза'
                            : game.turnNumber === 0 ? 'Запустить демонстрацию' : 'Продолжить демонстрацию'}
                    </button>
                    {failedVersion === version && <p role="alert" className="text-red-700">Не удалось сделать ход бота.</p>}
                </>}
            </section>}

            {status !== 'WAITING' && <GameStep game={game} isMyTurn={isMyTurn} myColor={myColor} />}

            {status === 'FINISHED' && participant && (
                game.replayEnabled && game.turnNumber > 0
                    ? <GameReplayControls replay={replay} />
                    : <p className="text-sm text-slate-600">
                        {game.replayEnabled ? 'В партии не было записанных ходов.' : 'Для этой партии сохранено финальное поле.'}
                    </p>
            )}

            {status === 'IN_PROGRESS' && !demo && <p className="text-sm text-slate-600">
                Нажмите на свободный узел, затем повторите нажатие, чтобы поставить точку. Для стены обойдите свои точки и вернитесь к началу.
            </p>}

            {status == 'WAITING' && <p
                className="px-4 py-2 text-sm text-center opacity-40"
            >
                Ожидание второго игрока
            </p>}

            <div className="mt-auto flex flex-col gap-2">
                {!demo && <button
                    onClick={reset}
                    disabled={!canReset}
                    className="px-4 py-2 text-sm border border-slate-200 rounded-md hover:bg-slate-100 disabled:opacity-40 transition"
                >
                    Отменить ход
                </button>}
                <button
                    onClick={handleFinish}
                    disabled={game.status === 'FINISHED' || !participant}
                    className={cn(
                        'px-4 py-2 text-sm rounded-md transition',
                        'bg-red-50 text-red-600 hover:bg-red-100 disabled:opacity-40',
                    )}
                >
                    {status === 'WAITING' ? 'Отменить комнату' : 'Завершить партию'}
                </button>
                {status === 'IN_PROGRESS' && participant && !demo && <button
                    type="button"
                    onClick={handleLeave}
                    disabled={leaving}
                    className="rounded-md border border-red-200 px-4 py-2 text-sm text-red-700 hover:bg-red-50 disabled:opacity-40"
                >
                    Покинуть игру
                </button>}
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
    const { currentData: initialGame, isLoading, refetch } = useGetGameQuery(id, {
        skip: !id,
        refetchOnMountOrArgChange: true,
    })
    const streamedGame = useGameStream(initialGame && initialGame.status !== 'FINISHED' ? id : undefined, refetch)
    const game = streamedGame && (!initialGame || streamedGame.version >= initialGame.version)
        ? streamedGame : initialGame

    if (!gameId || Number.isNaN(id)) {
        navigate(ROUTES.LOBBY, { replace: true })
        return null
    }

    if (isLoading) {
        return <div className="p-8 text-slate-500">Загрузка партии...</div>
    }

    if (!game) {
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
        <GameContent key={game.id} game={game} />
    )
}
