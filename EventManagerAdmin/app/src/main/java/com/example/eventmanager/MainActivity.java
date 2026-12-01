package com.example.eventmanager;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteConstraintException;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** One small native UI shared by two separately installable coursework apps. */
public final class MainActivity extends Activity {
  private static final int NAVY = Color.rgb(22, 45, 69),
      TEAL = Color.rgb(8, 127, 122),
      MUTED = Color.rgb(83, 101, 122);
  private static final int EXPORT_REQUEST = 41;
  private EventDatabase database;
  private SharedPreferences preferences;
  private final ExecutorService uploads = Executors.newSingleThreadExecutor();
  private final Map<String, EditText> inputs = new LinkedHashMap<>();
  private final Map<String, Spinner> choices = new LinkedHashMap<>();
  private LinearLayout page;
  private TextView errorMessage;
  private String screen = "events",
      query = "",
      dateFilter = "",
      organiserFilter = "",
      sessionQuery = "";
  private long eventId, sessionId;
  private boolean syncing;
  private Bundle restoredDraft;
  private ModernBack modernBack;

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    database = new EventDatabase(this);
    preferences = getSharedPreferences("cloud", MODE_PRIVATE);
    if (!preferences.contains("dataset_id"))
      preferences.edit().putString("dataset_id", UUID.randomUUID().toString()).apply();
    if (state != null) {
      screen = state.getString("screen", "events");
      eventId = state.getLong("eventId");
      sessionId = state.getLong("sessionId");
      query = state.getString("query", "");
      dateFilter = state.getString("dateFilter", "");
      organiserFilter = state.getString("organiserFilter", "");
      sessionQuery = state.getString("sessionQuery", "");
      restoredDraft = state.getBundle("draft");
    }
    if (Build.VERSION.SDK_INT >= 33) modernBack = new ModernBack(this, this::navigateBack);
    render();
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private GradientDrawable background(int color, int border) {
    GradientDrawable shape = new GradientDrawable();
    shape.setColor(color);
    shape.setCornerRadius(dp(12));
    if (border != 0) shape.setStroke(dp(1), border);
    return shape;
  }

  private LinearLayout column() {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(LinearLayout.VERTICAL);
    return v;
  }

  private void space(int height) {
    View v = new View(this);
    page.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
  }

  private TextView text(String value, int size, int color, boolean bold) {
    TextView v = new TextView(this);
    v.setText(value);
    v.setTextSize(size);
    v.setTextColor(color);
    if (bold) v.setTypeface(null, Typeface.BOLD);
    v.setPadding(0, dp(5), 0, dp(5));
    page.addView(v, new LinearLayout.LayoutParams(-1, -2));
    return v;
  }

  private void title(String heading, String subtitle) {
    TextView h = text(heading, 29, NAVY, true);
    if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
    if (!subtitle.isEmpty()) text(subtitle, 15, MUTED, false);
    space(10);
  }

  private Button button(String caption, boolean primary, Runnable action) {
    Button b = new Button(this);
    b.setText(caption);
    b.setTextSize(15);
    b.setAllCaps(false);
    b.setMinHeight(dp(50));
    b.setTextColor(primary ? Color.WHITE : TEAL);
    b.setPadding(dp(14), dp(10), dp(14), dp(10));
    b.setBackground(
        background(primary ? TEAL : Color.WHITE, primary ? 0 : Color.rgb(207, 217, 227)));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(10);
    page.addView(b, lp);
    b.setOnClickListener(v -> action.run());
    return b;
  }

  private EditText field(String key, String caption, String initial, int type, boolean multiline) {
    text(caption, 14, NAVY, true);
    EditText input = new EditText(this);
    input.setTextColor(NAVY);
    input.setTextSize(16);
    input.setInputType(type);
    input.setSingleLine(!multiline);
    if (multiline) {
      input.setMinLines(3);
      input.setMaxLines(6);
    }
    input.setMinHeight(dp(52));
    input.setPadding(dp(12), dp(10), dp(12), dp(10));
    input.setBackground(background(Color.WHITE, Color.rgb(207, 217, 227)));
    input.setContentDescription(caption);
    input.setId(0x02000000 | (key.hashCode() & 0x00ffffff));
    input.setText(
        restoredDraft != null && restoredDraft.containsKey(key)
            ? restoredDraft.getString(key)
            : initial);
    page.addView(input, new LinearLayout.LayoutParams(-1, -2));
    inputs.put(key, input);
    space(7);
    return input;
  }

