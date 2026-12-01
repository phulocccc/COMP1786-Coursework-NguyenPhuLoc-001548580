class SessionItem {
  final String id, name, time, speaker, room, type, description;
  SessionItem.fromJson(Map<String, dynamic> json)
    : id = json['id'].toString(),
      name = json['name'] as String,
      time = json['time'] as String,
      speaker = json['speaker'] as String? ?? '',
      room = json['room'] as String? ?? '',
      type = json['type'] as String,
      description = json['description'] as String? ?? '';
}

class EventItem {
  final String id,
      name,
      date,
      location,
      organiser,
      type,
      status,
      description,
      email,
      phone;
  final List<SessionItem> sessions;
  EventItem.fromJson(Map<String, dynamic> json)
    : id = json['id'] as String,
      name = json['name'] as String,
      date = json['date'] as String,
      location = json['location'] as String,
      organiser = json['organiser'] as String,
      type = json['type'] as String,
      status = json['status'] as String,
      description = json['description'] as String? ?? '',
      email = json['email'] as String? ?? '',
      phone = json['phone'] as String? ?? '',
      sessions = (json['sessions'] as List? ?? [])
          .map((s) => SessionItem.fromJson(Map<String, dynamic>.from(s as Map)))
          .toList();
}

List<EventItem> filterEvents(
  List<EventItem> events,
  String query,
  String? date,
  Set<String> favourites,
  bool favouritesOnly,
) {
  final term = query.trim().toLowerCase();
  return events
      .where(
        (e) =>
            (term.isEmpty || e.name.toLowerCase().contains(term)) &&
            (date == null || e.date == date) &&
            (!favouritesOnly || favourites.contains(e.id)),
      )
      .toList();
}

String displayDate(DateTime value) =>
    '${value.day.toString().padLeft(2, '0')}/${value.month.toString().padLeft(2, '0')}/${value.year.toString().padLeft(4, '0')}';
