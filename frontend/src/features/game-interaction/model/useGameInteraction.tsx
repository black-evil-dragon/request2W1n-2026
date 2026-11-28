import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { useMakeMoveMutation } from '@entities/game/api'
import type { Color, Game, Point } from '@entities/game/model/types'
import type { User } from '@entities/user/model/types'

type Draft =
    | { kind: 'none' }
    | { kind: 'wall'; start: Point; path: Point[] }

const cheb = (a: Point, b: Point) => Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y))
const same = (a: Point, b: Point) => a.x === b.x && a.y === b.y

// Достаем текст ошибки из ответа RTK Query
const getErrorMessage = (err: any): string => {
    if (typeof err === 'string') return err
    if (typeof err?.data === 'string') return err.data
    if (err?.data?.error?.message) return err.data.error.message
    if (err?.data?.message) return err.data.message
    if (err?.message) return err.message
    return 'Не удалось сделать ход'
}

export function useGameInteraction(game: Game, user: User | null) {
    const [draft, setDraft] = useState<Draft>({ kind: 'none' })
    const [makeMove] = useMakeMoveMutation()

    const myColor: Color | null =
        game?.mode === 'LOCAL'
            ? game.currentTurn
            : game.blackPlayerId === Number(user?.id)
                ? 'BLACK'
                : game.redPlayerId === Number(user?.id)
                    ? 'RED'
                    : null

    const isMyTurn = myColor !== null && game.status !== 'FINISHED'

    const pointsMap = new Map<string, Color>()
    for (const p of game.points) pointsMap.set(`${p.x},${p.y}`, p.color)

    // Обертка над мутацией с обработкой ошибок
    const send = async (move: { x: number; y: number; boundary?: Point[] }): Promise<boolean> => {
        try {
            await makeMove({ id: game.id, move }).unwrap()
            return true
        } catch (err) {
            toast.error(getErrorMessage(err))
            return false
        }
    }

    const handleClick = async (p: Point) => {
        if (!isMyTurn) return
        const existing = pointsMap.get(`${p.x},${p.y}`)
        const turn = game.currentTurn

        if (draft.kind === 'none') {
            if (!existing) {
                await send({ x: p.x, y: p.y })
                return
            }
            if (existing === turn) {
                setDraft({ kind: 'wall', start: p, path: [p] })
            }
            return
        }

        const last = draft.path[draft.path.length - 1]

        if (same(draft.start, p) && draft.path.length >= 3) {
            const ok = await send({ x: last.x, y: last.y, boundary: draft.path })
            if (ok) setDraft({ kind: 'none' })
            return
        }

        if (existing === turn && cheb(last, p) === 1) {
            setDraft({ kind: 'wall', start: draft.start, path: [...draft.path, p] })
        }
    }

    const reset = () => setDraft({ kind: 'none' })

    useEffect(() => {
        setDraft({ kind: 'none' })
    }, [game.currentTurn, game.status])

    return {
        draft,
        handleClick,
        reset,
        canReset: draft.kind !== 'none',
        isMyTurn,
        myColor,
        pointsMap,
    }
}