  private EditText field(String key, String caption, String initial) {
    return field(
        key,
        caption,
        initial,
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
        false);
  }

  private Spinner choice(String key, String caption, List<String> values, String initial) {
    text(caption, 14, NAVY, true);
    Spinner spinner = new Spinner(this);
    ArrayAdapter<String> adapter =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinner.setAdapter(adapter);
    spinner.setContentDescription(caption);
    spinner.setMinimumHeight(dp(52));
    spinner.setBackground(background(Color.WHITE, Color.rgb(207, 217, 227)));
    spinner.setPadding(dp(12), 0, dp(12), 0);
    String selected =
        restoredDraft != null && restoredDraft.containsKey(key)
            ? restoredDraft.getString(key)
            : initial;
    int index = values.indexOf(selected);
    spinner.setSelection(Math.max(0, index));
    page.addView(spinner, new LinearLayout.LayoutParams(-1, -2));
    choices.put(key, spinner);
    space(7);
    return spinner;
  }

  private String value(String key) {
    EditText e = inputs.get(key);
    return e == null ? "" : e.getText().toString().trim();
  }

  private String selected(String key) {
    return choices.get(key).getSelectedItem().toString();
  }

  private void errors(List<String> messages) {
    errorMessage.setText(android.text.TextUtils.join("\n", messages));
    errorMessage.setVisibility(messages.isEmpty() ? View.GONE : View.VISIBLE);
    if (!messages.isEmpty()) {
      errorMessage.announceForAccessibility(messages.get(0));
      page.post(() -> ((ScrollView) page.getParent()).smoothScrollTo(0, 0));
    }
  }

  private void show(String next) {
    hideKeyboard();
    screen = next;
    restoredDraft = null;
    render();
  }

  private void render() {
    inputs.clear();
    choices.clear();
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    scroll.setBackgroundColor(Color.rgb(243, 246, 249));
    page = column();
    page.setPadding(dp(20), dp(20), dp(20), dp(28));
    page.setFocusableInTouchMode(true);
    scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
    setContentView(scroll);
    scroll.setOnApplyWindowInsetsListener(
        (v, w) -> {
          if (Build.VERSION.SDK_INT >= 30) {
            Insets i =
                w.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
          } else
            v.setPadding(
                w.getSystemWindowInsetLeft(),
                w.getSystemWindowInsetTop(),
                w.getSystemWindowInsetRight(),
                w.getSystemWindowInsetBottom());
          return w;
        });
    scroll.requestApplyInsets();
    if (!screen.equals("events")) button("‹ Back", false, this::navigateBack);
    errorMessage = text("", 14, Color.rgb(179, 38, 30), false);
    errorMessage.setVisibility(View.GONE);
    switch (screen) {
      case "event":
        eventDetails();
        break;
      case "event-form":
        eventForm();
        break;
      case "session-form":
        sessionForm();
        break;
      case "cloud":
        cloudSettings();
        break;
      default:
        screen = "events";
        eventList();
    }
    if (modernBack != null) modernBack.setEnabled(!screen.equals("events"));
    restoredDraft = null;
  }

