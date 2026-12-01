import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';
import 'repository.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // Keep accessibility semantics available to Android assistive tools in debug builds.
  if (kDebugMode) {
    WidgetsBinding.instance.ensureSemantics();
  }
  final preferences = await SharedPreferences.getInstance();
  runApp(EventUserApp(repository: EventRepository(preferences)));
}

const navy = Color(0xff162d45), teal = Color(0xff087f7a);

class EventUserApp extends StatelessWidget {
  final EventRepository repository;
  const EventUserApp({super.key, required this.repository});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'Event Explorer',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(
      useMaterial3: true,
      colorScheme: ColorScheme.fromSeed(
        seedColor: teal,
        primary: teal,
        surface: const Color(0xfff3f6f9),
      ),
      scaffoldBackgroundColor: const Color(0xfff3f6f9),
      appBarTheme: const AppBarTheme(
        backgroundColor: Color(0xfff3f6f9),
        foregroundColor: navy,
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: Colors.white,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(12),
          borderSide: const BorderSide(color: Color(0xffcfd9e3)),
        ),
      ),
    ),
    home: EventHome(repository: repository),
  );
}

class EventHome extends StatefulWidget {
  final EventRepository repository;
  const EventHome({super.key, required this.repository});
  @override
  State<EventHome> createState() => _EventHomeState();
}

class _EventHomeState extends State<EventHome> {
  List<EventItem> events = [];
  Set<String> favourites = {};
  String query = '';
  String? date, error;
  bool loading = false, cached = false;
  int tab = 0;
  final search = TextEditingController();
  @override
  void initState() {
    super.initState();
    events = widget.repository.cachedEvents;
    favourites = widget.repository.favourites;
    cached = events.isNotEmpty;
    if (widget.repository.config != null) {
      refresh();
    }
  }

  @override
  void dispose() {
    search.dispose();
    widget.repository.dispose();
    super.dispose();
  }

