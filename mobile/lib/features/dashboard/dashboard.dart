import 'dart:async';

import 'package:dio/dio.dart' show DioException;
import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/theme.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../auth/session.dart';
import '../statistics/statistics.dart';

class Dashboard extends StatefulWidget {
  const Dashboard(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  static String greetingAt(DateTime localTime) => switch (localTime.hour) {
    < 5 || >= 22 => 'Bonne nuit',
    < 12 => 'Bonjour',
    < 18 => 'Bon après-midi',
    _ => 'Bonsoir',
  };

  @override
  State<Dashboard> createState() => _DashboardState();
}

class _DashboardState extends State<Dashboard> {
  late Future<_Overview> _future = _load();
  String _greeting = Dashboard.greetingAt(DateTime.now());
  late final Timer _greetingTimer;
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    _greetingTimer = Timer.periodic(
      const Duration(minutes: 1),
      (_) => _updateGreeting(),
    );
    _lifecycle = AppLifecycleListener(onResume: _updateGreeting);
  }

  void _updateGreeting() {
    final greeting = Dashboard.greetingAt(DateTime.now());
    if (greeting != _greeting) setState(() => _greeting = greeting);
  }

  @override
  void dispose() {
    _greetingTimer.cancel();
    _lifecycle.dispose();
    super.dispose();
  }

  Future<_Overview> _load() async {
    final api = widget.api;
    final profile = await api.object('profile/me');
    final years = await api.list('academic-years');
    final activeYear = years
        .where((row) => row['isCurrent'] == true)
        .firstOrNull;
    switch (widget.role) {
      case Role.admin:
        final records = await Future.wait([
          api.list('students'),
          api.list('teachers'),
          api.list('departments'),
          api.list('modules'),
        ]);
        return _Overview(profile, {
          'Étudiants': records[0].length,
          'Enseignants': records[1].length,
          'Départements': records[2].length,
          'Modules': records[3].length,
        }, activeYear: activeYear);
      case Role.head:
        final dept = await api.object('departments/my');
        final id = dept['id'];
        final [students, modules, groups] = await Future.wait([
          api.list('students/department/$id'),
          api.list('modules'),
          api.list('groups/department/$id'),
        ]);
        return _Overview(
          profile,
          {
            'Étudiants': students.length,
            'Modules': modules
                .where((module) => module['departmentId'] == id)
                .length,
            'Groupes': groups.length,
          },
          activeYear: activeYear,
          department: dept,
        );
      case Role.teacher:
        final records = await Future.wait([
          api.list('teachers/me/modules'),
          api.list('grade-periods/active'),
          api.list('claims/teacher/assigned'),
        ]);
        final modules = records[0].map((row) => row['moduleId']).toSet();
        final groups = records[0].map((row) => row['groupId']).toSet();
        final semesters = records[0].map((row) => row['semesterId']).toSet();
        return _Overview(
          profile,
          {
            'Modules': modules.length,
            'Groupes': groups.length,
            'Périodes ouvertes': records[1]
                .where((row) => semesters.contains(row['semesterId']))
                .length,
            'Réclamations assignées': records[2].length,
          },
          activeYear: activeYear,
          recent: records[0].take(5).toList(),
        );
      case Role.student:
        final student = await api.object('students/me');
        final id = student['id'];
        final records = await Future.wait([
          api.list('grades/student/$id'),
          api.list('deliberations/student/$id'),
          api.list('claims/my'),
        ]);
        final grades = records[0];
        final recent = [...grades]
          ..sort(
            (a, b) => (b['updatedAt'] ?? b['createdAt'] ?? '')
                .toString()
                .compareTo((a['updatedAt'] ?? a['createdAt'] ?? '').toString()),
          );
        return _Overview(
          profile,
          {
            'Notes': grades.length,
            'Modules validés': grades
                .where((row) => row['status'] == 'VALIDATED')
                .length,
            'Résultats': records[1].length,
            'Réclamations': records[2].length,
          },
          activeYear: activeYear,
          recent: recent.take(5).toList(),
        );
    }
  }

