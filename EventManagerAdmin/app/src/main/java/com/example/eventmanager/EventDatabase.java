package com.example.eventmanager;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** SQLite owns persistence and event/session referential integrity. No destructive upgrades. */
public final class EventDatabase extends SQLiteOpenHelper {
  public EventDatabase(Context context) {
    this(context, "event_manager.db");
  }

  EventDatabase(Context context, String databaseName) {
    super(context, databaseName, null, 1);
  }

  @Override
  public void onConfigure(SQLiteDatabase db) {
    db.setForeignKeyConstraintsEnabled(true);
  }

  @Override
  public void onCreate(SQLiteDatabase db) {
    db.execSQL(
        "CREATE TABLE events (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,name_key"
            + " TEXT NOT NULL,date TEXT NOT NULL,date_iso TEXT NOT NULL,location TEXT NOT"
            + " NULL,organiser TEXT NOT NULL,type TEXT NOT NULL,status TEXT NOT NULL,description"
            + " TEXT NOT NULL DEFAULT '',email TEXT NOT NULL DEFAULT '',phone TEXT NOT NULL DEFAULT"
            + " '',UNIQUE(name_key,date_iso))");
    db.execSQL(
        "CREATE TABLE sessions (_id INTEGER PRIMARY KEY AUTOINCREMENT,event_id INTEGER NOT NULL"
            + " REFERENCES events(_id) ON DELETE CASCADE,name TEXT NOT NULL,time TEXT NOT"
            + " NULL,speaker TEXT NOT NULL DEFAULT '',room TEXT NOT NULL DEFAULT '',type TEXT NOT"
            + " NULL,description TEXT NOT NULL DEFAULT '')");
    db.execSQL("CREATE INDEX sessions_event ON sessions(event_id)");
    db.execSQL(
        "CREATE TABLE metadata (id INTEGER PRIMARY KEY CHECK(id=1),revision INTEGER NOT NULL)");
    db.execSQL("INSERT INTO metadata VALUES(1,0)");
  }

