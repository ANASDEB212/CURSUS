import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../../core/widgets/scope.dart';
import '../auth/session.dart';

Future<List<Json>> _departments(ApiClient api, Role role) async =>
    role == Role.head
    ? [await api.object('departments/my')]
    : api.list('departments');

class StatisticsPage extends StatefulWidget {
  const StatisticsPage(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;
  @override
  State<StatisticsPage> createState() => _StatisticsPageState();
}

class _StatisticsPageState extends State<StatisticsPage> {
  String _kind = 'department';

  Future<List<Json>> _loadScope() async {
    final api = widget.api;
    if (_kind == 'department') return _departments(api, widget.role);
    final list = await api.list(_kind == 'module' ? 'modules' : 'semesters');
    if (widget.role == Role.admin) return list;
    final department = await api.object('departments/my');
    return list
        .where(
          (row) => _kind == 'module'
              ? row['departmentId'] == department['id']
              : row['academicYearId'] == department['academicYearId'],
        )
        .toList();
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Padding(
        padding: const EdgeInsets.all(8),
        child: SegmentedButton<String>(
          segments: const [
            ButtonSegment(value: 'department', label: Text('Département')),
            ButtonSegment(value: 'module', label: Text('Module')),
            ButtonSegment(value: 'semester', label: Text('Semestre')),
          ],
          selected: {_kind},
          onSelectionChanged: (value) => setState(() => _kind = value.single),
        ),
      ),
      Expanded(
        child: Loaded<List<Json>>(
          key: ValueKey(_kind),
          load: _loadScope,
          builder: (rows) => PickScope(
            label: 'Périmètre',
            choices: {
              for (final row in rows) row['id'] as Object: recordName(row),
            },
            builder: (id) => StatsDetails(widget.api, 'stats/$_kind/$id'),
          ),
        ),
      ),
    ],
  );
}

class StatsDetails extends StatefulWidget {
  const StatsDetails(this.api, this.path, {super.key});
  final ApiClient api;
  final String path;

  @override
  State<StatsDetails> createState() => _StatsDetailsState();
}

class _StatsDetailsState extends State<StatsDetails> {
  int _reload = 0;

  @override
  Widget build(BuildContext context) => Loaded<Json>(
    key: ValueKey(_reload),
    load: () => widget.api.object(widget.path),
    builder: (row) {
      final distribution = row['gradeDistribution'];
      final rates = {
        for (final key in [
          'successRate',
          'compensationRate',
          'retakeRate',
          'failureRate',
        ])
          if (row[key] is num) fieldLabel(key): (row[key] as num).toDouble(),
      };
      return RefreshIndicator(
        onRefresh: () async => setState(() => _reload++),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.all(16),
          children: [
            if (rates.isNotEmpty) BarSummary(rates, maxValue: 100, suffix: '%'),
            if (distribution is Json)
              BarSummary({
                for (final entry in distribution.entries)
                  if (entry.value is num)
                    entry.key: (entry.value as num).toDouble(),
              }),
            RecordDetails({...row}..remove('gradeDistribution')),
          ],
        ),
      );
    },
  );
}

class BarSummary extends StatelessWidget {
  const BarSummary(this.values, {this.maxValue, this.suffix = '', super.key});
  final Map<String, double> values;
  final double? maxValue;
  final String suffix;

  @override
  Widget build(BuildContext context) {
    final max =
        maxValue ??
        values.values.fold<double>(
          1.0,
          (highest, value) => value > highest ? value : highest,
        );
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: [
            for (final item in values.entries)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 7),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      '${item.key}  ${item.value.toStringAsFixed(suffix.isEmpty ? 0 : 1)}$suffix',
                    ),
                    const SizedBox(height: 5),
                    LinearProgressIndicator(
                      value: (item.value / max).clamp(0, 1),
                      minHeight: 8,
                    ),
                  ],
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class Rankings extends StatelessWidget {
  const Rankings(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<(List<Json>, List<Json>, List<Json>)> _load() async {
    final departments = await _departments(api, role);
    final groups = await api.list(
      role == Role.head && departments.isNotEmpty
          ? 'groups/department/${departments.single['id']}'
          : 'groups',
    );
    final semesters = await api.list('semesters');
    return (departments, groups, semesters);
  }

  @override
  Widget build(
    BuildContext context,
  ) => Loaded<(List<Json>, List<Json>, List<Json>)>(
    load: _load,
    builder: (data) => PickScope(
      label: 'Département',
      choices: {
        for (final row in data.$1) row['id'] as Object: recordName(row),
      },
      builder: (dept) {
        final department = data.$1.firstWhere((row) => row['id'] == dept);
        return PickScope(
          label: 'Semestre',
          choices: {
            for (final row in data.$3)
              if (row['academicYearId'] == department['academicYearId'])
                row['id'] as Object: recordName(row),
          },
          builder: (semester) => PickScope(
            label: 'Groupe',
            choices: {
              'department': 'Tous les groupes',
              for (final row in data.$2.where(
                (row) => row['departmentId'] == dept,
              ))
                row['id'] as Object: recordName(row),
            },
            builder: (group) {
              final query = {'semesterId': semester};
              return Records(
                load: () => api.list(
                  group == 'department'
                      ? 'rankings/department/$dept'
                      : 'rankings/group/$group',
                  query: query,
                ),
                titleOf: (row) => '${row['rank']}. ${row['studentName']}',
                subtitleOf: (row) =>
                    '${displayValue(row['semesterAverage'])} / 20 · ${row['groupName']}',
                filters: const {'result': 'Résultat'},
                commands: [
                  if (group == 'department')
                    exportFile(
                      api,
                      'Exporter Excel',
                      'export/ranking/$dept',
                      'classement.xlsx',
                      query: query,
                    ),
                ],
              );
            },
          ),
        );
      },
    ),
  );
}
