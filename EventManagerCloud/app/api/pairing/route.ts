import { env } from "cloudflare:workers";
import { getChatGPTUser } from "@/app/chatgpt-auth";
import { json } from "@/lib/cloud";
export const dynamic = "force-dynamic";
export async function GET(request: Request) {
  if (!(await getChatGPTUser())) return json({ error: "Sign in to pair devices" }, 401);
  if (!env.PAIRING_SERVICE_TOKEN || !env.UPLOAD_TOKEN)
    return json({ error: "Pairing is not configured" }, 503);
  return json({
    url: "https://example.invalid",
    serviceToken: env.PAIRING_SERVICE_TOKEN,
    ...(new URL(request.url).searchParams.get("role") === "admin"
      ? { uploadToken: env.UPLOAD_TOKEN }
      : {}),
  });
}
