import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../../core/widgets/scope.dart';
import '../academic/academic.dart';
import '../auth/session.dart';
import '../directory/directory.dart';

const periodType = Field(
  'type',
  'Session',
  choices: {'NORMAL': 'Normale', 'RETAKE': 'Rattrapage'},
);
const periodDates = [
  Field('openDate', 'Ouverture', type: FieldType.dateTime),
  Field('closeDate', 'Clôture', type: FieldType.dateTime),
];

class GradePeriods extends StatelessWidget {
  const GradePeriods(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<List<Json>> _periods() async {
    final lists = await Future.wait([
      api.list('grade-periods'),
      api.list('grade-periods/active'),
      if (role == Role.admin) api.list('claim-periods'),
    ]);
    final activeIds = lists[1].map((period) => period['id']).toSet();
    final claims = role == Role.admin ? lists[2] : const <Json>[];
    final now = DateTime.now();
    return [
      for (final period in lists[0])
        {
          ...period,
          'canLock':
              period['isLocked'] != true && activeIds.contains(period['id']),
          'canExtend':
              !activeIds.contains(period['id']) &&
              (period['isLocked'] == true ||
                  (DateTime.tryParse(period['closeDate'].toString())
                          ?.isBefore(now) ??
                      false)) &&
              !claims.any(
                (claim) =>
                    claim['semesterId'] == period['semesterId'] &&
                    claim['type'] == period['type'],
              ) &&
              !(period['type'] == 'NORMAL' &&
                  lists[0].any(
                    (other) =>
                        other['semesterId'] == period['semesterId'] &&
                        other['type'] == 'RETAKE',
                  )),
        },
    ];
  }

  @override
  Widget build(BuildContext context) => Records(
    load: _periods,
    titleOf: (row) => row['semesterName'].toString(),
    subtitleOf: (row) =>
        '${displayValue(row['type'])} · ${displayValue(row['openDate'])} → ${displayValue(row['closeDate'])}',
    filters: const {'type': 'Session', 'isLocked': 'Verrouillée'},
    commands: [
      if (role == Role.admin)
        formCommand(api, 'Ouvrir une période', 'POST', 'grade-periods', const [
          semesterField,
          periodType,
          ...periodDates,
        ], icon: Icons.add),
    ],
    rowCommands: (row) {
      final path = 'grade-periods/${row['id']}';
      return [
        if (row['canLock'] == true && (role == Role.admin || role == Role.head))
          mutate(api, 'Verrouiller', 'PUT', '$path/lock'),
        if (role == Role.admin) ...[
          if (row['canExtend'] == true)
            formCommand(
              api,
              'Prolonger',
              'PUT',
              '$path/extend',
              periodDates,
              initial: row,
            ),
          mutate(api, 'Supprimer', 'DELETE', path),
        ],
      ];
    },
  );
}

class MyGrades extends StatelessWidget {
  const MyGrades(this.api, {super.key});
  final ApiClient api;
  @override
  Widget build(BuildContext context) => Records(
    load: () async =>
        api.list('grades/student/${await studentIdFor(api, null)}'),
    titleOf: (row) => row['moduleName'].toString(),
    subtitleOf: (row) => row['moduleCode']?.toString(),
    detailsOf: _gradeDetails,
    columns: _gradeColumns(),
    tableTitle: 'Module',
    filters: const {'status': 'Statut'},
    filterLabel: (_, value) => _gradeStatus(value).$1,
  );
}

(String, RecordTone) _gradeStatus(Object? status) => switch (status) {
  'VALIDATED' => ('Validé', RecordTone.success),
  'RETAKE' => ('Rattrapage', RecordTone.warning),
  'FAILED' => ('Ajourné', RecordTone.error),
  _ => ('En attente', RecordTone.neutral),
};

List<RecordColumn> _gradeColumns({bool hasTp = true}) => [
  RecordColumn('CC', (row) => displayValue(row['ccGrade']), numeric: true),
  if (hasTp)
    RecordColumn('TP', (row) => displayValue(row['tpGrade']), numeric: true),
  RecordColumn('EF', (row) => displayValue(row['efGrade']), numeric: true),
  RecordColumn(
    'Rattrapage',
    (row) => displayValue(row['retakeGrade']),
    numeric: true,
    flex: 3,
  ),
  RecordColumn('NF', (row) => displayValue(row['nfFinal']), numeric: true),
  RecordColumn(
    'Statut',
    (row) => _gradeStatus(row['status']).$1,
    tone: (row) => _gradeStatus(row['status']).$2,
    flex: 3,
  ),
];

Widget _gradeDetails(Json row) {
  final (status, tone) = _gradeStatus(row['status']);
  return Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Wrap(
        spacing: 6,
        runSpacing: 6,
        children: [
          _Score('CC', row['ccGrade']),
          if (row['hasTp'] == true || row['tpGrade'] != null)
            _Score('TP', row['tpGrade']),
          _Score('EF', row['efGrade']),
          if (row['isRetakeDone'] == true || row['retakeGrade'] != null)
            _Score('Rattrapage', row['retakeGrade']),
          _Score('NF', row['nfFinal'], emphasized: true),
        ],
      ),
      const SizedBox(height: 8),
      RecordStatus(status, tone),
    ],
  );
}

