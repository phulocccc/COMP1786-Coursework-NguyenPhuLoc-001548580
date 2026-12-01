import { database, json } from "@/lib/cloud";
import type { Snapshot } from "@/lib/protocol";
export const dynamic = "force-dynamic";
export async function GET() {
  try {
    const rows = await database()
      .prepare(
        "SELECT dataset_id,payload,updated_at FROM snapshots ORDER BY updated_at DESC LIMIT 50",
      )
      .all<{ dataset_id: string; payload: string; updated_at: string }>();
    const events = rows.results.flatMap((row) => {
      const snapshot = JSON.parse(row.payload) as Snapshot;
      return snapshot.events.map((e) => ({
        ...e,
        id: row.dataset_id + ":" + e.id,
        updatedAt: row.updated_at,
      }));
    });
    events.sort((a, b) =>
      a.date
        .split("/")
        .reverse()
        .join("")
        .localeCompare(b.date.split("/").reverse().join("")),
    );
    return json({ events, updatedAt: rows.results[0]?.updated_at ?? null });
  } catch {
    return json({ error: "Cloud storage temporarily unavailable" }, 503);
  }
}
