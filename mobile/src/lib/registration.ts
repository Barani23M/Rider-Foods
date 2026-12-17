import { Platform } from 'react-native';

export type AccountRole = 'RIDER' | 'CUSTOMER';

export interface RegistrationResult {
  id: string;
  name: string;
  phone: string;
  role: AccountRole;
  registrationStatus: 'PENDING_VERIFICATION';
  identityStatus: 'NOT_STARTED';
  createdAt: string;
}

function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function getApiBaseUrl(): string {
  const configuredUrl = process.env.EXPO_PUBLIC_API_URL?.trim();
  if (configuredUrl) return configuredUrl.replace(/\/+$/, '');
  if (Platform.OS === 'android') return 'http://10.0.2.2:8080';
  return 'http://localhost:8080';
}

export async function registerAccount(input: {
  name: string;
  phone: string;
  password: string;
  role: AccountRole;
}): Promise<RegistrationResult> {
  return requestAccount('register', input, 'Registration could not be completed. Please try again.');
}

export async function loginAccount(input: {
  phone: string;
  password: string;
  role: AccountRole;
}): Promise<RegistrationResult> {
  return requestAccount('login', input, 'Mobile number or password is incorrect.');
}

export async function logoutAccount(): Promise<void> {
  const response = await fetch(`${getApiBaseUrl()}/api/auth/logout`, {
    method: 'POST',
    credentials: 'include',
  });
  if (!response.ok) {
    throw new Error('You could not be signed out. Please try again.');
  }
}

async function requestAccount(
  action: 'register' | 'login',
  input: { name?: string; phone: string; password: string; role: AccountRole },
  fallbackMessage: string,
): Promise<RegistrationResult> {
  const response = await fetch(`${getApiBaseUrl()}/api/auth/${action}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'include',
    body: JSON.stringify(input),
  });

  let payload: unknown;
  try {
    payload = await response.json();
  } catch (error) {
    if (error instanceof SyntaxError) {
      throw new Error('The server returned an unreadable response. Please try again.');
    }
    throw error;
  }

  if (!response.ok) {
    const body = isObject(payload) ? payload : {};
    const fields = isObject(body.fields) ? body.fields : {};
    const fieldMessage = Object.values(fields).find((value): value is string => typeof value === 'string');
    const message = typeof body.message === 'string' ? body.message : undefined;
    throw new Error(fieldMessage || message || fallbackMessage);
  }

  if (!isObject(payload)) {
    throw new Error('The server returned an unexpected account response.');
  }

  const { id, name, phone, role, registrationStatus, identityStatus, createdAt } = payload;
  if (
    typeof id !== 'string' ||
    typeof name !== 'string' ||
    typeof phone !== 'string' ||
    (role !== 'RIDER' && role !== 'CUSTOMER') ||
    role !== input.role ||
    registrationStatus !== 'PENDING_VERIFICATION' ||
    identityStatus !== 'NOT_STARTED' ||
    typeof createdAt !== 'string'
  ) {
    throw new Error('The server returned an unexpected account response.');
  }

  return { id, name, phone, role, registrationStatus, identityStatus, createdAt };
}
