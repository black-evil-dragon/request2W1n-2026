export function apiErrorMessage(error: unknown, fallback: string): string {
    if (typeof error !== 'object' || error === null) return fallback
    if ('status' in error && error.status === 401) return 'Войдите в аккаунт, чтобы продолжить.'
    if ('data' in error && typeof error.data === 'object' && error.data !== null
        && 'message' in error.data && typeof error.data.message === 'string') return error.data.message
    return fallback
}