  private void eventList() {
    title(
        BuildConfig.ADMIN ? "Event Manager Admin" : "Event Manager SQLite",
        BuildConfig.ADMIN
            ? "Plan events, manage sessions and publish to cloud."
            : "Logbook Exercise 3 · saved on this device");
    button(
        "+ Add event",
        true,
        () -> {
          eventId = 0;
          show("event-form");
        });
    if (BuildConfig.ADMIN) {
      button("Cloud & upload", false, () -> show("cloud"));
      field("search", "Name or description", query);
      field(
          "searchDate",
          "Date filter (DD/MM/YYYY, optional)",
          dateFilter,
          InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE,
          false);
      field("searchOrganiser", "Organiser filter (optional)", organiserFilter);
      button(
          "Search events",
          true,
          () -> {
            String d = value("searchDate");
            if (!d.isEmpty() && !Validation.date(d)) {
              errors(
                  java.util.Collections.singletonList(
                      "Enter a real filter date in DD/MM/YYYY format."));
              return;
            }
            query = value("search");
            dateFilter = d;
            organiserFilter = value("searchOrganiser");
            show("events");
          });
      if (!query.isEmpty() || !dateFilter.isEmpty() || !organiserFilter.isEmpty())
        button(
            "Clear filters",
            false,
            () -> {
              query = "";
              dateFilter = "";
              organiserFilter = "";
              show("events");
            });
    }
    List<EventRecord> events = database.events(query, dateFilter, organiserFilter);
    space(14);
    text(events.size() + (events.size() == 1 ? " event" : " events"), 16, NAVY, true);
    if (events.isEmpty())
      text(
          query.isEmpty() && dateFilter.isEmpty() && organiserFilter.isEmpty()
              ? "No events yet. Add your first event above."
              : "No matching events. Try different search criteria.",
          16,
          MUTED,
          false);
    for (EventRecord event : events) {
      LinearLayout parent = page;
      LinearLayout card = column();
      card.setPadding(dp(16), dp(12), dp(16), dp(16));
      card.setBackground(background(Color.WHITE, Color.rgb(226, 232, 238)));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.topMargin = dp(12);
      parent.addView(card, lp);
      page = card;
      text(event.type + "  ·  " + event.status, 13, TEAL, true);
      text(event.name, 21, NAVY, true);
      text(
          "Date: "
              + event.date
              + "\nLocation: "
              + event.location
              + "\nOrganiser: "
              + event.organiser,
          15,
          MUTED,
          false);
      if (BuildConfig.ADMIN)
        text(
            event.sessionCount + (event.sessionCount == 1 ? " session" : " sessions"),
            14,
            TEAL,
            true);
      button(
          "Open event #" + event.id,
          false,
          () -> {
            eventId = event.id;
            sessionQuery = "";
            show("event");
          });
      page = parent;
    }
  }

  private void eventDetails() {
    EventRecord event = database.event(eventId);
    if (event == null) {
      screen = "events";
      eventList();
      return;
    }
    title(event.name, event.type + " · " + event.status);
    text(
        "Date: " + event.date + "\nLocation: " + event.location + "\nOrganiser: " + event.organiser,
        16,
        MUTED,
        false);
    if (BuildConfig.ADMIN) {
      if (!event.description.isEmpty()) text(event.description, 16, NAVY, false);
      if (!event.email.isEmpty()) text("Email: " + event.email, 15, MUTED, false);
      if (!event.phone.isEmpty()) text("Phone: " + event.phone, 15, MUTED, false);
    }
    button("Edit event", true, () -> show("event-form"));
    button(
        "Delete event",
        false,
        () ->
            new AlertDialog.Builder(this)
                .setTitle("Delete this event?")
                .setMessage(
                    BuildConfig.ADMIN
                        ? "This event and all its sessions will be deleted from this device. Upload"
                              + " afterwards to update the cloud."
                        : "This event will be permanently removed from this device.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                    "Delete",
                    (d, w) -> {
                      database.deleteEvent(eventId);
                      show("events");
                      afterChange();
                    })
                .show());
    if (!BuildConfig.ADMIN) return;
    space(20);
    text("Sessions · " + event.sessionCount, 22, NAVY, true);
    button(
        "+ Add session",
        true,
        () -> {
          sessionId = 0;
          show("session-form");
        });
    button("Export schedule CSV", false, this::exportSchedule);
    field("sessionSearch", "Session name or description", sessionQuery);
    button(
        "Search sessions",
        false,
        () -> {
          sessionQuery = value("sessionSearch");
          show("event");
        });
    if (!sessionQuery.isEmpty())
      button(
          "Clear session search",
          false,
          () -> {
            sessionQuery = "";
            show("event");
          });
    List<SessionRecord> sessions = database.sessions(eventId, sessionQuery);
    if (sessions.isEmpty())
      text(sessionQuery.isEmpty() ? "No sessions yet." : "No matching sessions.", 16, MUTED, false);
    for (SessionRecord session : sessions) {
      space(12);
      text(session.time + " · " + session.name, 20, NAVY, true);
      text("Session #" + session.id + " · " + session.type, 14, TEAL, true);
      if (!session.speaker.isEmpty()) text("Speaker: " + session.speaker, 15, MUTED, false);
      if (!session.room.isEmpty()) text("Room: " + session.room, 15, MUTED, false);
      if (!session.description.isEmpty()) text(session.description, 15, MUTED, false);
      button(
          "Edit session #" + session.id,
          false,
          () -> {
            sessionId = session.id;
            show("session-form");
          });
      button(
          "Delete session #" + session.id,
          false,
          () ->
              new AlertDialog.Builder(this)
                  .setTitle("Delete session?")
                  .setMessage(session.name)
                  .setNegativeButton("Cancel", null)
                  .setPositiveButton(
                      "Delete",
                      (d, w) -> {
                        database.deleteSession(session.id);
                        show("event");
                        afterChange();
                      })
                  .show());
    }
  }