  Future<void> _refresh() async {
    setState(() => _future = _load());
    try {
      await _future;
    } catch (_) {
      /* Rendered by FutureBuilder. */
    }
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<_Overview>(
    future: _future,
    builder: (context, snapshot) {
      if (snapshot.hasError) return LoadError(snapshot.error!, _refresh);
      final overview = snapshot.data;
      if (overview == null) {
        return const Center(child: CircularProgressIndicator());
      }
      final theme = Theme.of(context);
      final name =
          overview.profile['firstName'] ?? overview.profile['username'];
      final activeYear = overview.activeYear;
      final department = overview.department;
      final recentTitle = switch (widget.role) {
        Role.admin || Role.head => null,
        Role.teacher => 'Mes affectations',
        Role.student => 'Notes récentes',
      };
      return Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 1024),
          child: RefreshIndicator(
            onRefresh: _refresh,
            child: ListView(
              physics: const AlwaysScrollableScrollPhysics(),
              padding: const EdgeInsets.all(16),
              children: [
                Container(
                  padding: const EdgeInsets.all(20),
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(20),
                    gradient: cursusGradient,
                  ),
                  child: Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              '$_greeting,',
                              style: theme.textTheme.bodySmall?.copyWith(
                                color: cursusOnBlue,
                              ),
                            ),
                            const SizedBox(height: 3),
                            Text(
                              name?.toString() ?? widget.role.label,
                              style: theme.textTheme.headlineSmall?.copyWith(
                                color: Colors.white,
                              ),
                            ),
                            const SizedBox(height: 4),
                            Text(
                              widget.role.label,
                              style: theme.textTheme.bodyMedium?.copyWith(
                                color: cursusGold,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 12),
                      const CursusEmblem(size: 50),
                    ],
                  ),
                ),
                const SizedBox(height: 12),
                Card(
                  child: ListTile(
                    leading: CircleAvatar(
                      backgroundColor: theme.colorScheme.secondaryContainer,
                      foregroundColor: theme.colorScheme.onSecondaryContainer,
                      child: const Icon(
                        Icons.calendar_today_outlined,
                        size: 19,
                      ),
                    ),
                    title: const Text('Année universitaire active'),
                    subtitle: Text(
                      activeYear == null
                          ? 'Aucune année active'
                          : recordName(activeYear),
                    ),
                    trailing: activeYear == null
                        ? null
                        : const Icon(Icons.chevron_right),
                    onTap: activeYear == null
                        ? null
                        : () => showRecord(
                            context,
                            recordName(activeYear),
                            activeYear,
                          ),
                  ),
                ),
                const SizedBox(height: 12),
                if (department != null) ...[
                  Card(
                    child: ListTile(
                      leading: Icon(
                        Icons.account_tree_outlined,
                        color: theme.colorScheme.primary,
                      ),
                      title: const Text('Mon département'),
                      subtitle: Text(recordName(department)),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => showRecord(
                        context,
                        recordName(department),
                        department,
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                ],
                _MetricGrid(overview.metrics),
                if (department != null)
                  _DepartmentResults(
                    key: ObjectKey(overview),
                    api: widget.api,
                    departmentId: department['id'] as Object,
                  ),
                if (recentTitle != null && overview.recent.isNotEmpty) ...[
                  const SizedBox(height: 14),
                  Text(recentTitle, style: theme.textTheme.titleLarge),
                  for (final row in overview.recent)
                    Card(
                      child: ListTile(
                        title: Text(recordName(row)),
                        subtitle: Text(
                          displayValue(
                            row['nfFinal'] ??
                                row['groupName'] ??
                                row['status'] ??
                                row['code'],
                          ),
                        ),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => showRecord(context, recordName(row), row),
                      ),
                    ),
                ],
              ],
            ),
          ),
        ),
      );
    },
  );
}

class _DepartmentResults extends StatefulWidget {
  const _DepartmentResults({
    super.key,
    required this.api,
    required this.departmentId,
  });

