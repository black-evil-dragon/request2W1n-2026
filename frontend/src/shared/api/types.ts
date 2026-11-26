export type PathParam = string | number;
export type ID = string | number;


export interface ListResponse<T> {
    items: T[];
}

export interface ErrorResponse {
    error: {
        code: string
        message: string
        details: Record<string, string>
    }
}