import { z } from "zod";
const short = z.string().trim().min(1).max(160);
export function isCalendarDate(v: string): boolean {
  if (!/^\d{2}\/\d{2}\/\d{4}$/.test(v)) return false;
  const [d, m, y] = v.split("/").map(Number);
  if (y < 1 || m < 1 || m > 12) return false;
  const leap = y % 4 === 0 && (y % 100 !== 0 || y % 400 === 0);
  return (
    d >= 1 && d <= [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][m - 1]
  );
}
const session = z
  .object({
    id: z.string().regex(/^\d+$/),
    name: short,
    time: z.string().regex(/^(?:[01]\d|2[0-3]):[0-5]\d$/),
    speaker: z.string().trim().max(160),
    room: z.string().trim().max(160),
    type: z.enum([
      "Workshop",
      "Presentation",
      "Panel Discussion",
      "Networking",
      "Keynote",
      "Others",
    ]),
    description: z.string().trim().max(8000),
  })
  .strict();
const event = z
  .object({
    id: z.string().regex(/^\d+$/),
    name: short,
    date: z.string().refine(isCalendarDate),
    location: z.string().trim().min(1).max(300),
    organiser: short,
    type: z.enum(["Conference", "Workshop", "Seminar", "Social", "Other"]),
    status: z.enum(["Upcoming", "Completed", "Cancelled"]),
    description: z.string().trim().max(8000),
    email: z
      .string()
      .trim()
      .max(254)
      .refine((v) => !v || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v)),
    phone: z
      .string()
      .trim()
      .max(40)
      .refine(
        (v) =>
          !v ||
          (/^\+?[0-9 ()-]+$/.test(v) &&
            v.replace(/\D/g, "").length >= 7 &&
            v.replace(/\D/g, "").length <= 15),
      ),
    sessions: z.array(session).max(200),
  })
  .strict();
export const snapshotSchema = z
  .object({
    datasetId: z.string().regex(/^[a-zA-Z0-9-]{1,80}$/),
    revision: z.number().int().min(0).max(Number.MAX_SAFE_INTEGER),
    events: z.array(event).max(300),
  })
  .strict()
  .superRefine((data, ctx) => {
    const ids = new Set<string>(),
      names = new Set<string>();
    for (const e of data.events) {
      const key = e.name.toLowerCase() + "\0" + e.date;
      if (ids.has(e.id) || names.has(key))
        ctx.addIssue({ code: "custom", message: "Duplicate event" });
      ids.add(e.id);
      names.add(key);
      const sessions = new Set<string>();
      for (const s of e.sessions) {
        if (sessions.has(s.id))
          ctx.addIssue({ code: "custom", message: "Duplicate session" });
        sessions.add(s.id);
      }
    }
  });
export type Snapshot = z.infer<typeof snapshotSchema>;
