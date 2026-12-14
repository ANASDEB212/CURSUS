import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../../core/widgets/scope.dart';
import '../academic/academic.dart';
import '../auth/session.dart';
import '../directory/directory.dart';
import '../grades/grades.dart';

bool _isAcceptedDecision(Json values) => values['decision'] == 'ACCEPTED';

(String, RecordTone) _claimStatus(Object? status) => switch (status) {
  'UNDER_REVIEW' => ('En cours d’examen', RecordTone.info),
  'ACCEPTED' || 'CONFIRMED' => ('Acceptée', RecordTone.success),
  'REJECTED' || 'REJECTED_FINAL' => ('Rejetée', RecordTone.error),
  'CLOSED' => ('Clôturée', RecordTone.neutral),
  _ => ('En attente', RecordTone.warning),
};

class ClaimsPage extends StatelessWidget {
  const ClaimsPage(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<bool> _isOpen() async => role == Role.admin
      ? await api.get('grade-periods/has-closed') == true
      : (await api.list('claim-periods/active')).isNotEmpty;

  @override
  Widget build(BuildContext context) => Loaded<bool>(
    load: _isOpen,
    builder: (open) => open
        ? _ClaimsWorkspace(api, role)
        : Center(
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Text(
                role == Role.admin
                    ? 'Verrouillez une période de saisie pour accéder aux réclamations.'
                    : 'Aucune période de réclamation n’est ouverte.',
                textAlign: TextAlign.center,
              ),
            ),
          ),
  );
}

class _ClaimsWorkspace extends StatefulWidget {
  const _ClaimsWorkspace(this.api, this.role);
  final ApiClient api;
  final Role role;
  @override
  State<_ClaimsWorkspace> createState() => _ClaimsWorkspaceState();
}

class _ClaimsWorkspaceState extends State<_ClaimsWorkspace> {
  static const _maxClaimsPerModule = 3;

  final Set<Object?> _assigned = {};
  ApiClient get api => widget.api;
  Role get role => widget.role;

  Future<List<Json>> _load() async {
    if (role == Role.admin) return api.list('claims');
    if (role == Role.student) return api.list('claims/my');
    final assigned = await api.list('claims/teacher/assigned');
    _assigned
      ..clear()
      ..addAll(assigned.map((row) => row['id']));
    if (role == Role.teacher) return assigned;
    final dept = await api.object('departments/my');
    final claims = await api.list('claims/department/${dept['id']}');
    return {
      for (final row in [...claims, ...assigned]) row['id']: row,
    }.values.toList();
  }

  Future<void> _submit(BuildContext context) async {
    final studentId = await studentIdFor(api, null);
    final result = await Future.wait([
      api.list('grades/student/$studentId'),
      api.list('modules'),
      api.list('claim-periods/active'),
      api.list('claims/my'),
    ]);
    final modules = {for (final module in result[1]) module['id']: module};
    final eligible = <String, (Json, Json)>{};
    for (final grade in result.first) {
      final module = modules[grade['moduleId']];
      if (module == null) continue;
      final active = result[2]
          .where((period) => period['semesterId'] == module['semesterId'])
          .toList();
      final hasNormal = active.any((period) => period['type'] == 'NORMAL');
      for (final period in active) {
        if (hasNormal && period['type'] != 'NORMAL') continue;
        eligible['${grade['id']}:${period['type']}'] = (grade, period);
      }
    }
    if (!context.mounted) return;
    if (eligible.isEmpty) {
      notice(context, 'Aucune note ne correspond aux périodes ouvertes.');
      return;
    }
    final selection = await editRecord(context, api, 'Choisir la note', [
      Field(
        'selection',
        'Module et session',
        choices: {
          for (final entry in eligible.entries)
            entry.key:
                '${entry.value.$1['moduleName']} · ${entry.value.$2['semesterName']} · ${entry.value.$2['type']}',
        },
      ),
    ]);
    if (selection == null || !context.mounted) return;
    final (grade, period) = eligible[selection['selection']]!;
    final submitted = result[3]
        .where((claim) => claim['moduleId'] == grade['moduleId'])
        .toList();
    if (submitted.length >= _maxClaimsPerModule) {
      notice(
        context,
        'Vous avez atteint la limite de trois réclamations pour ce module.',
      );
      return;
    }
    final usedTypes = submitted.map((claim) => claim['type']).toSet();
    final claimTypes = {
      'CC': 'Contrôle continu',
      if (grade['hasTp'] == true) 'TP': 'Travaux pratiques',
      'EF': 'Examen final',
      'NF_CALCUL': 'Calcul de la note finale',
    }..removeWhere((type, _) => usedTypes.contains(type));
    if (claimTypes.isEmpty) {
      notice(
        context,
        'Tous les types de réclamation disponibles ont déjà été utilisés pour ce module.',
      );
      return;
    }
    await formCommand(
      api,
      'Nouvelle réclamation',
      'POST',
      'claims',
      [
        Field('type', 'Type', choices: claimTypes),
        const Field('description', 'Motif', required: false),
        const Field(
          'requestedGrade',
          'Note demandée (0–20)',
          type: FieldType.decimal,
          required: false,
        ),
      ],
      fixed: {'gradeId': grade['id'], 'periodType': period['type']},
    ).run(context);
  }

