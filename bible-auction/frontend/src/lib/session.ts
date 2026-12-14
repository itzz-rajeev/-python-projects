import type { JoinResponse } from '../api/types';

// Seats are stored per browser tab (sessionStorage), so two tabs are two different players
// and a refresh reconnects the same player.
const SEAT_KEY = 'bible-auction:seat';
const PROFILE_KEY = 'bible-auction:profile';
const ACCOUNT_KEY = 'bible-auction:account';

export interface Seat extends JoinResponse {}

export interface Profile {
  username: string;
  avatar: string;
}

export interface Account {
  token: string;
  username: string;
  avatar: string;
}

export const seatStore = {
  get(): Seat | null {
    return parse<Seat>(sessionStorage.getItem(SEAT_KEY));
  },
  set(seat: Seat) {
    sessionStorage.setItem(SEAT_KEY, JSON.stringify(seat));
  },
  clear() {
    sessionStorage.removeItem(SEAT_KEY);
  },
};

export const profileStore = {
  get(): Profile | null {
    return parse<Profile>(localStorage.getItem(PROFILE_KEY));
  },
  set(profile: Profile) {
    localStorage.setItem(PROFILE_KEY, JSON.stringify(profile));
  },
};

export const accountStore = {
  get(): Account | null {
    return parse<Account>(localStorage.getItem(ACCOUNT_KEY));
  },
  set(account: Account) {
    localStorage.setItem(ACCOUNT_KEY, JSON.stringify(account));
  },
  clear() {
    localStorage.removeItem(ACCOUNT_KEY);
  },
};

function parse<T>(raw: string | null): T | null {
  if (!raw) return null;
  try {
    return JSON.parse(raw) as T;
  } catch {
    return null;
  }
}