  private void eventForm() {
    EventRecord e = eventId == 0 ? new EventRecord() : database.event(eventId);
    if (e == null) {
      screen = "events";
      eventList();
      return;
    }
    title(eventId == 0 ? "Add event" : "Edit event", "Fields marked * are required.");
    field("name", "Event name *", e.name);
    field(
        "date",
        "Event date * (DD/MM/YYYY)",
        e.date,
        InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE,
        false);
    button(
        "Choose event date",
        false,
        () -> {
          Calendar c = Calendar.getInstance();
          String value = value("date");
          if (Validation.date(value)) {
            c.set(
                Integer.parseInt(value.substring(6)),
                Integer.parseInt(value.substring(3, 5)) - 1,
                Integer.parseInt(value.substring(0, 2)));
          }
          new DatePickerDialog(
                  this,
                  (v, y, m, d) ->
                      inputs
                          .get("date")
                          .setText(String.format(Locale.UK, "%02d/%02d/%04d", d, m + 1, y)),
                  c.get(Calendar.YEAR),
                  c.get(Calendar.MONTH),
                  c.get(Calendar.DAY_OF_MONTH))
              .show();
        });
    field("location", "Location *", e.location);
    field("organiser", "Organiser *", e.organiser);
    choice("type", "Event type *", Validation.EVENT_TYPES, e.type);
    choice("status", "Event status *", Validation.STATUSES, e.status);
    if (BuildConfig.ADMIN) {
      field(
          "description",
          "Description (optional)",
          e.description,
          InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
          true);
      field(
          "email",
          "Contact email (optional)",
          e.email,
          InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
          false);
      field("phone", "Contact phone (optional)", e.phone, InputType.TYPE_CLASS_PHONE, false);
    }
    button(BuildConfig.ADMIN ? "Review event" : "Save event", true, this::reviewEvent);
    button("Cancel", false, this::cancelEditor);
  }