  @override
  Widget build(BuildContext context) => Records(
    load: _load,
    titleOf: (row) => row['moduleName'].toString(),
    subtitleOf: (row) => [
      if (role != Role.student) row['studentName'],
      row['type'],
    ].whereType<Object>().join(' · '),
    tableTitle: 'Module',
    columns: [
      if (role != Role.student)
        RecordColumn(
          'Étudiant',
          (row) => displayValue(row['studentName']),
          flex: 4,
        ),
      RecordColumn('Type', (row) => displayValue(row['type'])),
      RecordColumn('Semestre', (row) => displayValue(row['semesterName'])),
      RecordColumn('Statut', (row) => _claimStatus(row['status']).$1, flex: 3),
    ],
    detailsOf: (row) {
      final (label, tone) = _claimStatus(row['status']);
      return Align(
        alignment: Alignment.centerLeft,
        child: RecordStatus(label, tone),
      );
    },
    filters: const {
      'status': 'Statut',
      'semesterName': 'Semestre',
      'type': 'Type',
    },
    filterLabel: (key, value) =>
        key == 'status' ? _claimStatus(value).$1 : displayValue(value),
    commands: [
      if (role == Role.student)
        Command('Nouvelle réclamation', _submit, icon: Icons.add),
      if (role == Role.admin || role == Role.head)
        Command(
          'Périodes',
          (context) => Navigator.push<void>(
            context,
            MaterialPageRoute(
              builder: (_) => Scaffold(
                appBar: AppBar(title: const Text('Périodes de réclamation')),
                body: SafeArea(child: _ClaimPeriods(api, role)),
              ),
            ),
          ),
          icon: Icons.date_range_outlined,
        ),
      if (role == Role.admin) ...[
        inspectRecord(api, 'Statistiques globales', 'claims/stats/global'),
        mutate(
          api,
          'Supprimer toutes les réclamations',
          'DELETE',
          'claims/admin',
        ),
      ],
      if (role == Role.admin || role == Role.head)
        Command('Exporter Excel', (context) async {
          final value = await editRecord(
            context,
            api,
            'Exporter les réclamations',
            const [semesterField],
          );
          if (value == null || !context.mounted) return;
          await exportFile(
            api,
            'Exporter Excel',
            'export/claims/${value['semesterId']}',
            'reclamations.xlsx',
          ).run(context);
        }, icon: Icons.download_outlined),
    ],
    rowCommands: (row) {
      final id = row['id'];
      final status = row['status'];
      return [
        inspectRecord(api, 'Actualiser les détails', 'claims/$id'),
        if (role == Role.student && status == 'PENDING')
          mutate(api, 'Annuler la réclamation', 'DELETE', 'claims/$id'),
        if (role == Role.head && status == 'PENDING')
          mutate(
            api,
            'Transmettre à l’enseignant',
            'PUT',
            'claims/$id/transmit',
          ),
        if ((role == Role.teacher || role == Role.head) &&
            status == 'UNDER_REVIEW' &&
            _assigned.contains(id))
          formCommand(
            api,
            'Examiner la réclamation',
            'PUT',
            'claims/$id/teacher-review',
            const [
              Field(
                'decision',
                'Décision',
                choices: {'ACCEPTED': 'Accepter', 'REJECTED': 'Rejeter'},
              ),
              Field('comment', 'Commentaire', required: false),
              Field(
                'correctedGrade',
                'Note corrigée (0–20)',
                type: FieldType.decimal,
                required: false,
                visibleWhen: _isAcceptedDecision,
              ),
            ],
          ),
        if (role == Role.admin)
          mutate(api, 'Supprimer', 'DELETE', 'claims/admin/$id'),
      ];
    },
  );
}

class _ClaimPeriods extends StatelessWidget {
  const _ClaimPeriods(this.api, this.role);
  final ApiClient api;
  final Role role;

  @override
  Widget build(BuildContext context) => Records(
    load: () => api.list('claim-periods'),
    titleOf: (row) => row['semesterName'].toString(),
    subtitleOf: (row) =>
        '${row['type']} · ${displayValue(row['openDate'])} → ${displayValue(row['closeDate'])}',
    filters: const {'type': 'Session', 'isActive': 'Active'},
    commands: [
      formCommand(api, 'Créer une période', 'POST', 'claim-periods', const [
        semesterField,
        periodType,
        ...periodDates,
      ], icon: Icons.add),
    ],
    rowCommands: (row) {
      final path = 'claim-periods/${row['id']}';
      return [
        inspectRecord(
          api,
          'Statistiques du semestre',
          'claims/stats/semester/${row['semesterId']}',
        ),
        if (role == Role.admin) ...[
          if (row['isActive'] == true)
            mutate(api, 'Clôturer', 'PUT', '$path/close'),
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
