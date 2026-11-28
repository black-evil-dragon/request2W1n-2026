import { API, USER_API } from '@shared/api';
import { MOCK_USERS } from '../model/mock';
import type { AuthResponse, Role, SignInRequest, SignUpRequest, User } from '../model/types';
import { setAccessToken } from '@shared/utils/localStorage';

let mockRole: Role = 'admin'
export function setMockRole(role: Role) {
    mockRole = role
}

export const userApi = API.injectEndpoints({
    endpoints: (build) => ({
        onlinePlayers: build.query<{ count: number }, void>({
            query: () => ({ url: USER_API.HEARTBEAT, method: 'POST' }),
        }),
        getMe: build.query<AuthResponse, void, AuthResponse>({
            query: (body) => ({
                url: USER_API.SESSION,
                method: 'POST',
                body,
            }),

            providesTags: ['User'],

            async onQueryStarted(_, { queryFulfilled }) {
                try {
                    const { data } = await queryFulfilled;

                    if (data?.token) setAccessToken(data.token);
                } catch {
                    console.error("Ошибка установки токена")
                }
            }
        }),

        signIn: build.mutation<AuthResponse, SignInRequest>({
            query: (body) => ({
                url: USER_API.LOGIN,
                method: 'POST',
                body,
            }),

            async onQueryStarted(_, { queryFulfilled }) {
                try {
                    const { data } = await queryFulfilled;
                    if (data?.token) setAccessToken(data.token);
                } catch {
                    console.error("Ошибка установки токена")
                }
            }
        }),

        signUp: build.mutation<AuthResponse, SignUpRequest>({
            query: (body) => ({
                url: USER_API.REGISTER,
                method: 'POST',
                body,
            }),

            async onQueryStarted(_, { queryFulfilled }) {
                try {
                    const { data } = await queryFulfilled;
                    if (data?.token) setAccessToken(data.token);
                } catch {
                    console.error("Ошибка установки токена")
                }
            }
        }),

    }),
    overrideExisting: false,
})

export const { useGetMeQuery, useLazyGetMeQuery, useSignInMutation, useSignUpMutation, useOnlinePlayersQuery } = userApi
