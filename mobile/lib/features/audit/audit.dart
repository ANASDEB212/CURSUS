import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';

class AuditPage extends StatefulWidget {
  const AuditPage(this.api, {super.key});
  final ApiClient api;

  @override
  State<AuditPage> createState() => _AuditPageState();
}

class _AuditPageState extends State<AuditPage> {
  String? _path;
  static const _commandLabel = 'Filtrer le journal';

  Future<void> _select(BuildContext context) async {
    final mode = await editRecord(context, widget.api, _commandLabel, const [
      Field(
        'mode',
        'Recherche par',
        choices: {'user': 'Utilisateur', 'grade': 'Note', 'entity': 'Entité'},
      ),
    ]);
    if (mode == null || !context.mounted) return;
    final entity = mode['mode'] == 'entity';
    final input = await editRecord(context, widget.api, _commandLabel, [
      if (entity) const Field('entity', 'Type d’entité (ex. Grade)'),
      const Field('id', 'Identifiant', type: FieldType.integer),
    ]);
    if (input == null || !mounted) return;
    setState(
      () => _path =
          'audit/${mode['mode']}/${entity ? '${Uri.encodeComponent(input['entity'] as String)}/' : ''}${input['id']}',
    );
  }

  @override
  Widget build(BuildContext context) => _path == null
      ? Center(
          child: FilledButton.icon(
            onPressed: () => _select(context),
            icon: const Icon(Icons.filter_alt_outlined),
            label: const Text(_commandLabel),
          ),
        )
      : Records(
          key: ValueKey(_path),
          load: () => widget.api.list(_path!),
          titleOf: (row) =>
              '${row['action']} · ${row['entityType']} ${row['entityId']}',
          subtitleOf: (row) =>
              '${displayValue(row['performedAt'])} · ${displayValue(row['performedByUsername'])}',
          filters: const {
            'action': 'Action',
            'performedByUsername': 'Utilisateur',
          },
          commands: [
            Command(_commandLabel, _select, icon: Icons.filter_alt_outlined),
          ],
        );
}