class _Score extends StatelessWidget {
  const _Score(this.label, this.value, {this.emphasized = false});

  final String label;
  final Object? value;
  final bool emphasized;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final color = emphasized ? scheme.onPrimary : scheme.onPrimaryContainer;
    return Container(
      constraints: const BoxConstraints(minWidth: 54),
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 7),
      decoration: BoxDecoration(
        color: emphasized ? scheme.primary : scheme.primaryContainer,
        borderRadius: BorderRadius.circular(9),
      ),
      child: Column(
        children: [
          Text(
            label,
            style: theme.textTheme.labelSmall?.copyWith(color: color),
          ),
          Text(
            displayValue(value),
            style: theme.textTheme.titleSmall?.copyWith(
              color: color,
              fontWeight: FontWeight.w700,
            ),
          ),
        ],
      ),
    );
  }
}

class StaffGrades extends StatelessWidget {
  const StaffGrades(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<List<Json>> _scopes() async {
    if (role == Role.teacher) {
      final result = await Future.wait([
        api.list('teachers/me/modules'),
        api.list('grade-periods'),
      ]);
      final now = DateTime.now();
      return result.first
          .where(
            (assignment) => result.last.any((period) {
              final start = DateTime.tryParse(period['openDate'].toString());
              return period['semesterId'] == assignment['semesterId'] &&
                  start != null &&
                  !start.isAfter(now);
            }),
          )
          .toList();
    }
    final department = role == Role.head
        ? (await api.object('departments/my'))['id']
        : null;
    final result = await Future.wait([
      api.list(department == null ? 'groups' : 'groups/department/$department'),
      api.list('modules'),
      if (role == Role.head) api.list('teachers/me/modules'),
    ]);
    final modules = {for (final module in result[1]) module['id']: module};
    final scopes = <(Object?, Object?), Json>{
      if (role == Role.head)
        for (final assignment in result[2])
          (assignment['groupId'], assignment['moduleId']): {
            ...assignment,
            'departmentName':
                modules[assignment['moduleId']]?['departmentName'],
            'hasTp': modules[assignment['moduleId']]?['hasTp'],
            'isOwnAssignment': true,
          },
    };
    for (final group in result[0]) {
      for (final module in modules.values) {
        if (module['departmentId'] != group['departmentId']) continue;
        final key = (group['id'], module['id']);
        scopes.putIfAbsent(
          key,
          () => {
            'groupId': group['id'],
            'groupName': group['name'],
            'moduleId': module['id'],
            'moduleName': module['name'],
            'departmentName': group['departmentName'],
            'semesterId': module['semesterId'],
            'hasTp': module['hasTp'],
          },
        );
      }
    }
    return scopes.values.toList();
  }

  @override
  Widget build(BuildContext context) => Loaded<List<Json>>(
    load: _scopes,
    builder: (assignments) => PickScope(
      label: 'Groupe',
      choices: {
        for (final row in assignments)
          row['groupId'] as Object: [
            row['groupName'],
            row['departmentName'],
          ].whereType<String>().join(' · '),
      },
      builder: (groupId) => PickScope(
        label: 'Module',
        choices: {
          for (final row in assignments.where(
            (row) => row['groupId'] == groupId,
          ))
            row['moduleId'] as Object: row['moduleName'].toString(),
        },
        builder: (moduleId) => _GradesForScope(
          api,
          role,
          assignments.firstWhere(
            (row) => row['groupId'] == groupId && row['moduleId'] == moduleId,
          ),
        ),
      ),
    ),
  );
}

class _GradesForScope extends StatefulWidget {
  const _GradesForScope(this.api, this.role, this.scope);
  final ApiClient api;
  final Role role;
  final Json scope;

