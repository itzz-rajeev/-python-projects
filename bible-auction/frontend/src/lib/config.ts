// All backend locations derive from one optional variable. With no value the app talks to its own
// origin (the Vite proxy in development, a reverse proxy in production).
const base = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') ?? '';

export const API_BASE = base;

export function websocketUrl(): string {
  if (base) {
    return base.replace(/^http/, 'ws') + '/ws';
  }
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws`;
}