  private void reviewEvent() {
    EventRecord e = new EventRecord();
    e.id = eventId;
    e.name = value("name");
    e.date = value("date");
    e.location = value("location");
    e.organiser = value("organiser");
    e.type = selected("type");
    e.status = selected("status");
    e.description = value("description");
    e.email = value("email");
    e.phone = value("phone");
    ArrayList<String> messages = new ArrayList<>();
    if (e.name.isEmpty()) messages.add("Please enter the event name.");
    if (!Validation.date(e.date)) messages.add("Enter a real date in DD/MM/YYYY format.");
    if (e.location.isEmpty()) messages.add("Please enter the location.");
    if (e.organiser.isEmpty()) messages.add("Please enter the organiser.");
    if (!Validation.email(e.email))
      messages.add("Please enter a valid contact email, or leave it blank.");
    if (!Validation.phone(e.phone))
      messages.add("Contact phone must contain 7–15 digits, or be blank.");
    if (messages.isEmpty() && database.duplicate(e))
      messages.add("An event with the same name and date already exists.");
    errors(messages);
    if (!messages.isEmpty()) return;
    if (BuildConfig.ADMIN) {
      String details =
          e.name
              + "\n"
              + e.date
              + "\n"
              + e.location
              + "\nOrganiser: "
              + e.organiser
              + "\n"
              + e.type
              + " · "
              + e.status;
      if (!e.description.isEmpty()) details += "\n\n" + e.description;
      if (!e.email.isEmpty()) details += "\nEmail: " + e.email;
      if (!e.phone.isEmpty()) details += "\nPhone: " + e.phone;
      new AlertDialog.Builder(this)
          .setTitle("Confirm event details")
          .setMessage(details)
          .setNegativeButton("Back to edit", null)
          .setPositiveButton("Confirm & save", (d, w) -> saveEvent(e))
          .show();
    } else saveEvent(e);
  }

  private void saveEvent(EventRecord e) {
    try {
      eventId = database.saveEvent(e);
      show("event");
      toast("Event saved");
      afterChange();
    } catch (SQLiteConstraintException ex) {
      errors(
          java.util.Collections.singletonList(
              "An event with the same name and date already exists."));
    } catch (Exception ex) {
      errors(java.util.Collections.singletonList("Unable to save this event. Please try again."));
    }
  }

  private void sessionForm() {
    if (!BuildConfig.ADMIN) {
      show("events");
      return;
    }
    SessionRecord s = sessionId == 0 ? new SessionRecord() : database.session(eventId, sessionId);
    if (s == null) {
      show("event");
      return;
    }
    title(
        sessionId == 0 ? "Add session" : "Edit session",
        "Session ID is generated automatically when saved.");
    field("sessionName", "Session name *", s.name);
    field(
        "time",
        "Time * (HH:mm)",
        s.time,
        InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_TIME,
        false);
    button(
        "Choose time",
        false,
        () -> {
          Calendar c = Calendar.getInstance();
          new TimePickerDialog(
                  this,
                  (v, h, m) ->
                      inputs.get("time").setText(String.format(Locale.UK, "%02d:%02d", h, m)),
                  c.get(Calendar.HOUR_OF_DAY),
                  c.get(Calendar.MINUTE),
                  true)
              .show();
        });
    field("speaker", "Speaker (optional)", s.speaker);
    field("room", "Room (optional)", s.room);
    choice("sessionType", "Session type *", Validation.SESSION_TYPES, s.type);
    field(
        "sessionDescription",
        "Session description (optional)",
        s.description,
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE,
        true);
    button(
        "Save session",
        true,
        () -> {
          ArrayList<String> messages = new ArrayList<>();
          if (value("sessionName").isEmpty()) messages.add("Please enter the session name.");
          if (!Validation.time(value("time")))
            messages.add("Enter a real time in HH:mm format (00:00–23:59).");
          errors(messages);
          if (!messages.isEmpty()) return;
          s.id = sessionId;
          s.eventId = eventId;
          s.name = value("sessionName");
          s.time = value("time");
          s.speaker = value("speaker");
          s.room = value("room");
          s.type = selected("sessionType");
          s.description = value("sessionDescription");
          try {
            database.saveSession(s);
            show("event");
            toast("Session saved");
            afterChange();
          } catch (Exception ex) {
            errors(
                java.util.Collections.singletonList(
                    "Unable to save session. Check that the event still exists."));
          }
        });
    button("Cancel", false, this::cancelEditor);
  }

