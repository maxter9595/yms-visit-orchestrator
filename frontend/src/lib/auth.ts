'use client';

let cachedToken: string | null = null;

/**
 * Demo auto-login. Override via NEXT_PUBLIC_USERNAME / NEXT_PUBLIC_PASSWORD
 * (default: viewer / viewer).
 */
export async function login(): Promise<string> {
  if (cachedToken) return cachedToken;
  const username = process.env.NEXT_PUBLIC_USERNAME || 'viewer';
  const password = process.env.NEXT_PUBLIC_PASSWORD || 'viewer';
  const res = await fetch('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  });
  if (!res.ok) throw new Error(`Login failed: HTTP ${res.status}`);
  const data = (await res.json()) as { accessToken: string };
  cachedToken = data.accessToken;
  return cachedToken;
}