  @override
  State<_GradesForScope> createState() => _GradesForScopeState();
}

class _GradesForScopeState extends State<_GradesForScope> {
  static const _retakeGradeField = Field(
    'retakeGrade',
    'Note de rattrapage (0–20)',
    type: FieldType.decimal,
    validate: _validateRetakeGrade,
  );

  static String? _validateRetakeGrade(String value) {
    final grade = double.tryParse(value.replaceAll(',', '.'));
    return grade != null && grade >= 0 && grade <= 20
        ? null
        : 'La note doit être comprise entre 0 et 20.';
  }

  static bool _retakePending(Json row) =>
      row['status'] == 'RETAKE' && row['isRetakeDone'] != true;

  late Future<List<Json>> _periods = widget.api.list('grade-periods/active');

  void _reloadPeriods() {
    setState(() {
      _periods = widget.api.list('grade-periods/active');
    });
  }

  @override
  Widget build(BuildContext context) {
    final api = widget.api;
    final group = widget.scope['groupId'];
    final module = widget.scope['moduleId'];
    return FutureBuilder<List<Json>>(
      future: _periods,
      builder: (context, snapshot) {
        if (snapshot.hasError) {
          return LoadError(snapshot.error!, _reloadPeriods);
        }
        final periods = snapshot.data;
        if (periods == null ||
            snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        final semester = widget.scope['semesterId'];
        bool isOpen(String type) => periods.any(
          (row) =>
              row['type'] == type &&
              row['semesterId'] == semester &&
              row['isLocked'] != true,
        );
        final normal = isOpen('NORMAL');
        final retake = isOpen('RETAKE');
        final fields = [
          const Field(
            'ccGrade',
            'Contrôle continu (0–20)',
            type: FieldType.decimal,
            required: false,
          ),
          if (widget.scope['hasTp'] != false)
            const Field(
              'tpGrade',
              'Travaux pratiques (0–20)',
              type: FieldType.decimal,
              required: false,
            ),
          const Field(
            'efGrade',
            'Examen final (0–20)',
            type: FieldType.decimal,
            required: false,
          ),
        ];
        final query = {'groupId': group, 'moduleId': module};
        final admin = widget.role == Role.admin;
        final canEnter =
            normal && (widget.role == Role.teacher || widget.role == Role.head);
        final canImport =
            widget.role == Role.teacher ||
            (widget.role == Role.head &&
                widget.scope['isOwnAssignment'] == true);
        final retakeMode = retake && !normal && !admin;
        final canRetake = retakeMode && canImport;
        Future<List<Json>> loadModuleGrades() async {
          final rows = await api.list('grades/group/$group');
          return rows.where((row) => row['moduleId'] == module).toList();
        }

        return Records(
          load: () async {
            final rows = await loadModuleGrades();
            return retakeMode
                ? rows
                      .where(
                        (row) =>
                            _retakePending(row) || row['isRetakeDone'] == true,
                      )
                      .toList()
                : rows;
          },
          titleOf: (row) => row['studentName'].toString(),
          subtitleOf: (row) => row['studentCne']?.toString(),
          detailsOf: _gradeDetails,
          columns: _gradeColumns(hasTp: widget.scope['hasTp'] != false),
          tableTitle: 'Étudiant',
          header: Card(
            margin: const EdgeInsets.fromLTRB(16, 4, 16, 6),
            child: ListTile(
              leading: Icon(
                normal || retake
                    ? Icons.event_available_outlined
                    : Icons.lock_outline,
              ),
              title: Text(
                normal
                    ? 'Saisie normale ouverte'
                    : retake
                    ? 'Rattrapage ouvert'
                    : 'Saisie fermée pour ce semestre',
              ),
              trailing: IconButton(
                tooltip: 'Actualiser les périodes',
                onPressed: _reloadPeriods,
                icon: const Icon(Icons.refresh),
              ),
            ),
          ),
          filters: const {'status': 'Statut'},
          filterLabel: (_, value) => _gradeStatus(value).$1,
          commands: [
            if (canEnter)
              Command('Saisir une note', (context) async {
                final list = await api.list('students');
                if (!context.mounted) return;
                final choices = {
                  for (final row in list.where(
                    (row) => row['groupId'] == group,
                  ))
                    row['id'] as Object: recordName(row),
                };
                if (choices.isEmpty) {
                  notice(context, 'Aucun étudiant dans ce groupe.');
                  return;
                }
                final saved = await editRecord(
                  context,
                  api,
                  'Saisir une note',
                  [Field('studentId', 'Étudiant', choices: choices), ...fields],
                  onSubmit: (values) async {
                    await api.send(
                      'POST',
                      'grades',
                      data: {...values, 'moduleId': module},
                    );
                  },
                );
                if (saved != null && context.mounted) {
                  notice(context, 'Note enregistrée');
                }
              }, icon: Icons.add),
            if (normal && canImport)
              importExcel(api, 'grades/import/excel', fixed: query),
            if (canRetake) ...[
              Command('Ajouter une note de rattrapage', (context) async {
                final rows = await loadModuleGrades();
                if (!context.mounted) return;
                final choices = {
                  for (final row in rows.where(_retakePending))
                    row['id'] as Object: [
                      row['studentName'],
                      row['studentCne'],
                    ].whereType<String>().join(' · '),
                };
                if (choices.isEmpty) {
                  notice(
                    context,
                    'Aucune note de rattrapage à saisir pour ce module.',
                  );
                  return;
                }
                final saved = await editRecord(
                  context,
                  api,
                  'Ajouter une note de rattrapage',
                  [
                    Field('gradeId', 'Étudiant', choices: choices),
                    _retakeGradeField,
                  ],
                  onSubmit: (values) async {
                    await api.send(
                      'POST',
                      'grades/${values['gradeId']}/retake',
                      data: {'retakeGrade': values['retakeGrade']},
                    );
                  },
                );
                if (saved != null && context.mounted) {
                  notice(context, 'Note de rattrapage enregistrée');
                }
              }, icon: Icons.add),
              importExcel(api, 'grades/retake/import/excel', fixed: query),
            ],
            if (canImport)
              exportFile(
                api,
                'Modèle Excel',
                retakeMode
                    ? 'grades/retake/import/template'
                    : 'grades/import/template',
                retakeMode ? 'modele_rattrapage.xlsx' : 'modele_notes.xlsx',
                query: query,
              ),
            exportFile(
              api,
              'Exporter Excel',
              'export/grades/group/$group',
              'notes.xlsx',
              query: {'moduleId': module},
            ),
            if (admin)
              mutate(
                api,
                'Supprimer les notes du module',
                'DELETE',
                'grades/group/$group/module/$module',
              ),
          ],
          rowCommands: (row) {
            final path = 'grades/${row['id']}';
            return [
              if (canEnter)
                formCommand(
                  api,
                  'Modifier la note',
                  'PUT',
                  path,
                  fields,
                  initial: row,
                ),
              if (canRetake && _retakePending(row))
                formCommand(
                  api,
                  'Saisir le rattrapage',
                  'POST',
                  '$path/retake',
                  const [_retakeGradeField],
                ),
              if (admin) mutate(api, 'Supprimer', 'DELETE', path),
            ];
          },
        );
      },
    );
  }
}
