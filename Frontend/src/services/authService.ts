import axios from 'axios';
import { loginApi, registerApi } from '../api/auth';
import type { LoginRequest, RegisterRequest } from '../types/dto';

export interface AuthUser {
  name: string;
  email: string;
}

export interface AuthResult {
  token: string;
  user: AuthUser;
}

const TOKEN_KEY = 'voyager_jwt_token';
const USER_KEY = 'voyager_user_info';

function extractErrorMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { message?: unknown } | string | undefined;
    if (typeof data === 'string' && data.trim()) return data;
    if (data && typeof data === 'object' && typeof data.message === 'string' && data.message.trim()) {
      return data.message;
    }
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

export async function loginUser(payload: LoginRequest): Promise<AuthResult> {
  try {
    const token = await loginApi(payload);
    if (!token || token.startsWith('mock-')) {
      throw new Error('Received an invalid authentication token.');
    }
    const user: AuthUser = {
      name: payload.email.split('@')[0].replace('.', ' '),
      email: payload.email,
    };
    saveAuthData(token, user);
    return { token, user };
  } catch (error: unknown) {
    if (axios.isAxiosError(error) && !error.response) {
      throw new Error('Unable to reach authentication server. Please check your connection and try again.', {
        cause: error,
      });
    }
    throw new Error(extractErrorMessage(error, 'Invalid email or password'), { cause: error });
  }
}

export async function registerUser(payload: RegisterRequest): Promise<string> {
  try {
    return await registerApi(payload);
  } catch (error: unknown) {
    if (axios.isAxiosError(error) && !error.response) {
      throw new Error('Unable to reach registration server. Please check your connection and try again.', {
        cause: error,
      });
    }
    throw new Error(extractErrorMessage(error, 'Registration failed'), { cause: error });
  }
}

export function saveAuthData(token: string, user: AuthUser) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function getStoredAuthData(): { token: string; user: AuthUser } | null {
  const token = localStorage.getItem(TOKEN_KEY);
  const userStr = localStorage.getItem(USER_KEY);
  if (!token || token.startsWith('mock-')) {
    clearAuthData();
    return null;
  }

  try {
    const user = userStr ? JSON.parse(userStr) : { name: 'Explorer', email: 'user@voyager.app' };
    return { token, user };
  } catch {
    return null;
  }
}

export function clearAuthData() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}
