import { useGetMeQuery } from '../api'
import { useAppSelector } from '@app/store'
import { selectGetMeState } from './selectors'

export function useCurrentUser() {
  const queryState = useAppSelector(selectGetMeState)

  const query = useGetMeQuery()

  return {
    user: query.data?.user ?? null,
    isAuthenticated: !!query.data,
    isLoading: query.isLoading || query.isFetching,
    isError: query.isError,
    status: queryState.status,
  }
}