  private void cloudSettings() {
    title("Cloud & upload", "Publish all events and their sessions together.");
    text(
        "1. Open the private cloud setup page.\n"
            + "2. Copy Admin device setup.\n"
            + "3. Paste it below and pair this device.",
        15,
        MUTED,
        false);
    button(
        "Open cloud setup page",
        false,
        () ->
            startActivity(
                new Intent(
                    Intent.ACTION_VIEW, android.net.Uri.parse(getString(R.string.cloud_url)))));
    field(
        "pairing",
        "Device setup",
        "",
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
        false);
    button(
        "Pair this device",
        false,
        () -> {
          try {
            JSONObject config = new JSONObject(value("pairing"));
            String url = config.getString("url");
            java.net.URL parsed = new java.net.URL(url);
            if (!"https".equals(parsed.getProtocol())
                || parsed.getUserInfo() != null
                || !parsed.getPath().matches("/?")) throw new IllegalArgumentException();
            String service = config.getString("serviceToken"),
                upload = config.getString("uploadToken");
            if (service.isEmpty() || upload.isEmpty()) throw new IllegalArgumentException();
            preferences
                .edit()
                .putString("url", url)
                .putString("service_token", service)
                .putString("upload_token", upload)
                .apply();
            show("cloud");
            toast("Device paired");
          } catch (Exception ex) {
            errors(
                java.util.Collections.singletonList(
                    "Paste the complete Admin device setup from the cloud page."));
          }
        });
    boolean paired = preferences.contains("upload_token");
    text(paired ? "Device paired ✓" : "Device not paired", 16, TEAL, true);
    if (paired) text(preferences.getString("url", ""), 13, MUTED, false);
    long synced = preferences.getLong("synced_revision", -1), revision = database.revision();
    text(
        synced == revision
            ? "All current local changes have been uploaded."
            : "Local changes are waiting to be uploaded.",
        15,
        MUTED,
        false);
    text("Last upload: " + preferences.getString("last_sync", "Never"), 14, MUTED, false);
    CheckBox auto = new CheckBox(this);
    auto.setText("Upload automatically after changes");
    auto.setTextColor(NAVY);
    auto.setMinHeight(dp(48));
    auto.setChecked(preferences.getBoolean("auto_sync", false));
    page.addView(auto);
    auto.setOnCheckedChangeListener(
        (v, checked) -> preferences.edit().putBoolean("auto_sync", checked).apply());
    Button upload =
        button(syncing ? "Uploading…" : "Upload all events", true, () -> syncCloud(true));
    upload.setEnabled(paired && !syncing);
    text(
        "Uploads run in the background. Local changes and deletions replace this device’s previous"
            + " cloud snapshot.",
        14,
        MUTED,
        false);
  }

  private void afterChange() {
    if (BuildConfig.ADMIN && preferences.getBoolean("auto_sync", false)) syncCloud(false);
  }

