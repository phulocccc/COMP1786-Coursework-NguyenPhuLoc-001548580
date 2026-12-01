import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:event_user/main.dart';
import 'package:event_user/repository.dart';

void main() {
  testWidgets('Unpaired app offers setup and explains empty events', (
    tester,
  ) async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    await tester.pumpWidget(EventUserApp(repository: EventRepository(prefs)));
    await tester.pumpAndSettle();
    expect(find.text('Set up cloud connection'), findsOneWidget);
    expect(find.text('Find your next event'), findsOneWidget);
    await tester.tap(find.byIcon(Icons.cloud_outlined));
    await tester.pumpAndSettle();
    expect(find.text('Connect this device'), findsOneWidget);
  });
}
