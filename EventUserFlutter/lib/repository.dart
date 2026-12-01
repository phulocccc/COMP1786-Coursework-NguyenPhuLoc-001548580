import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';

const cloudUrl = 'https://example.invalid';

class CloudConfig {
  final String url, serviceToken;
  CloudConfig(this.url, this.serviceToken);
  factory CloudConfig.parse(String text) {
    final json = jsonDecode(text) as Map<String, dynamic>;
    final url = json['url'] as String, token = json['serviceToken'] as String;
    final uri = Uri.parse(url);
    if (uri.scheme != 'https' ||
        uri.host.isEmpty ||
        uri.userInfo.isNotEmpty ||
        uri.hasQuery ||
        uri.hasFragment ||
        (uri.path.isNotEmpty && uri.path != '/') ||
        token.isEmpty) {
      throw const FormatException('Invalid device setup');
    }
    // The read-only app deliberately ignores an uploadToken even if Admin setup is pasted.
    return CloudConfig(url.replaceAll(RegExp(r'/+$'), ''), token);
  }
  String encode() => jsonEncode({'url': url, 'serviceToken': serviceToken});
}

class EventRepository {
  final http.Client client;
  final SharedPreferences preferences;
  EventRepository(this.preferences, {http.Client? client})
    : client = client ?? http.Client();
  CloudConfig? get config {
    try {
      final raw = preferences.getString('cloud_config');
      return raw == null ? null : CloudConfig.parse(raw);
    } catch (_) {
      return null;
    }
  }

  Future<void> configure(String setup) async {
    final config = CloudConfig.parse(setup);
    await preferences.setString('cloud_config', config.encode());
  }

  Set<String> get favourites =>
      (preferences.getStringList('favourites') ?? []).toSet();
  Future<void> saveFavourites(Set<String> values) =>
      preferences.setStringList('favourites', values.toList()..sort());
  List<EventItem> get cachedEvents {
    try {
      return _parse(
        jsonDecode(preferences.getString('cached_events') ?? '[]') as List,
      );
    } catch (_) {
      return [];
    }
  }

  List<EventItem> _parse(List data) => data
      .map((e) => EventItem.fromJson(Map<String, dynamic>.from(e as Map)))
      .toList();
  Future<List<EventItem>> fetchEvents() async {
    final setup = config;
    if (setup == null) {
      throw StateError('Pair this device in Cloud settings first.');
    }
    final request = http.Request('GET', Uri.parse('${setup.url}/api/events'))
      ..followRedirects = false
      ..headers['OAI-Sites-Authorization'] = 'Bearer ${setup.serviceToken}';
    final response = await http.Response.fromStream(
      await client.send(request).timeout(const Duration(seconds: 20)),
    ).timeout(const Duration(seconds: 20));
    if (response.statusCode == 401 || response.statusCode == 403) {
      throw StateError('Device access expired. Pair this device again.');
    }
    if (response.statusCode != 200) {
      throw StateError('Cloud unavailable. Please try again.');
    }
    final body = jsonDecode(response.body) as Map<String, dynamic>;
    final raw = body['events'] as List;
    final events = _parse(raw);
    await preferences.setString('cached_events', jsonEncode(raw));
    return events;
  }

  void dispose() => client.close();
}
