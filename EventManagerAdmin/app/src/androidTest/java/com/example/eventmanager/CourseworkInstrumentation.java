package com.example.eventmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.os.Bundle;
import org.json.JSONObject;

/** On-device SQLite checks use an isolated disposable database, never user records. */
public final class CourseworkInstrumentation extends Instrumentation {
  private int checks;
  private final StringBuilder output = new StringBuilder();

  private void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
    output.append("PASS: ").append(message).append('\n');
  }

  private EventRecord event(String name, String date) {
    EventRecord e = new EventRecord();
    e.name = name;
    e.date = date;
    e.location = "Room B204";
    e.organiser = "Computing Society";
    e.description = "Mobile development";
    return e;
  }

  @Override
  public void onCreate(Bundle arguments) {
    super.onCreate(arguments);
    start();
  }

  @Override
  public void onStart() {
    Context context = getTargetContext();
    String file = "qa-" + System.currentTimeMillis() + ".db";
    EventDatabase db = new EventDatabase(context, file);
    Bundle result = new Bundle();
    try {
      check(db.events("", "", "").isEmpty(), "Fresh SQLite database is empty");
      EventRecord first = event("Java Workshop", "04/12/2026");
      db.saveEvent(first);
      EventRecord second = event("Music Social", "05/12/2026");
      db.saveEvent(second);
      check(db.events("", "", "").size() == 2, "Multiple events persist in SQLite");
      check(db.events("JAVA", "", "").size() == 1, "Event name search ignores case");
      check(
          db.events("Mobile", "04/12/2026", "Computing").size() == 1,
          "Description date organiser filters combine");
      check(db.events("' OR 1=1--", "", "").isEmpty(), "Search parameters are not executable SQL");
      check(db.events("%", "", "").isEmpty(), "Percent search is treated as literal text");
      boolean duplicate = false;
      try {
        db.saveEvent(event(" java workshop ", "04/12/2026"));
      } catch (SQLiteConstraintException ex) {
        duplicate = true;
      }
      check(duplicate, "Database rejects duplicate normalised name and date");
      SessionRecord s = new SessionRecord();
      s.eventId = first.id;
      s.name = "Opening keynote";
      s.time = "09:30";
      s.description = "Android introduction";
      db.saveSession(s);
      check(db.event(first.id).sessionCount == 1, "Session count follows event relationship");
      s.name = "Updated keynote";
      s.time = "10:00";
      db.saveSession(s);
      check(
          db.sessions(first.id, "introduction").get(0).time.equals("10:00"),
          "Session edit and description search persist");
      first.status = "Completed";
      first.location = "Room C101";
      db.saveEvent(first);
      long revision = db.revision();
      db.close();
      db = new EventDatabase(context, file);
      check(
          db.event(first.id).status.equals("Completed")
              && db.event(first.id).location.equals("Room C101"),
          "Event edits survive closing and reopening database");
      check(
          db.sessions(first.id, "").size() == 1, "Sessions survive closing and reopening database");
      JSONObject snapshot = db.snapshot("qa-device");
      check(
          snapshot.getJSONArray("events").getJSONObject(0).getJSONArray("sessions").length() == 1,
          "Cloud snapshot includes linked sessions");
      db.deleteSession(s.id);
      check(db.event(first.id).sessionCount == 0, "Deleting session updates event count");
      SessionRecord child = new SessionRecord();
      child.eventId = first.id;
      child.name = "Cascade child";
      child.time = "11:00";
      db.saveSession(child);
      db.deleteEvent(first.id);
      check(
          db.event(first.id) == null && db.sessions(first.id, "").isEmpty(),
          "Deleting event cascades to its sessions");
      check(db.event(second.id) != null, "Cascade deletion preserves other events");
      check(db.revision() > revision, "Local changes advance cloud revision");
      boolean orphan = false;
      try {
        child.id = 0;
        db.saveSession(child);
      } catch (SQLiteConstraintException ex) {
        orphan = true;
      }
      check(orphan, "Foreign key rejects orphan session");
      result.putString("stream", output + "PASS: " + checks + " on-device database checks\n");
      result.putInt("checks", checks);
      finish(Activity.RESULT_OK, result);
    } catch (Throwable failure) {
      result.putString(
          "stream",
          output + "FAIL: " + failure.getClass().getSimpleName() + ": " + failure.getMessage());
      finish(Activity.RESULT_CANCELED, result);
    } finally {
      db.close();
      context.deleteDatabase(file);
    }
  }

}
