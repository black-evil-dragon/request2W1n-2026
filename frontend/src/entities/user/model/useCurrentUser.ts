import { useGetMeQuery } from '../api'
import { useAppSelector } from '@app/store'
import { selectGetMeState } from './selectors'

export function useCurrentUser() {
  const queryState = useAppSelector(selectGetMeState)

  const shouldSkip = queryState.status === 'uninitialized'

  const query = useGetMeQuery(undefined, { skip: shouldSkip })

  return {
    user: query.data ?? null,
    isAuthenticated: !!query.data,
    isLoading: query.isLoading || query.isFetching,
    isError: query.isError,
    status: queryState.status,
  }
}