import { env } from "cloudflare:workers";
export function database() {
  if (!env.DB) throw Error("Database unavailable");
  return env.DB;
}
export function json(data: unknown, status = 200) {
  return Response.json(data, {
    status,
    headers: { "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff" },
  });
}
export async function equalSecret(actual: string, expected: string) {
  if (!actual || !expected) return false;
  const enc = new TextEncoder();
  const [a, b] = await Promise.all(
    [actual, expected].map((v) => crypto.subtle.digest("SHA-256", enc.encode(v))),
  );
  const x = new Uint8Array(a),
    y = new Uint8Array(b);
  let difference = 0;
  for (let i = 0; i < x.length; i++) difference |= x[i] ^ y[i];
  return difference === 0;
}