  @Override
  public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    throw new IllegalStateException(
        "A non-destructive migration is required for this database version.");
  }

  private void changed(SQLiteDatabase db) {
    db.execSQL("UPDATE metadata SET revision=revision+1 WHERE id=1");
  }

  public long revision() {
    try (Cursor c =
        getReadableDatabase().rawQuery("SELECT revision FROM metadata WHERE id=1", null)) {
      c.moveToFirst();
      return c.getLong(0);
    }
  }

  public boolean duplicate(EventRecord event) {
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT _id FROM events WHERE name_key=? AND date_iso=? AND _id<>?",
                new String[] {
                  Validation.nameKey(event.name),
                  Validation.iso(event.date),
                  String.valueOf(event.id)
                })) {
      return c.moveToFirst();
    }
  }

  public long saveEvent(EventRecord event) {
    SQLiteDatabase db = getWritableDatabase();
    ContentValues values = new ContentValues();
    values.put("name", event.name);
    values.put("name_key", Validation.nameKey(event.name));
    values.put("date", event.date);
    values.put("date_iso", Validation.iso(event.date));
    values.put("location", event.location);
    values.put("organiser", event.organiser);
    values.put("type", event.type);
    values.put("status", event.status);
    values.put("description", event.description);
    values.put("email", event.email);
    values.put("phone", event.phone);
    db.beginTransaction();
    try {
      if (event.id == 0) event.id = db.insertOrThrow("events", null, values);
      else if (db.update("events", values, "_id=?", new String[] {String.valueOf(event.id)}) != 1)
        throw new IllegalStateException("This event no longer exists.");
      changed(db);
      db.setTransactionSuccessful();
      return event.id;
    } finally {
      db.endTransaction();
    }
  }

  public void deleteEvent(long id) {
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try {
      if (db.delete("events", "_id=?", new String[] {String.valueOf(id)}) > 0) changed(db);
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  public List<EventRecord> events(String query, String date, String organiser) {
    String where = "1=1";
    ArrayList<String> args = new ArrayList<>();
    // instr treats user-supplied % and _ as literal text rather than SQL wildcards.
    if (!query.isEmpty()) {
      where += " AND (instr(lower(e.name),lower(?))>0 OR instr(lower(e.description),lower(?))>0)";
      args.add(query);
      args.add(query);
    }
    if (!date.isEmpty()) {
      where += " AND e.date=?";
      args.add(date);
    }
    if (!organiser.isEmpty()) {
      where += " AND instr(lower(e.organiser),lower(?))>0";
      args.add(organiser);
    }
    ArrayList<EventRecord> result = new ArrayList<>();
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT e.*,(SELECT COUNT(*) FROM sessions s WHERE s.event_id=e._id) AS"
                    + " session_count FROM events e WHERE "
                    + where
                    + " ORDER BY e.date_iso,e._id",
                args.toArray(new String[0]))) {
      while (c.moveToNext()) result.add(event(c));
    }
    return result;
  }

  public EventRecord event(long id) {
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT e.*,(SELECT COUNT(*) FROM sessions s WHERE s.event_id=e._id) AS"
                    + " session_count FROM events e WHERE e._id=?",
                new String[] {String.valueOf(id)})) {
      return c.moveToFirst() ? event(c) : null;
    }
  }

  private String string(Cursor c, String column) {
    return c.getString(c.getColumnIndexOrThrow(column));
  }

  private EventRecord event(Cursor c) {
    EventRecord e = new EventRecord();
    e.id = c.getLong(c.getColumnIndexOrThrow("_id"));
    e.name = string(c, "name");
    e.date = string(c, "date");
    e.location = string(c, "location");
    e.organiser = string(c, "organiser");
    e.type = string(c, "type");
    e.status = string(c, "status");
    e.description = string(c, "description");
    e.email = string(c, "email");
    e.phone = string(c, "phone");
    e.sessionCount = c.getInt(c.getColumnIndexOrThrow("session_count"));
    return e;
  }

  public List<SessionRecord> sessions(long eventId, String query) {
    ArrayList<SessionRecord> result = new ArrayList<>();
    try (Cursor c =
        getReadableDatabase()
            .rawQuery(
                "SELECT * FROM sessions WHERE event_id=? AND (instr(lower(name),lower(?))>0 OR"
                    + " instr(lower(description),lower(?))>0) ORDER BY time,_id",
                new String[] {String.valueOf(eventId), query, query})) {
      while (c.moveToNext()) {
        SessionRecord s = new SessionRecord();
        s.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        s.eventId = eventId;
        s.name = string(c, "name");
        s.time = string(c, "time");
        s.speaker = string(c, "speaker");
        s.room = string(c, "room");
        s.type = string(c, "type");
        s.description = string(c, "description");
        result.add(s);
      }
    }
    return result;
  }

  public SessionRecord session(long eventId, long id) {
    for (SessionRecord s : sessions(eventId, "")) if (s.id == id) return s;
    return null;
  }

  public long saveSession(SessionRecord session) {
    ContentValues v = new ContentValues();
    v.put("event_id", session.eventId);
    v.put("name", session.name);
    v.put("time", session.time);
    v.put("speaker", session.speaker);
    v.put("room", session.room);
    v.put("type", session.type);
    v.put("description", session.description);
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try {
      if (session.id == 0) session.id = db.insertOrThrow("sessions", null, v);
      else if (db.update(
              "sessions",
              v,
              "_id=? AND event_id=?",
              new String[] {String.valueOf(session.id), String.valueOf(session.eventId)})
          != 1) throw new IllegalStateException("This session no longer exists.");
      changed(db);
      db.setTransactionSuccessful();
      return session.id;
    } finally {
      db.endTransaction();
    }
  }

  public void deleteSession(long id) {
    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();
    try {
      if (db.delete("sessions", "_id=?", new String[] {String.valueOf(id)}) > 0) changed(db);
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
  }

  public synchronized JSONObject snapshot(String datasetId) throws JSONException {
    SQLiteDatabase db = getReadableDatabase();
    db.beginTransaction();
    try {
      JSONObject root = new JSONObject();
      root.put("datasetId", datasetId);
      root.put("revision", revision());
      JSONArray events = new JSONArray();
      for (EventRecord e : events("", "", "")) {
        JSONObject row = new JSONObject();
        row.put("id", String.valueOf(e.id));
        row.put("name", e.name);
        row.put("date", e.date);
        row.put("location", e.location);
        row.put("organiser", e.organiser);
        row.put("type", e.type);
        row.put("status", e.status);
        row.put("description", e.description);
        row.put("email", e.email);
        row.put("phone", e.phone);
        JSONArray sessions = new JSONArray();
        for (SessionRecord s : sessions(e.id, "")) {
          JSONObject child = new JSONObject();
          child.put("id", String.valueOf(s.id));
          child.put("name", s.name);
          child.put("time", s.time);
          child.put("speaker", s.speaker);
          child.put("room", s.room);
          child.put("type", s.type);
          child.put("description", s.description);
          sessions.put(child);
        }
        row.put("sessions", sessions);
        events.put(row);
      }
      root.put("events", events);
      db.setTransactionSuccessful();
      return root;
    } finally {
      db.endTransaction();
    }
  }
}
