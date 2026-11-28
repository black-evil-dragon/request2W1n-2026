import type { RootState } from '@app/store'
import type { User } from './types'
import { userApi } from '../api'

export const selectGetMeState = (state: RootState) =>
    userApi.endpoints.getMe.select()(state)

export const selectCurrentUser = (state: RootState): User | null =>
    selectGetMeState(state).data?.user ?? null

export const selectIsAuthenticated = (state: RootState): boolean =>
    !!selectGetMeState(state).data