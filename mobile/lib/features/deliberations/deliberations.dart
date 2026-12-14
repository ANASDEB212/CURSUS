import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../../core/widgets/scope.dart';
import '../auth/session.dart';

(String, RecordTone) _deliberationStatus(Object? status) => switch (status) {
  'IN_PROGRESS' => ('En cours', RecordTone.info),
  'VALIDATED' => ('Validée', RecordTone.success),
  'LOCKED' => ('Verrouillée', RecordTone.success),
  _ => ('En attente', RecordTone.warning),
};

String _resultLabel(Object? result) => switch (result) {
  'VALIDATED' => 'Validé',
  'COMPENSATED' => 'Compensé',
  'FAILED' => 'Ajourné',
  _ => '—',
};

class Deliberations extends StatelessWidget {
  const Deliberations(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<List<Json>> _semesters() async {
    final semesters = await api.list('semesters');
    if (role != Role.head) return semesters;
    final department = await api.object('departments/my');
    return semesters
        .where((row) => row['academicYearId'] == department['academicYearId'])
        .toList();
  }

  @override
  Widget build(BuildContext context) => Loaded<List<Json>>(
    load: _semesters,
    builder: (rows) => PickScope(
      label: 'Semestre',
      choices: {for (final row in rows) row['id'] as Object: recordName(row)},
      builder: (semester) => _DeliberationResults(api, role, semester),
    ),
  );
}

class _DeliberationResults extends StatefulWidget {
  const _DeliberationResults(this.api, this.role, this.semester);
  final ApiClient api;
  final Role role;
  final Object semester;

  @override
  State<_DeliberationResults> createState() => _DeliberationResultsState();
}

class _DeliberationResultsState extends State<_DeliberationResults> {
  Json? _publication;
  ApiClient get api => widget.api;
  String get scope => 'deliberations/semester/${widget.semester}';

  Future<List<Json>> _load() async {
    final results = await api.list('$scope/results');
    final status = await api.object('$scope/publication');
    if (mounted) setState(() => _publication = status);
    return results;
  }

  @override
  Widget build(BuildContext context) {
    final head = widget.role == Role.head;
    final published = _publication?['published'] == true;
    final blocker = _publication?['phaseBlocker'] as String?;
    final waiting = (_publication?['missingDepartments'] as List?)?.join(', ');
    final header = published
        ? 'Résultats publiés'
        : blocker ??
              ((waiting?.isNotEmpty ?? false)
                  ? 'Filières en attente de validation : $waiting'
                  : null);
    return Records(
      load: _load,
      titleOf: (row) => row['studentName'].toString(),
      subtitleOf: (row) =>
          '${displayValue(row['semesterAverage'])} / 20 · ${_resultLabel(row['result'])}',
      tableTitle: 'Étudiant',
      columns: [
        RecordColumn(
          'Moyenne',
          (row) => displayValue(row['semesterAverage']),
          numeric: true,
        ),
        RecordColumn('Résultat', (row) => _resultLabel(row['result'])),
        RecordColumn(
          'Statut',
          (row) => _deliberationStatus(row['status']).$1,
          flex: 3,
        ),
      ],
      detailsOf: (row) {
        final (label, tone) = _deliberationStatus(row['status']);
        return Align(
          alignment: Alignment.centerLeft,
          child: RecordStatus(label, tone),
        );
      },
      filters: const {'status': 'Statut', 'result': 'Résultat'},
      filterLabel: (key, value) =>
          key == 'status' ? _deliberationStatus(value).$1 : _resultLabel(value),
      header: header == null
          ? null
          : Card(
              margin: const EdgeInsets.fromLTRB(16, 6, 16, 6),
              child: ListTile(
                leading: Icon(
                  published ? Icons.verified_outlined : Icons.info_outline,
                ),
                title: Text(header),
              ),
            ),
      commands: [
        if (head && _publication != null && !published && blocker == null)
          Command('Délibérer', (context) async {
            if (!await confirm(context, 'Lancer la délibération') ||
                !context.mounted) {
              return;
            }
            final summary = await api.send('POST', scope);
            if (context.mounted && summary is Json) {
              final stats = {...summary};
              await showRecord(
                context,
                'Résumé de délibération',
                stats..remove('deliberations'),
              );
            }
          }, icon: Icons.play_arrow),
        if (head && _publication != null && !published && blocker == null)
          mutate(api, 'Tout valider', 'PUT', '$scope/validate-all'),
        if (!head && _publication?['canPublish'] == true)
          mutate(api, 'Publier les relevés', 'PUT', '$scope/publish'),
        if (_publication != null && !published)
          mutate(
            api,
            head
                ? 'Supprimer les résultats de ma filière'
                : 'Supprimer les résultats du semestre',
            'DELETE',
            scope,
          ),
      ],
      rowCommands: (row) {
        final status = row['status'];
        final path = 'deliberations/${row['id']}';
        return [
          inspectRecord(api, 'Détails de délibération', path),
          if (head && !published && blocker == null && status != 'LOCKED')
            mutate(api, 'Valider', 'PUT', '$path/validate'),
          if (status == 'VALIDATED' || status == 'LOCKED') ...[
            exportFile(
              api,
              'Procès-verbal PDF',
              'export/deliberation/${row['id']}',
              'proces_verbal.pdf',
            ),
          ],
          if (status == 'VALIDATED' || status == 'LOCKED')
            exportFile(
              api,
              'Relevé PDF',
              'export/transcript/${row['studentId']}/semester/${widget.semester}',
              'releve.pdf',
            ),
          if (!published) mutate(api, 'Supprimer', 'DELETE', path),
        ];
      },
    );
  }
}
