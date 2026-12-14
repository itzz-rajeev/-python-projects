import { API_BASE } from '../lib/config';
import type {
  ApiError,
  AuthResponse,
  CreateRoomRequest,
  JoinResponse,
  RoomPreview,
} from './types';

export class ApiRequestError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(status: number, error: ApiError) {
    super(error.message);
    this.code = error.code;
    this.status = status;
  }
}

async function request<T>(path: string, init: RequestInit = {}, userToken?: string | null): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  if (userToken) headers.Authorization = `Bearer ${userToken}`;
  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, { ...init, headers: { ...headers, ...init.headers } });
  } catch {
    throw new ApiRequestError(0, { code: 'NETWORK', message: 'Cannot reach the game server. Is it running?' });
  }
  if (!response.ok) {
    let error: ApiError = { code: 'HTTP_' + response.status, message: 'Something went wrong' };
    try {
      const body = await response.json();
      if (body?.message) error = body;
    } catch {
      /* non-JSON error body */
    }
    throw new ApiRequestError(response.status, error);
  }
  return (await response.json()) as T;
}

export const api = {
  createRoom: (body: CreateRoomRequest, userToken?: string | null) =>
    request<JoinResponse>('/api/rooms', { method: 'POST', body: JSON.stringify(body) }, userToken),
  joinRoom: (code: string, body: { username: string; avatar: string }, userToken?: string | null) =>
    request<JoinResponse>(`/api/rooms/${encodeURIComponent(code)}/join`, {
      method: 'POST',
      body: JSON.stringify(body),
    }, userToken),
  previewRoom: (code: string) => request<RoomPreview>(`/api/rooms/${encodeURIComponent(code)}`),
  register: (body: { username: string; email?: string; password: string; avatar: string }) =>
    request<AuthResponse>('/api/auth/register', { method: 'POST', body: JSON.stringify(body) }),
  login: (body: { username: string; password: string }) =>
    request<AuthResponse>('/api/auth/login', { method: 'POST', body: JSON.stringify(body) }),
};
