import { useEffect, useEffectEvent, useState } from 'react'
import type { Game } from '@entities/game'
import { GAME_API } from '@shared/api'
import { getAccessToken } from '@shared/utils/localStorage'

async function readGameEvents(body: ReadableStream<Uint8Array>, receive: (game: Game) => void) {
    const reader = body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    let event = ''
    let data: string[] = []
    try {
        while (true) {
            const { done, value } = await reader.read()
            if (done) return
            const lines = (buffer + decoder.decode(value, { stream: true })).split(/\r?\n/)
            buffer = lines.pop() ?? ''
            for (const line of lines) {
                if (line === '') {
                    if (event === 'game-state' && data.length) receive(JSON.parse(data.join('\n')) as Game)
                    event = ''
                    data = []
                } else if (line.startsWith('event:')) {
                    event = line.slice(6).replace(/^ /, '')
                } else if (line.startsWith('data:')) {
                    data.push(line.slice(5).replace(/^ /, ''))
                }
            }
        }
    } finally {
        await reader.cancel().catch(() => {})
        reader.releaseLock()
    }
}

export function useGameStream(id: number | undefined, refreshSession: () => PromiseLike<unknown>) {
    const [latest, setLatest] = useState<Game>()
    const refresh = useEffectEvent(refreshSession)

    useEffect(() => {
        if (id === undefined) return
        const controller = new AbortController()
        const { signal } = controller
        let retry: number | undefined
        let delay = 500

        const connect = async () => {
            const token = getAccessToken()
            if (!token) return
            try {
                const response = await fetch(GAME_API.STREAM(id), {
                    headers: { Accept: 'text/event-stream', Authorization: `Bearer ${token}` },
                    signal,
                })
                if (response.status === 401) {
                    await response.body?.cancel()
                    await refresh()
                    if (!getAccessToken()) return
                } else if (response.ok && response.body &&
                        response.headers.get('Content-Type')?.startsWith('text/event-stream')) {
                    await readGameEvents(response.body, (game) => {
                        if (signal.aborted || game.id !== id) return
                        delay = 500
                        setLatest(current => current?.id === id && current.version > game.version ? current : game)
                    })
                } else {
                    await response.body?.cancel()
                    if ([403, 404].includes(response.status)) return
                }
            } catch {
                // A dropped stream is reopened with a fresh snapshot.
            }
            if (!signal.aborted) {
                retry = window.setTimeout(() => void connect(), delay)
                delay = Math.min(delay * 2, 10000)
            }
        }
        void connect()

        return () => {
            controller.abort()
            window.clearTimeout(retry)
        }
    }, [id])

    return latest?.id === id ? latest : undefined
}