  private void syncCloud(boolean manual) {
    if (syncing) {
      toast("An upload is already in progress");
      return;
    }
    if (!preferences.contains("upload_token")) {
      if (manual) toast("Pair this device first");
      return;
    }
    syncing = true;
    String url = preferences.getString("url", ""),
        service = preferences.getString("service_token", ""),
        key = preferences.getString("upload_token", "");
    if (screen.equals("cloud")) render();
    uploads.execute(
        () -> {
          try {
            JSONObject snapshot = database.snapshot(preferences.getString("dataset_id", ""));
            long revision = snapshot.getLong("revision");
            CloudClient.upload(getApplicationContext(), url, service, key, snapshot);
            preferences
                .edit()
                .putLong("synced_revision", revision)
                .putString(
                    "last_sync",
                    new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.UK).format(new Date()))
                .apply();
            runOnUiThread(
                () -> {
                  syncing = false;
                  if (!isDestroyed()) {
                    if (screen.equals("cloud")) render();
                    toast("Cloud upload complete");
                    if (preferences.getBoolean("auto_sync", false)
                        && database.revision() > revision) syncCloud(false);
                  }
                });
          } catch (Exception ex) {
            String message = ex.getMessage();
            runOnUiThread(
                () -> {
                  syncing = false;
                  if (!isDestroyed()) {
                    if (screen.equals("cloud")) render();
                    new AlertDialog.Builder(this)
                        .setTitle("Upload not completed")
                        .setMessage(
                            message == null
                                ? "Unable to connect. Your local data is safe."
                                : message)
                        .setPositiveButton("OK", null)
                        .show();
                  }
                });
          }
        });
  }

  private void exportSchedule() {
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("text/csv");
    intent.putExtra(Intent.EXTRA_TITLE, "event-" + eventId + "-schedule.csv");
    startActivityForResult(intent, EXPORT_REQUEST);
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != EXPORT_REQUEST || result != RESULT_OK || data == null || data.getData() == null)
      return;
    try {
      EventRecord e = database.event(eventId);
      if (e == null) throw new IllegalStateException();
      StringBuilder csv =
          new StringBuilder("Event,Date,Session ID,Session,Time,Type,Speaker,Room,Description\r\n");
      for (SessionRecord s : database.sessions(eventId, "")) {
        String[] values = {
          e.name,
          e.date,
          String.valueOf(s.id),
          s.name,
          s.time,
          s.type,
          s.speaker,
          s.room,
          s.description
        };
        for (int i = 0; i < values.length; i++) {
          if (i > 0) csv.append(',');
          csv.append(Validation.csv(values[i]));
        }
        csv.append("\r\n");
      }
      try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
        if (out == null) throw new IllegalStateException();
        out.write(csv.toString().getBytes(StandardCharsets.UTF_8));
      }
      toast("Schedule exported");
    } catch (Exception ex) {
      toast("Unable to export schedule");
    }
  }

  private void cancelEditor() {
    new AlertDialog.Builder(this)
        .setTitle("Discard unsaved changes?")
        .setMessage("Your saved records will be kept.")
        .setNegativeButton("Keep editing", null)
        .setPositiveButton(
            "Discard",
            (d, w) -> show(screen.equals("session-form") || eventId != 0 ? "event" : "events"))
        .show();
  }

  private void navigateBack() {
    if (screen.equals("event-form") || screen.equals("session-form")) cancelEditor();
    else if (!screen.equals("events")) show("events");
    else finish();
  }

  private void hideKeyboard() {
    View focus = getCurrentFocus();
    if (focus != null)
      ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(focus.getWindowToken(), 0);
  }

  private void toast(String value) {
    Toast.makeText(this, value, Toast.LENGTH_LONG).show();
  }

  @Override
  public void onBackPressed() {
    navigateBack();
  }

  @Override
  protected void onSaveInstanceState(Bundle state) {
    state.putString("screen", screen);
    state.putLong("eventId", eventId);
    state.putLong("sessionId", sessionId);
    state.putString("query", query);
    state.putString("dateFilter", dateFilter);
    state.putString("organiserFilter", organiserFilter);
    state.putString("sessionQuery", sessionQuery);
    Bundle draft = new Bundle();
    for (Map.Entry<String, EditText> e : inputs.entrySet())
      draft.putString(e.getKey(), e.getValue().getText().toString());
    for (Map.Entry<String, Spinner> e : choices.entrySet())
      draft.putString(e.getKey(), e.getValue().getSelectedItem().toString());
    state.putBundle("draft", draft);
    super.onSaveInstanceState(state);
  }

  @Override
  protected void onDestroy() {
    if (modernBack != null) modernBack.setEnabled(false);
    uploads.shutdown();
    super.onDestroy();
  }

  @TargetApi(33)
  private static final class ModernBack {
    final OnBackInvokedDispatcher dispatcher;
    final OnBackInvokedCallback callback;
    boolean enabled;

    ModernBack(Activity activity, Runnable action) {
      dispatcher = activity.getOnBackInvokedDispatcher();
      callback = action::run;
    }

    void setEnabled(boolean value) {
      if (value == enabled) return;
      enabled = value;
      if (value)
        dispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
      else dispatcher.unregisterOnBackInvokedCallback(callback);
    }
  }
}
