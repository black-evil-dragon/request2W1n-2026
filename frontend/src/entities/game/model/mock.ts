import type { Cell, GameDetail, GameSession, Point } from '../model/types'

const games = new Map<string, GameDetail>()
const meta = new Map<string, { hostName: string; guestName: string | null; createdAt: string }>()

const uid = () => Math.random().toString(36).slice(2, 10)

function emptyCells(size: number): Cell[][] {
    return Array.from({ length: size + 1 }, () => Array<Cell>(size + 1).fill('.'))
}

export const mockStore = {
    create(size: number, hostName = 'Игрок 1'): GameDetail {
        const id = uid()
        const detail: GameDetail = {
            state: {
                size,
                cells: emptyCells(size),
                territories: [],
                currentColor: 'B',
                phase: 'placing',
                draftBorder: [],
                draftStart: null,
                winner: null,
                finishReason: null,
            },
            myColor: 'B',
            hostName,
            guestName: null,
            status: 'waiting',
        }
        games.set(id, detail)
        meta.set(id, { hostName, guestName: null, createdAt: new Date().toISOString() })
        return detail
    },

    list(): GameSession[] {
        return Array.from(games.entries()).map(([id, d]) => {
            const m = meta.get(id)!
            return {
                id,
                status: d.status,
                hostName: m.hostName,
                guestName: m.guestName,
                size: d.state.size,
                createdAt: m.createdAt,
            }
        })
    },

    get(id: string): GameDetail {
        const g = games.get(id)
        if (!g) throw new Error('Game not found')
        return g
    },

    join(id: string): GameDetail {
        const g = this.get(id)
        if (g.guestName) throw new Error('Game is full')
        const m = meta.get(id)!
        m.guestName = 'Игрок 2'
        games.set(id, {
            ...g,
            guestName: m.guestName,
            status: 'in_progress',
        })
        return games.get(id)!
    },

    placePoint(id: string, p: Point, color: 'B' | 'R'): GameDetail {
        const g = this.get(id)
        const { state } = g
        if (state.phase === 'ended') throw new Error('Game ended')
        if (state.currentColor !== color) throw new Error('Not your turn')
        if (p.x < 0 || p.y < 0 || p.x > state.size || p.y > state.size) throw new Error('Out of board')
        if (state.cells[p.y][p.x] !== '.') throw new Error('No point')

        const cells = state.cells.map((row) => row.slice())
        cells[p.y][p.x] = color
        const next: GameDetail = {
            ...g,
            state: { ...state, cells, currentColor: color === 'B' ? 'R' : 'B' },
        }
        games.set(id, next)
        return next
    },

    finish(id: string, reason: 'agreed' | 'resigned'): GameDetail {
        const g = this.get(id)
        const next: GameDetail = {
            ...g,
            status: 'finished',
            state: { ...g.state, phase: 'ended', finishReason: reason },
        }
        games.set(id, next)
        return next
    },

    reset() {
        games.clear()
        meta.clear()
    },
}