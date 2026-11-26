import { Component, type ErrorInfo, type ReactNode } from 'react'

interface Props {
    children: ReactNode
}

interface State {
    error: Error | null
}

export class ErrorBoundary extends Component<Props, State> {
    state: State = { error: null }

    static getDerivedStateFromError(error: Error): State {
        return { error }
    }

    componentDidCatch(error: Error, info: ErrorInfo) {
        console.error('[ErrorBoundary]', error, info)
    }

    render() {
        if (this.state.error) {
            return (
                <div className="min-h-screen flex flex-col items-center justify-center gap-4 p-6 bg-slate-50">
                    <h1 className="text-2xl font-semibold">Что-то пошло не так</h1>
                    <pre className="text-xs text-red-600 bg-red-50 px-3 py-2 rounded-md max-w-lg overflow-auto whitespace-pre-wrap">
                        {this.state.error.message}
                    </pre>
                    <div className="flex gap-2">
                        <button
                            onClick={() => this.setState({ error: null })}
                            className="px-4 py-2 text-sm border border-slate-200 rounded-md bg-white hover:bg-slate-100 transition"
                        >
                            Попробовать снова
                        </button>
                        <button
                            onClick={() => location.reload()}
                            className="px-4 py-2 text-sm bg-slate-900 text-white rounded-md hover:bg-slate-800 transition"
                        >
                            Перезагрузить
                        </button>
                    </div>
                </div>
            )
        }

        return this.props.children
    }
}