  Future<void> refresh() async {
    if (loading) return;
    setState(() {
      loading = true;
      error = null;
    });
    try {
      final fetched = await widget.repository.fetchEvents();
      if (mounted) {
        setState(() {
          events = fetched;
          cached = false;
        });
      }
    } catch (_) {
      if (mounted) {
        setState(() {
          cached = events.isNotEmpty;
          error =
              'Could not refresh cloud data. Check your connection or device setup. ${cached ? 'Showing your last saved events.' : ''}';
        });
      }
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  Future<void> toggle(EventItem event) async {
    final next = Set<String>.of(favourites);
    if (!next.add(event.id)) {
      next.remove(event.id);
    }
    try {
      await widget.repository.saveFavourites(next);
      if (mounted) setState(() => favourites = next);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Could not save favourites. Please try again.'),
          ),
        );
      }
    }
  }

  Future<void> configure() async {
    final changed = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => CloudSettings(repository: widget.repository),
      ),
    );
    if (changed == true && mounted) {
      await refresh();
    }
  }

  Future<void> chooseDate() async {
    final chosen = await showDatePicker(
      context: context,
      firstDate: DateTime(2000),
      lastDate: DateTime(2100),
      initialDate: DateTime.now(),
    );
    if (chosen != null && mounted) setState(() => date = displayDate(chosen));
  }

  @override
  Widget build(BuildContext context) {
    final visible = filterEvents(events, query, date, favourites, tab == 1);
    final paired = widget.repository.config != null;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Event Explorer'),
        actions: [
          IconButton(
            tooltip: 'Refresh events',
            onPressed: paired && !loading ? refresh : null,
            icon: const Icon(Icons.refresh),
          ),
          IconButton(
            tooltip: 'Cloud settings',
            onPressed: configure,
            icon: const Icon(Icons.cloud_outlined),
          ),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: tab,
        onDestinationSelected: (v) => setState(() => tab = v),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.event_outlined),
            selectedIcon: Icon(Icons.event),
            label: 'Explore',
          ),
          NavigationDestination(
            icon: Icon(Icons.favorite_outline),
            selectedIcon: Icon(Icons.favorite),
            label: 'Favourites',
          ),
        ],
      ),
      body: SafeArea(
        child: RefreshIndicator(
          onRefresh: refresh,
          child: ListView(
            padding: const EdgeInsets.all(20),
            physics: const AlwaysScrollableScrollPhysics(),
            children: [
              Center(
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 960),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        tab == 1 ? 'Your favourites' : 'Find your next event',
                        style: Theme.of(context).textTheme.headlineMedium
                            ?.copyWith(
                              fontWeight: FontWeight.bold,
                              color: navy,
                            ),
                      ),
                      const SizedBox(height: 8),
                      Text(
                        tab == 1
                            ? 'Keep the events you care about close at hand.'
                            : 'Browse events and explore their session schedules.',
                        style: const TextStyle(color: Color(0xff53657a)),
                      ),
                      const SizedBox(height: 24),
                      if (!paired) ...[
                        const Text(
                          'Connect to your events',
                          style: TextStyle(
                            fontSize: 21,
                            fontWeight: FontWeight.bold,
                          ),
                        ),
                        const SizedBox(height: 8),
                        const Text(
                          'Pair this device using the User setup from your private cloud page.',
                        ),
                        const SizedBox(height: 12),
                        FilledButton.icon(
                          onPressed: configure,
                          icon: const Icon(Icons.link),
                          label: const Text('Set up cloud connection'),
                        ),
                        const SizedBox(height: 20),
                      ],
                      if (error != null)
                        Padding(
                          padding: const EdgeInsets.only(bottom: 16),
                          child: Text(
                            error!,
                            style: TextStyle(
                              color: Theme.of(context).colorScheme.error,
                            ),
                          ),
                        ),
                      if (cached)
                        const Padding(
                          padding: EdgeInsets.only(bottom: 12),
                          child: Text(
                            'Saved on this device · refresh to check for changes',
                            style: TextStyle(color: Color(0xff53657a)),
                          ),
                        ),
                      TextField(
                        controller: search,
                        onChanged: (value) => setState(() => query = value),
                        decoration: InputDecoration(
                          labelText: 'Search event name',
                          prefixIcon: const Icon(Icons.search),
                          suffixIcon: query.isEmpty
                              ? null
                              : IconButton(
                                  tooltip: 'Clear search',
                                  onPressed: () {
                                    search.clear();
                                    setState(() => query = '');
                                  },
                                  icon: const Icon(Icons.close),
                                ),
                        ),
                      ),
                      const SizedBox(height: 12),
                      Wrap(
                        spacing: 10,
                        runSpacing: 8,
                        children: [
                          OutlinedButton.icon(
                            onPressed: chooseDate,
                            icon: const Icon(Icons.calendar_month),
                            label: Text(date ?? 'Filter by date'),
                          ),
                          if (date != null)
                            TextButton(
                              onPressed: () => setState(() => date = null),
                              child: const Text('Clear date'),
                            ),
                        ],
                      ),
                      const SizedBox(height: 16),
                      if (loading) const LinearProgressIndicator(),
                      const SizedBox(height: 12),
                      Text(
                        '${visible.length} ${visible.length == 1 ? 'event' : 'events'}',
                        style: const TextStyle(
                          fontWeight: FontWeight.bold,
                          color: navy,
                        ),
                      ),
                      const SizedBox(height: 12),
                      if (visible.isEmpty && !loading)
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 40),
                          child: Text(
                            tab == 1
                                ? 'No favourite events match these filters. Tap a heart on an event to save it.'
                                : paired
                                ? 'No events match these filters. Upload from Admin or try another search.'
                                : 'Your events will appear here after pairing and an Admin upload.',
                            style: const TextStyle(
                              fontSize: 16,
                              color: Color(0xff53657a),
                            ),
                          ),
                        ),
                      ...visible.map(
                        (event) => Padding(
                          padding: const EdgeInsets.only(bottom: 14),
                          child: EventCard(
                            event: event,
                            favourite: favourites.contains(event.id),
                            onFavourite: () => toggle(event),
                            onOpen: () => Navigator.of(context).push(
                              MaterialPageRoute(
                                builder: (_) => EventDetails(
                                  event: event,
                                  initialFavourite: favourites.contains(
                                    event.id,
                                  ),
                                  onToggle: () => toggle(event),
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class EventCard extends StatelessWidget {
  final EventItem event;
  final bool favourite;
  final VoidCallback onFavourite, onOpen;
  const EventCard({
    super.key,
    required this.event,
    required this.favourite,
    required this.onFavourite,
    required this.onOpen,
  });
  @override
  Widget build(BuildContext context) => Card(
    color: Colors.white,
    elevation: 0,
    shape: RoundedRectangleBorder(
      side: const BorderSide(color: Color(0xffe2e8ee)),
      borderRadius: BorderRadius.circular(16),
    ),
    child: Padding(
      padding: const EdgeInsets.all(18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  '${event.type} · ${event.status}',
                  style: const TextStyle(
                    color: teal,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ),
              IconButton(
                tooltip: favourite
                    ? 'Remove from favourites'
                    : 'Add to favourites',
                onPressed: onFavourite,
                icon: Icon(
                  favourite ? Icons.favorite : Icons.favorite_border,
                  color: teal,
                ),
              ),
            ],
          ),
          Text(
            event.name,
            style: const TextStyle(
              fontSize: 22,
              fontWeight: FontWeight.bold,
              color: navy,
            ),
          ),
          const SizedBox(height: 12),
          Text('${event.date} · ${event.location}'),
          const SizedBox(height: 6),
          Text('Organised by ${event.organiser}'),
          const SizedBox(height: 8),
          Text(
            '${event.sessions.length} '
            '${event.sessions.length == 1 ? 'session' : 'sessions'}',
            style: const TextStyle(color: teal),
          ),
          const SizedBox(height: 10),
          TextButton(
            onPressed: onOpen,
            child: const Text('View event & sessions'),
          ),
        ],
      ),
    ),
  );
}

class EventDetails extends StatefulWidget {
  final EventItem event;
  final bool initialFavourite;
  final Future<void> Function() onToggle;
  const EventDetails({
    super.key,
    required this.event,
    required this.initialFavourite,
    required this.onToggle,
  });
  @override
  State<EventDetails> createState() => _EventDetailsState();
}

class _EventDetailsState extends State<EventDetails> {
  late bool favourite = widget.initialFavourite;
  bool saving = false;
  @override
  Widget build(BuildContext context) {
    final e = widget.event;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Event details'),
        actions: [
          IconButton(
            tooltip: favourite ? 'Remove from favourites' : 'Add to favourites',
            onPressed: saving
                ? null
                : () async {
                    setState(() => saving = true);
                    await widget.onToggle();
                    if (mounted) {
                      setState(() {
                        favourite = !favourite;
                        saving = false;
                      });
                    }
                  },
            icon: Icon(favourite ? Icons.favorite : Icons.favorite_border),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(24),
          children: [
            Text(
              e.type,
              style: const TextStyle(color: teal, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 12),
            Text(
              e.name,
              style: const TextStyle(
                fontSize: 29,
                fontWeight: FontWeight.bold,
                color: navy,
              ),
            ),
            const SizedBox(height: 16),
            Text(
              '${e.date}\n${e.location}\nOrganiser: ${e.organiser}\nStatus: ${e.status}',
              style: const TextStyle(fontSize: 16, height: 1.7),
            ),
            if (e.description.isNotEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 16),
                child: Text(
                  e.description,
                  style: const TextStyle(fontSize: 16),
                ),
              ),
            if (e.email.isNotEmpty) Text('Email: ${e.email}'),
            if (e.phone.isNotEmpty) Text('Phone: ${e.phone}'),
            const SizedBox(height: 28),
            Text(
              'Sessions · ${e.sessions.length}',
              style: const TextStyle(fontSize: 23, fontWeight: FontWeight.bold),
            ),
            if (e.sessions.isEmpty)
              const Padding(
                padding: EdgeInsets.only(top: 16),
                child: Text('No sessions published yet.'),
              ),
            ...e.sessions.map(
              (s) => Card(
                color: Colors.white,
                elevation: 0,
                child: Padding(
                  padding: const EdgeInsets.all(18),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${s.time} · ${s.name}',
                        style: const TextStyle(
                          fontSize: 19,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      Text(s.type, style: const TextStyle(color: teal)),
                      if (s.speaker.isNotEmpty) Text('Speaker: ${s.speaker}'),
                      if (s.room.isNotEmpty) Text('Room: ${s.room}'),
                      if (s.description.isNotEmpty)
                        Padding(
                          padding: const EdgeInsets.only(top: 8),
                          child: Text(s.description),
                        ),
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class CloudSettings extends StatefulWidget {
  final EventRepository repository;
  const CloudSettings({super.key, required this.repository});
  @override
  State<CloudSettings> createState() => _CloudSettingsState();
}

class _CloudSettingsState extends State<CloudSettings> {
  final setup = TextEditingController();
  String? error;
  bool saving = false;
  @override
  void dispose() {
    setup.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Cloud settings')),
    body: SafeArea(
      child: ListView(
        padding: const EdgeInsets.all(24),
        children: [
          const Text(
            'Connect this device',
            style: TextStyle(
              fontSize: 28,
              fontWeight: FontWeight.bold,
              color: navy,
            ),
          ),
          const SizedBox(height: 16),
          const Text(
            'Open your private cloud page in a browser, copy User device setup, then paste it below. This app reads events and cannot publish changes.',
          ),
          const SizedBox(height: 16),
          const SelectableText(cloudUrl, style: TextStyle(color: teal)),
          const SizedBox(height: 24),
          TextField(
            controller: setup,
            obscureText: true,
            autocorrect: false,
            enableSuggestions: false,
            decoration: InputDecoration(
              labelText: 'Device setup',
              helperText: 'Paste the complete copied setup',
              errorText: error,
            ),
          ),
          const SizedBox(height: 20),
          FilledButton(
            onPressed: saving
                ? null
                : () async {
                    setState(() {
                      saving = true;
                      error = null;
                    });
                    try {
                      await widget.repository.configure(setup.text.trim());
                      if (context.mounted) Navigator.pop(context, true);
                    } catch (_) {
                      if (mounted) {
                        setState(
                          () =>
                              error = 'Please paste a valid User device setup.',
                        );
                      }
                    } finally {
                      if (mounted) setState(() => saving = false);
                    }
                  },
            child: Text(saving ? 'Pairing…' : 'Save connection'),
          ),
          const SizedBox(height: 20),
          Text(
            widget.repository.config == null
                ? 'Device not paired'
                : 'Device paired ✓',
            style: const TextStyle(color: teal),
          ),
        ],
      ),
    ),
  );
}