  final ApiClient api;
  final Object departmentId;

  @override
  State<_DepartmentResults> createState() => _DepartmentResultsState();
}

class _DepartmentResultsState extends State<_DepartmentResults> {
  late final _future = widget.api.object(
    'stats/department/${widget.departmentId}',
  );

  @override
  Widget build(BuildContext context) => FutureBuilder<Json>(
    future: _future,
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        final error = snapshot.error;
        final awaitingValidation =
            error is DioException && error.response?.statusCode == 403;
        return Card(
          child: ListTile(
            leading: const Icon(Icons.info_outline),
            title: Text(
              awaitingValidation
                  ? 'Statistiques disponibles après validation des délibérations.'
                  : 'Statistiques de résultats indisponibles.',
            ),
          ),
        );
      }
      final stats = snapshot.data;
      if (stats == null) return const SizedBox.shrink();

      final chart = {
        for (final key in ['successRate', 'compensationRate', 'failureRate'])
          if (stats[key] is num)
            fieldLabel(key): (stats[key] as num).toDouble(),
      };
      return Padding(
        padding: const EdgeInsets.only(top: 12),
        child: Column(
          children: [
            _MetricGrid({
              'Moyenne': stats['overallAverageGrade'],
              'Délibérations': stats['deliberationsTotal'],
            }),
            if (chart.isNotEmpty) ...[
              const SizedBox(height: 12),
              BarSummary(chart, maxValue: 100, suffix: '%'),
            ],
          ],
        ),
      );
    },
  );
}

class _MetricGrid extends StatelessWidget {
  const _MetricGrid(this.metrics);

  final Map<String, Object?> metrics;

  @override
  Widget build(BuildContext context) => LayoutBuilder(
    builder: (context, constraints) {
      const gap = 12.0;
      final columns = constraints.maxWidth >= 700
          ? metrics.length.clamp(1, 4)
          : 2;
      final width = (constraints.maxWidth - gap * (columns - 1)) / columns;
      return Wrap(
        spacing: gap,
        runSpacing: gap,
        children: [
          for (final entry in metrics.entries)
            SizedBox(width: width, child: _MetricCard(entry.key, entry.value)),
        ],
      );
    },
  );
}

class _MetricCard extends StatelessWidget {
  const _MetricCard(this.label, this.value);

  final String label;
  final Object? value;

  IconData get _icon => switch (label) {
    'Étudiants' || 'Groupes' => Icons.groups_outlined,
    'Enseignants' => Icons.co_present_outlined,
    'Départements' => Icons.account_tree_outlined,
    'Modules' => Icons.menu_book_outlined,
    'Périodes ouvertes' => Icons.date_range_outlined,
    'Réclamations' || 'Réclamations assignées' => Icons.forum_outlined,
    'Modules validés' || 'Résultats' => Icons.verified_outlined,
    'Délibérations' => Icons.fact_check_outlined,
    'Moyenne' => Icons.bar_chart_outlined,
    _ => Icons.grading_outlined,
  };

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Card(
      margin: EdgeInsets.zero,
      child: ConstrainedBox(
        constraints: const BoxConstraints(minHeight: 108),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      displayValue(value),
                      style: theme.textTheme.headlineSmall?.copyWith(
                        color: scheme.primary,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                  ),
                  const SizedBox(width: 4),
                  CircleAvatar(
                    radius: 17,
                    backgroundColor: scheme.primaryContainer,
                    foregroundColor: scheme.onPrimaryContainer,
                    child: Icon(_icon, size: 17),
                  ),
                ],
              ),
              const SizedBox(height: 8),
              Text(label, style: theme.textTheme.bodyMedium),
            ],
          ),
        ),
      ),
    );
  }
}

class _Overview {
  const _Overview(
    this.profile,
    this.metrics, {
    this.activeYear,
    this.department,
    this.recent = const [],
  });
  final Json profile;
  final Map<String, Object?> metrics;
  final Json? activeYear;
  final Json? department;
  final List<Json> recent;
}
