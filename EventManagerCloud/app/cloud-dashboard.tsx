"use client";
import { useEffect, useState } from "react";
type Event = {
  id: string;
  name: string;
  date: string;
  location: string;
  organiser: string;
  type: string;
  status: string;
  sessions: unknown[];
};
export default function CloudDashboard() {
  const [events, setEvents] = useState<Event[]>([]),
    [status, setStatus] = useState("Loading cloud data…"),
    [notice, setNotice] = useState("");
  async function refresh() {
    try {
      const r = await fetch("/api/events");
      if (!r.ok) throw Error();
      const d = (await r.json()) as { events: Event[]; updatedAt: string | null };
      setEvents(d.events);
      setStatus(
        d.updatedAt
          ? "Last upload " + new Date(d.updatedAt).toLocaleString()
          : "Ready for the first Admin upload",
      );
    } catch {
      setStatus("Unable to read cloud data. Please refresh.");
    }
  }
  useEffect(() => {
    // The initial request intentionally updates this client dashboard after mounting.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void refresh();
  }, []);
  async function pair(role: "admin" | "user") {
    try {
      const r = await fetch("/api/pairing?role=" + role);
      if (!r.ok) throw Error();
      const config = await r.json();
      await navigator.clipboard.writeText(JSON.stringify(config));
      setNotice(
        (role === "admin" ? "Admin" : "User") +
          " setup copied. Paste it in the app. Keep it private.",
      );
    } catch {
      setNotice("Could not copy setup. Confirm sign-in and allow clipboard access.");
    }
  }
  return (
    <main>
      <header>
        <span className="mark">E</span>
        <span>
          Event Manager<span className="private">PRIVATE CLOUD</span>
        </span>
      </header>
      <section className="intro">
        <p className="eyebrow">COMP1786 · MOBILE APPLICATIONS</p>
        <h1>
          One place for your
          <br />
          events and sessions.
        </h1>
        <p className="lead">
          Pair your Java Admin and Flutter User apps, then publish your event schedule
          from the Admin app.
        </p>
      </section>
      <section className="setup">
        <div>
          <p className="step">01 · CONNECT YOUR DEVICES</p>
          <h2>Pair once. Upload when ready.</h2>
          <p>
            Copy the correct setup below. In the mobile app, open Cloud settings, paste
            the setup and save. Admin devices can publish; User devices can only read.
          </p>
          <div className="actions">
            <button onClick={() => pair("admin")}>Copy Admin device setup</button>
            <button className="secondary" onClick={() => pair("user")}>
              Copy User device setup
            </button>
          </div>
          <p role="status" className="notice">
            {notice}
          </p>
        </div>
        <aside>
          <strong>Your workflow</strong>
          <ol>
            <li>Create events and sessions in Admin.</li>
            <li>Tap Upload all events.</li>
            <li>Refresh the Flutter User app.</li>
          </ol>
          <p>
            Pairing values grant device access. Keep them out of screenshots and submitted
            source code.
          </p>
        </aside>
      </section>
      <section className="catalog">
        <div className="catalog-heading">
          <div>
            <p className="step">02 · VERIFY YOUR UPLOAD</p>
            <h2>
              {events.length} cloud {events.length === 1 ? "event" : "events"}
            </h2>
            <p>{status}</p>
          </div>
          <button className="secondary" onClick={refresh}>
            Refresh
          </button>
        </div>
        {events.length === 0 ? (
          <p className="empty">
            No uploaded events yet. Local Admin records remain on your device until
            uploaded.
          </p>
        ) : (
          <div className="events">
            {events.map((e) => (
              <article key={e.id}>
                <div className="badges">
                  <span>{e.type}</span>
                  <span>{e.status}</span>
                </div>
                <h3>{e.name}</h3>
                <p>
                  {e.date} · {e.location}
                </p>
                <p>Organised by {e.organiser}</p>
                <strong>{e.sessions.length} sessions</strong>
              </article>
            ))}
          </div>
        )}
      </section>
      <footer>Event Manager · Java native Admin · Flutter User · Cloud database</footer>
    </main>
  );
}
