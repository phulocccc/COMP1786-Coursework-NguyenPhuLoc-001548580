import { env } from "cloudflare:workers";
import { database, equalSecret, json } from "@/lib/cloud";
import { snapshotSchema } from "@/lib/protocol";
export const dynamic = "force-dynamic";
export async function PUT(request: Request) {
  if (
    !(await equalSecret(
      request.headers.get("X-Admin-Token") ?? "",
      env.UPLOAD_TOKEN ?? "",
    ))
  )
    return json({ error: "Admin access required" }, 403);
  if (Number(request.headers.get("Content-Length") ?? 0) > 1000000)
    return json({ error: "Payload too large" }, 413);
  try {
    const body = await request.text();
    if (new TextEncoder().encode(body).length > 1000000)
      return json({ error: "Payload too large" }, 413);
    const parsed = snapshotSchema.safeParse(JSON.parse(body));
    if (!parsed.success) return json({ error: "Invalid event snapshot" }, 400);
    const data = parsed.data;
    const current = await database()
      .prepare("SELECT revision FROM snapshots WHERE dataset_id=?")
      .bind(data.datasetId)
      .first<{ revision: number }>();
    if (current && current.revision > data.revision)
      return json({ error: "Stale revision" }, 409);
    const now = new Date().toISOString();
    await database()
      .prepare(
        "INSERT INTO snapshots(dataset_id,payload,revision,updated_at) VALUES(?,?,?,?) ON CONFLICT(dataset_id) DO UPDATE SET payload=excluded.payload,revision=excluded.revision,updated_at=excluded.updated_at WHERE snapshots.revision<=excluded.revision",
      )
      .bind(data.datasetId, JSON.stringify(data), data.revision, now)
      .run();
    return json({
      ok: true,
      eventCount: data.events.length,
      revision: data.revision,
      updatedAt: now,
    });
  } catch (error) {
    return json(
      {
        error:
          error instanceof SyntaxError
            ? "Invalid JSON"
            : "Cloud storage temporarily unavailable",
      },
      error instanceof SyntaxError ? 400 : 503,
    );
  }
}
