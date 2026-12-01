import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:event_user/models.dart';
import 'package:event_user/repository.dart';

Map<String, dynamic> row(String id, String name, String date) => {
  'id': id,
  'name': name,
  'date': date,
  'location': 'A1',
  'organiser': 'Club',
  'type': 'Workshop',
  'status': 'Upcoming',
  'sessions': [],
};
void main() {
  setUp(() => SharedPreferences.setMockInitialValues({}));
  test(
    'User configuration discards admin write token and rejects insecure URLs',
    () {
      final config = CloudConfig.parse(
        jsonEncode({
          'url': 'https://example.com',
          'serviceToken': 'read',
          'uploadToken': 'write',
        }),
      );
      expect(config.encode(), isNot(contains('write')));
      expect(
        () => CloudConfig.parse(
          '{"url":"http://example.com","serviceToken":"read"}',
        ),
        throwsFormatException,
      );
    },
  );
  test('Name date and favourites filters combine', () {
    final events = [
      EventItem.fromJson(row('1', 'Java Workshop', '04/12/2026')),
      EventItem.fromJson(row('2', 'Music', '05/12/2026')),
    ];
    expect(
      filterEvents(events, 'JAVA', '04/12/2026', {'1'}, true).single.id,
      '1',
    );
    expect(filterEvents(events, 'Java', '05/12/2026', {}, false), isEmpty);
  });
  test('Fetch uses read header and caches successful cloud data', () async {
    final prefs = await SharedPreferences.getInstance();
    final repo = EventRepository(
      prefs,
      client: MockClient((request) async {
        expect(request.headers['OAI-Sites-Authorization'], 'Bearer read');
        expect(request.headers.containsKey('X-Admin-Token'), false);
        return http.Response(
          jsonEncode({
            'events': [row('1', 'Java', '04/12/2026')],
          }),
          200,
        );
      }),
    );
    await repo.configure('{"url":"https://example.com","serviceToken":"read"}');
    expect((await repo.fetchEvents()).single.name, 'Java');
    expect(repo.cachedEvents.single.id, '1');
  });
  test('Failed fetch keeps cached events', () async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(
      'cached_events',
      jsonEncode([row('1', 'Java', '04/12/2026')]),
    );
    final repo = EventRepository(
      prefs,
      client: MockClient((_) async => http.Response('{}', 503)),
    );
    await repo.configure('{"url":"https://example.com","serviceToken":"read"}');
    await expectLater(repo.fetchEvents(), throwsStateError);
    expect(repo.cachedEvents.single.name, 'Java');
  });
  test('Favourite selection persists between repository instances', () async {
    final prefs = await SharedPreferences.getInstance();
    await EventRepository(prefs).saveFavourites({'1', '2'});
    expect(EventRepository(prefs).favourites, {'1', '2'});
  });
}
