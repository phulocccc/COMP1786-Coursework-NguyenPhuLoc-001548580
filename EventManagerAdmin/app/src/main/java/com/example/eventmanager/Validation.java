package com.example.eventmanager;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Shared, independently testable rules for both native projects. */
public final class Validation {
  public static final List<String> EVENT_TYPES =
      Arrays.asList("Conference", "Workshop", "Seminar", "Social", "Other");
  public static final List<String> STATUSES = Arrays.asList("Upcoming", "Completed", "Cancelled");
  public static final List<String> SESSION_TYPES =
      Arrays.asList(
          "Workshop", "Presentation", "Panel Discussion", "Networking", "Keynote", "Others");

  private Validation() {}

  public static boolean date(String value) {
    if (value == null || !value.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}")) return false;
    SimpleDateFormat parser = new SimpleDateFormat("dd/MM/yyyy", Locale.UK);
    parser.setLenient(false);
    ParsePosition position = new ParsePosition(0);
    return parser.parse(value, position) != null && position.getIndex() == value.length();
  }

  public static String iso(String date) {
    if (!date(date)) throw new IllegalArgumentException("Invalid date");
    return date.substring(6) + "-" + date.substring(3, 5) + "-" + date.substring(0, 2);
  }

  public static boolean time(String value) {
    return value != null && value.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]");
  }

  public static boolean email(String value) {
    return value.isEmpty() || value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
  }

  public static boolean phone(String value) {
    if (value.isEmpty()) return true;
    if (!value.matches("\\+?[0-9 ()-]+")) return false;
    int digits = value.replaceAll("[^0-9]", "").length();
    return digits >= 7 && digits <= 15;
  }

  public static String nameKey(String name) {
    return name.trim().toLowerCase(Locale.ROOT);
  }

  public static String csv(String value) {
    String safe = value == null ? "" : value;
    if (safe.matches("^[\\s]*[=+@-].*")) safe = "'" + safe;
    return "\"" + safe.replace("\"", "\"\"") + "\"";
  }
}
