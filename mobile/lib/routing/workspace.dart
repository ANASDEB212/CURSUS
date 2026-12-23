import 'package:material_ui/material_ui.dart';

import '../core/network/api_client.dart';
import '../core/theme.dart';
import '../core/widgets/records.dart';
import '../features/academic/academic.dart';
import '../features/audit/audit.dart';
import '../features/auth/session.dart';
import '../features/claims/claims.dart';
import '../features/dashboard/dashboard.dart';
import '../features/deliberations/deliberations.dart';
import '../features/directory/directory.dart';
import '../features/grades/grades.dart';
import '../features/notifications/inbox.dart';
import '../features/profile/profile.dart';
import '../features/statistics/statistics.dart';

class Workspace extends StatefulWidget {
  const Workspace(this.api, this.session, {super.key});
  final ApiClient api;
  final Session session;

  @override
  State<Workspace> createState() => _WorkspaceState();
}

class _WorkspaceState extends State<Workspace> {
  late final Inbox _inbox = Inbox(widget.api);
  String _page = 'dashboard';

  @override
  void dispose() {
    _inbox.dispose();
    super.dispose();
  }

  Future<void> _logout() async {
    if (!await confirm(context, 'Se déconnecter') || !mounted) return;
    try {
      await widget.api.logout();
    } catch (error) {
      if (mounted) notice(context, recordErrorMessage(context, error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final api = widget.api;
    final role = widget.session.role;
    final student = role == Role.student;
    final admin = role == Role.admin;
    final head = role == Role.head;
    final primary = <_Destination>[
      _Destination(
        'dashboard',
        'Accueil',
        Icons.dashboard_outlined,
        () => Dashboard(api, role),
      ),
      _Destination(
        'grades',
        'Notes',
        Icons.grading_outlined,
        () => student ? MyGrades(api) : StaffGrades(api, role),
      ),
      _Destination(
        'claims',
        'Réclamations',
        Icons.forum_outlined,
        () => ClaimsPage(api, role),
      ),
    ];
    final secondary = <_Destination>[
      if (student) ...[
        _Destination(
          'results',
          'Mes résultats',
          Icons.verified_outlined,
          () => StudentResults(api),
        ),
        _Destination(
          'transcript',
          'Mon relevé',
          Icons.description_outlined,
          () => TranscriptPage(api),
        ),
      ],
      if (!student)
        _Destination(
          'students',
          'Étudiants',
          Icons.groups_outlined,
          () => StudentDirectory(api, role),
        ),
      if (admin) ...[
        _Destination(
          'teachers',
          'Enseignants',
          Icons.co_present_outlined,
          () => TeacherDirectory(api),
        ),
        for (final catalog in AcademicCatalog.values)
          _Destination(
            catalog.name,
            catalog.title,
            Icons.account_tree_outlined,
            () => CatalogPage(api, catalog),
          ),
      ],
      if (!student)
        _Destination(
          'periods',
          'Périodes de saisie',
          Icons.date_range_outlined,
          () => GradePeriods(api, role),
        ),
      if (admin || head) ...[
        _Destination(
          'deliberations',
          'Délibérations',
          Icons.fact_check_outlined,
          () => Deliberations(api, role),
        ),
        _Destination(
          'stats',
          'Statistiques',
          Icons.bar_chart_outlined,
          () => StatisticsPage(api, role),
        ),
        _Destination(
          'rankings',
          'Classements',
          Icons.leaderboard_outlined,
          () => Rankings(api, role),
        ),
      ],
      if (admin)
        _Destination(
          'audit',
          'Journal d’audit',
          Icons.history,
          () => AuditPage(api),
        ),
    ];
    final profile = _Destination(
      'profile',
      'Profil',
      Icons.account_circle_outlined,
      () => ProfilePage(api, role),
    );
    final notifications = _Destination(
      'notifications',
      'Notifications',
      Icons.notifications_outlined,
      () => NotificationPage(_inbox),
    );
    final destination = [
      ...primary,
      ...secondary,
      profile,
      notifications,
    ].firstWhere((item) => item.key == _page, orElse: () => primary.first);
    final selected = primary.indexOf(destination);
    return LayoutBuilder(
      builder: (context, viewport) {
        final wide = viewport.maxWidth >= 840;
        final destinations = [...primary, ...secondary];
        return Row(
          children: [
            SizedBox(
              width: wide ? 222 : 0,
              child: wide
                  ? _WorkspaceMenu(
                      session: widget.session,
                      destinations: destinations,
                      profile: profile,
                      selected: _page,
                      onSelect: (key) => setState(() => _page = key),
                      onLogout: _logout,
                      permanent: true,
                    )
                  : null,
            ),
            Expanded(
              child: Scaffold(
                appBar: AppBar(
                  title: Text(destination.label),
                  actions: [
                    ListenableBuilder(
                      listenable: _inbox,
                      builder: (_, _) => IconButton(
                        onPressed: () =>
                            setState(() => _page = notifications.key),
                        tooltip: 'Notifications (${_inbox.unread} non lues)',
                        icon: Badge.count(
                          count: _inbox.unread,
                          isLabelVisible: _inbox.unread > 0,
                          child: const Icon(Icons.notifications_outlined),
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                  ],
                ),
                drawer: wide
                    ? null
                    : Drawer(
                        child: _WorkspaceMenu(
                          session: widget.session,
                          destinations: destinations,
                          profile: profile,
                          selected: _page,
                          onSelect: (key) {
                            Navigator.pop(context);
                            setState(() => _page = key);
                          },
                          onLogout: () {
                            Navigator.pop(context);
                            _logout();
                          },
                        ),
                      ),
                body: SafeArea(
                  child: KeyedSubtree(
                    key: ValueKey(destination.key),
                    child: destination.page(),
                  ),
                ),
                bottomNavigationBar: wide
                    ? null
                    : Builder(
                        builder: (context) => NavigationBar(
                          selectedIndex: selected < 0
                              ? primary.length
                              : selected,
                          labelBehavior:
                              MediaQuery.textScalerOf(context).scale(11) > 15
                              ? NavigationDestinationLabelBehavior
                                    .onlyShowSelected
                              : NavigationDestinationLabelBehavior.alwaysShow,
                          onDestinationSelected: (index) {
                            if (index == primary.length) {
                              Scaffold.of(context).openDrawer();
                            } else {
                              setState(() => _page = primary[index].key);
                            }
                          },
                          destinations: [
                            for (final item in primary)
                              NavigationDestination(
                                icon: Icon(item.icon),
                                label: item.label,
                              ),
                            const NavigationDestination(
                              icon: Icon(Icons.menu),
                              label: 'Plus',
                            ),
                          ],
                        ),
                      ),
              ),
            ),
          ],
        );
      },
    );
  }
}

class _WorkspaceMenu extends StatelessWidget {
  const _WorkspaceMenu({
    required this.session,
    required this.destinations,
    required this.profile,
    required this.selected,
    required this.onSelect,
    required this.onLogout,
    this.permanent = false,
  });

  final Session session;
  final List<_Destination> destinations;
  final _Destination profile;
  final String selected;
  final ValueChanged<String> onSelect;
  final VoidCallback onLogout;
  final bool permanent;

  Widget _tile(_Destination item) => ListTile(
    visualDensity: VisualDensity.compact,
    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
    leading: Icon(item.icon, size: 21),
    title: Text(item.label),
    selected: item.key == selected,
    onTap: () => onSelect(item.key),
  );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final heading = Container(
      margin: const EdgeInsets.all(12),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        gradient: cursusGradient,
        borderRadius: BorderRadius.circular(14),
      ),
      child: Row(
        children: [
          const CursusEmblem(size: 36),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (permanent)
                  Text(
                    'CURSUS',
                    style: theme.textTheme.titleMedium?.copyWith(
                      color: Colors.white,
                    ),
                  ),
                Text(
                  session.username,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style:
                      (permanent
                              ? theme.textTheme.bodySmall
                              : theme.textTheme.titleMedium)
                          ?.copyWith(color: Colors.white),
                ),
                Text(
                  session.role.label,
                  style: theme.textTheme.bodySmall?.copyWith(color: cursusOnBlue),
                ),
              ],
            ),
          ),
        ],
      ),
    );
    final account = [
      _tile(profile),
      ListTile(
        visualDensity: VisualDensity.compact,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
        iconColor: permanent
            ? const Color(0xFFFFB4AB)
            : theme.colorScheme.error,
        textColor: permanent
            ? const Color(0xFFFFB4AB)
            : theme.colorScheme.error,
        leading: const Icon(Icons.logout, size: 21),
        title: const Text('Déconnexion'),
        onTap: onLogout,
      ),
    ];
    if (!permanent) {
      return SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(8, 0, 8, 12),
          children: [heading, ...destinations.map(_tile), ...account],
        ),
      );
    }
    return Material(
      color: cursusNavy,
      child: ListTileTheme(
        textColor: cursusOnBlue,
        iconColor: cursusOnBlue,
        selectedColor: cursusGold,
        selectedTileColor: const Color(0xFF183A64),
        child: SafeArea(
          right: false,
          child: Column(
            children: [
              heading,
              Expanded(
                child: ListView(
                  padding: const EdgeInsets.symmetric(horizontal: 8),
                  children: destinations.map(_tile).toList(),
                ),
              ),
              const Divider(
                color: Color(0xFF335170),
                indent: 16,
                endIndent: 16,
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(8, 0, 8, 8),
                child: Column(children: account),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Destination {
  const _Destination(this.key, this.label, this.icon, this.page);
  final String key;
  final String label;
  final IconData icon;
  final Widget Function() page;
}
