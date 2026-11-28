import type { MouseEvent, ReactElement } from 'react'
import type { Color, Game, Point } from '../model/types'

const PAD = 4
const BOARD = 100

const COLOR_HEX: Record<Color, string> = {
    BLACK: '#0f172a',
    RED: '#dc2626',
}

interface BoardProps {
    game: Game
    disabled?: boolean
    onIntersectionClick?: (p: Point) => void
    draftPath?: Point[]
    draftStart?: Point | null
    previewPoint?: Point
    highlightPoint?: Point | null
    draftColor?: Color
}

export function Board({
    game,
    disabled,
    onIntersectionClick,
    draftPath,
    draftStart,
    previewPoint,
    highlightPoint,
    draftColor,
}: BoardProps) {
    const { size, points, walls, currentTurn, treasures = [] } = game
    const step = BOARD / size
    const viewSize = BOARD + PAD * 2
    const c = (v: number) => PAD + v * step
    const r = Math.max(step * 0.16, 0.5)

    const handleClick = (e: MouseEvent<SVGSVGElement>) => {
        if (disabled || !onIntersectionClick) return
        const svg = e.currentTarget
        const pt = svg.createSVGPoint()
        pt.x = e.clientX
        pt.y = e.clientY
        const svgPt = pt.matrixTransform(svg.getScreenCTM()!.inverse())
        const x = Math.round((svgPt.x - PAD) / step)
        const y = Math.round((svgPt.y - PAD) / step)
        if (x < 0 || y < 0 || x > size || y > size) return
        onIntersectionClick({ x, y })
    }

    const grid: ReactElement[] = []
    for (let i = 0; i <= size; i++) {
        const p = c(i)
        grid.push(
            <line key={`h${i}`} x1={PAD} y1={p} x2={PAD + BOARD} y2={p} stroke="#cbd5e1" strokeWidth={0.2} />,
            <line key={`v${i}`} x1={p} y1={PAD} x2={p} y2={PAD + BOARD} stroke="#cbd5e1" strokeWidth={0.2} />,
        )
    }

    return (
        <svg
            viewBox={`0 0 ${viewSize} ${viewSize}`}
            onClick={handleClick}
            className="w-full h-auto max-w-[min(80vh,640px)] select-none touch-none"
            style={{ cursor: disabled ? 'default' : 'crosshair' }}
        >
            <rect x={0} y={0} width={viewSize} height={viewSize} fill="#ffffff" />
            {grid}

            {walls.map((w, i) => {
                if (w.boundary.length < 2) return null
                const pts = w.boundary.map((p) => `${c(p.x)},${c(p.y)}`).join(' ')
                return (
                    <g key={w.id ?? i}>
                        {w.boundary.length >= 3 && (
                            <polygon points={pts} fill={COLOR_HEX[w.owner]} fillOpacity={0.08} />
                        )}
                        <polygon
                            points={pts}
                            fill="none"
                            stroke={COLOR_HEX[w.owner]}
                            strokeWidth={0.7}
                            strokeLinejoin="round"
                        />
                    </g>
                )
            })}

            {treasures.map(({ x, y }) => {
                const cx = c(x + 0.5)
                const cy = c(y + 0.5)
                const d = step * 0.16
                return <path key={`treasure-${x}-${y}`} aria-label="Клад"
                    d={`M ${cx} ${cy - d} L ${cx + d} ${cy} L ${cx} ${cy + d} L ${cx - d} ${cy} Z`}
                    fill="#fbbf24" stroke="#92400e" strokeWidth={step * 0.035} />
            })}

            {draftPath && draftPath.length > 1 && (
                <polyline
                    points={draftPath.map((p) => `${c(p.x)},${c(p.y)}`).join(' ')}
                    fill="none"
                    stroke={COLOR_HEX[draftColor ?? currentTurn]}
                    strokeWidth={0.6}
                    strokeDasharray="1 0.6"
                    strokeLinejoin="round"
                />
            )}

            {draftStart && (
                <circle
                    cx={c(draftStart.x)}
                    cy={c(draftStart.y)}
                    r={r * 1.5}
                    fill="none"
                    stroke={COLOR_HEX[draftColor ?? currentTurn]}
                    strokeWidth={0.3}
                />
            )}

            {previewPoint && (
                <circle cx={c(previewPoint.x)} cy={c(previewPoint.y)} r={r}
                    fill={COLOR_HEX[draftColor ?? currentTurn]} fillOpacity={0.6} />
            )}
            {highlightPoint && (
                <circle cx={c(highlightPoint.x)} cy={c(highlightPoint.y)} r={r * 1.7}
                    fill="none" stroke="#b45309" strokeWidth={0.4} />
            )}
            {points.map((p, i) => (
                <circle key={`d${i}`} cx={c(p.x)} cy={c(p.y)} r={r} fill={COLOR_HEX[p.color]} />
            ))}
        </svg>
    )
}
