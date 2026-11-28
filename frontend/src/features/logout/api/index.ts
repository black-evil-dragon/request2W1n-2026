import { API, USER_API } from '@shared/api';
import type { Role } from '../model/types'

export const logoutApi = API.injectEndpoints({
    endpoints: (build) => ({
        logout: build.mutation<void, void>({
            query: () => ({
                url: USER_API.LOGOUT,
                method: 'POST',
            }),

            invalidatesTags: ['User']
        })
    }),
    overrideExisting: false,
})

export const { useLogoutMutation } = logoutApi