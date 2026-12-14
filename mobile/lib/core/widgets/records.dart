import 'package:material_ui/material_ui.dart';

import '../network/api_client.dart';

typedef RecordCommand = Future<void> Function(BuildContext context);
typedef RowCommand = List<Command> Function(Json row);

class RecordColumn {
  const RecordColumn(
    this.label,
    this.value, {
    this.flex = 2,
    this.numeric = false,
    this.tone,
  });

  final String label;
  final String Function(Json) value;
  final int flex;
  final bool numeric;
  final RecordTone Function(Json)? tone;
}

enum RecordTone { neutral, info, success, warning, error }

class RecordStatus extends StatelessWidget {
  const RecordStatus(this.label, this.tone, {super.key});

  final String label;
  final RecordTone tone;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final dark = theme.brightness == Brightness.dark;
    final (background, foreground) = switch (tone) {
      RecordTone.neutral => (
        scheme.surfaceContainerHighest,
        scheme.onSurfaceVariant,
      ),
      RecordTone.info => (scheme.primaryContainer, scheme.onPrimaryContainer),
      RecordTone.success =>
        dark
            ? (const Color(0xFF183E34), const Color(0xFFA6E4C5))
            : (const Color(0xFFE7F5EE), const Color(0xFF196348)),
      RecordTone.warning => (
        scheme.secondaryContainer,
        scheme.onSecondaryContainer,
      ),
      RecordTone.error => (scheme.errorContainer, scheme.onErrorContainer),
    };
    return DecoratedBox(
      decoration: BoxDecoration(
        color: background,
        borderRadius: BorderRadius.circular(10),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
        child: Text(
          label,
          style: theme.textTheme.labelSmall?.copyWith(
            color: foreground,
            fontWeight: FontWeight.w700,
          ),
        ),
      ),
    );
  }
}

class RecordViewScope extends InheritedWidget {
  const RecordViewScope({
    super.key,
    required this.showInternalIds,
    required super.child,
  });

  final bool showInternalIds;

  static bool showsInternalIds(BuildContext context) =>
      context
          .dependOnInheritedWidgetOfExactType<RecordViewScope>()
          ?.showInternalIds ??
      false;

  @override
  bool updateShouldNotify(RecordViewScope oldWidget) =>
      showInternalIds != oldWidget.showInternalIds;
}

final _identifierFieldSuffix = RegExp(r'(?:Id|ID|Uuid|UUID)s?$|(?:_|-)ids?$');

bool _isInternalField(String key) =>
    const {
      'id',
      'ids',
      'uuid',
      'version',
      'contentSnapshot',
      'signatureHash',
    }.contains(key) ||
    _identifierFieldSuffix.hasMatch(key);

String recordErrorMessage(BuildContext context, Object error) => errorMessage(
  error,
  showInternalIds: RecordViewScope.showsInternalIds(context),
);

class Command {
  const Command(this.label, this.run, {this.icon = Icons.chevron_right});
  final String label;
  final RecordCommand run;
  final IconData icon;
}

Future<bool> confirm(
  BuildContext context,
  String operation, {
  String message = 'Voulez-vous confirmer cette opération ?',
}) async =>
    await showDialog<bool>(
      context: context,
      builder: (dialog) => AlertDialog(
        title: Text(operation),
        content: Text(message),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialog, false),
            child: const Text('Annuler'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(dialog, true),
            child: const Text('Confirmer'),
          ),
        ],
      ),
    ) ??
    false;

void notice(BuildContext context, String message) {
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
}

const fieldLabels = {
  'academicYearLabel': 'Année universitaire',
  'cne': 'CNE',
  'cin': 'CIN',
  'studentCne': 'CNE',
  'studentName': 'Étudiant',
  'moduleName': 'Module',
  'semesterName': 'Semestre',
  'groupName': 'Groupe',
  'departmentName': 'Département',
  'username': 'Identifiant',
  'firstName': 'Prénom',
  'lastName': 'Nom',
  'birthDate': 'Date de naissance',
  'phone': 'Téléphone',
  'email': 'E-mail',
  'status': 'Statut',
  'isCurrent': 'Année active',
  'enabled': 'Compte actif',
  'ccGrade': 'Contrôle continu',
  'tpGrade': 'Travaux pratiques',
  'efGrade': 'Examen final',
  'retakeGrade': 'Rattrapage',
  'nfFinal': 'Note finale',
  'nfNormal': 'Note normale',
  'hasTp': 'Travaux pratiques',
  'description': 'Description',
  'type': 'Type',
  'semesterAverage': 'Moyenne du semestre',
  'cumulativeAverage': 'Moyenne générale',
  'result': 'Résultat',
  'createdAt': 'Créé le',
  'performedAt': 'Date',
  'openDate': 'Ouverture',
  'closeDate': 'Clôture',
  'startDate': 'Début',
  'endDate': 'Fin',
  'averageSemesterGrade': 'Moyenne du semestre',
  'successRate': 'Taux de réussite',
  'validated': 'Validés',
  'failed': 'Ajournés',
  'compensated': 'Compensés',
  'totalStudents': 'Étudiants',
  'totalModules': 'Modules',
  'totalGrades': 'Notes',
  'overallAverageGrade': 'Moyenne générale',
  'teacherDecision': 'Décision de l’enseignant',
  'headDecision': 'Décision du chef',
  'teacherComment': 'Commentaire de l’enseignant',
  'headComment': 'Commentaire du chef',
  'message': 'Message',
  'isRead': 'Lu',
  'studentCount': 'Étudiants',
  'teacherName': 'Enseignant',
  'moduleCount': 'Modules',
  'totalRows': 'Lignes lues',
  'importedRows': 'Lignes importées',
  'errorRows': 'Lignes en erreur',
  'errors': 'Erreurs',
};

String displayValue(Object? value) => switch (value) {
  null => '—',
  true => 'Oui',
  false => 'Non',
  double number => number.toStringAsFixed(2),
  _ => value.toString().replaceFirstMapped(
    RegExp(r'^(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2}).*$'),
    (match) => '${match[1]} ${match[2]}',
  ),
};

String fieldLabel(String key) =>
    fieldLabels[key] ??
    key
        .replaceAllMapped(
          RegExp(r'[A-Z]'),
          (match) => ' ${match[0]!.toLowerCase()}',
        )
        .replaceFirstMapped(RegExp(r'^.'), (match) => match[0]!.toUpperCase());

class RecordDetails extends StatelessWidget {
  const RecordDetails(this.row, {super.key});
  final Json row;

  Widget _item(Object? item, bool showInternalIds) => switch (item) {
    final Json data => Card(
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: RecordDetails(data),
      ),
    ),
    final List<dynamic> items => Column(
      children: [for (final value in items) _item(value, showInternalIds)],
    ),
    _ => Text(_detailValue(item, showInternalIds)),
  };

  String _detailValue(Object? value, bool showInternalIds) =>
      visibleServerMessage(
        displayValue(value),
        showInternalIds: showInternalIds,
      );

  @override
  Widget build(BuildContext context) {
    final showInternalIds = RecordViewScope.showsInternalIds(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        for (final entry in row.entries)
          if (entry.value != null &&
              (showInternalIds || !_isInternalField(entry.key)))
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 7),
              child: switch (entry.value) {
                final Map<String, dynamic> nested => ExpansionTile(
                  title: Text(fieldLabel(entry.key)),
                  children: [RecordDetails(nested)],
                ),
                final List<dynamic> items => ExpansionTile(
                  title: Text('${fieldLabel(entry.key)} (${items.length})'),
                  initiallyExpanded: entry.key == 'errors' && items.isNotEmpty,
                  children: [
                    for (final item in items) _item(item, showInternalIds),
                  ],
                ),
                _ => SelectableText(
                  '${fieldLabel(entry.key)}  ${_detailValue(entry.value, showInternalIds)}',
                ),
              },
            ),
      ],
    );
  }
}

Future<void> showRecord(BuildContext context, String title, Json row) =>
    Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: Text(title)),
          body: SafeArea(
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Card(
                  margin: EdgeInsets.zero,
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: RecordDetails(row),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );

class Records extends StatefulWidget {
  const Records({
    super.key,
    required this.load,
    required this.titleOf,
    this.subtitleOf,
    this.commands = const [],
    this.rowCommands,
    this.filters = const {},
    this.header,
    this.refreshSignal,
    this.columns = const [],
    this.detailsOf,
    this.tableTitle = 'Nom',
    this.filterLabel,
  });
  final Future<List<Json>> Function() load;
  final String Function(Json) titleOf;
  final String? Function(Json)? subtitleOf;
  final List<Command> commands;
  final RowCommand? rowCommands;
  final Map<String, String> filters;
  final Widget? header;
  final Listenable? refreshSignal;
  final List<RecordColumn> columns;
  final Widget Function(Json)? detailsOf;
  final String tableTitle;
  final String Function(String key, Object? value)? filterLabel;

  @override
  State<Records> createState() => _RecordsState();
}

class _RecordsState extends State<Records> {
  static const _pageSize = 25;
  final _search = TextEditingController();
  late Future<List<Json>> _data = widget.load();
  String _query = '';
  String? _field;
  Object? _filter;
  int _page = 0;
  bool _working = false;

  @override
  void initState() {
    super.initState();
    widget.refreshSignal?.addListener(_reload);
  }

  @override
  void dispose() {
    widget.refreshSignal?.removeListener(_reload);
    _search.dispose();
    super.dispose();
  }

  Future<void> _reload() async {
    if (!mounted) return;
    setState(() => _data = widget.load());
    try {
      await _data;
    } catch (_) {
      // FutureBuilder renders the failure and offers retry.
    }
  }

  Future<void> _run(Command command) async {
    if (_working) return;
    setState(() => _working = true);
    try {
      await command.run(context);
      await _reload();
    } catch (error) {
      if (mounted) notice(context, recordErrorMessage(context, error));
    } finally {
      if (mounted) setState(() => _working = false);
    }
  }

  Future<void> _selectFilter(List<Json> rows) async {
    final selected = await showModalBottomSheet<(String?, Object?)>(
      context: context,
      builder: (context) => SafeArea(
        child: ListView(
          shrinkWrap: true,
          children: [
            ListTile(
              title: const Text('Tous les résultats'),
              onTap: () => Navigator.pop(context, (null, null)),
            ),
            for (final entry in widget.filters.entries)
              ExpansionTile(
                title: Text(entry.value),
                children: [
                  for (final value
                      in rows
                          .map((row) => row[entry.key])
                          .whereType<Object>()
                          .toSet())
                    ListTile(
                      title: Text(_filterText(entry.key, value)),
                      onTap: () => Navigator.pop(context, (entry.key, value)),
                    ),
                ],
              ),
          ],
        ),
      ),
    );
    if (selected == null || !mounted) return;
    setState(() {
      _field = selected.$1;
      _filter = selected.$2;
      _page = 0;
    });
  }

  String _filterText(String key, Object? value) =>
      widget.filterLabel?.call(key, value) ?? displayValue(value);

  void _showActions(Json row) async {
    final commands = widget.rowCommands?.call(row) ?? [];
    final command = await showModalBottomSheet<Command>(
      context: context,
      builder: (context) => SafeArea(
        child: ListView(
          shrinkWrap: true,
          children: [
            for (final command in commands)
              ListTile(
                leading: Icon(command.icon),
                title: Text(command.label),
                onTap: () => Navigator.pop(context, command),
              ),
          ],
        ),
      ),
    );
    if (command != null && mounted) await _run(command);
  }

  void _clearFilters() {
    _search.clear();
    setState(() {
      _query = '';
      _field = null;
      _filter = null;
      _page = 0;
    });
  }

  Widget _rowAction(Json row) =>
      (widget.rowCommands?.call(row).isNotEmpty ?? false)
      ? IconButton(
          onPressed: _working ? null : () => _showActions(row),
          tooltip: 'Actions',
          icon: const Icon(Icons.more_vert),
        )
      : const Padding(
          padding: EdgeInsets.all(12),
          child: Icon(Icons.chevron_right),
        );

  Widget _tableRow(BuildContext context, {Json? row}) {
    final theme = Theme.of(context);
    final heading = row == null;
    final content = Padding(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      child: Row(
        children: [
          Expanded(
            flex: 4,
            child: Text(
              heading ? widget.tableTitle : widget.titleOf(row),
              style: theme.textTheme.titleSmall,
            ),
          ),
          for (final column in widget.columns)
            Expanded(
              flex: column.flex,
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4),
                child: heading
                    ? Text(
                        column.label,
                        textAlign: column.numeric
                            ? TextAlign.right
                            : TextAlign.left,
                        style: theme.textTheme.labelMedium,
                      )
                    : _tableCell(context, column, row),
              ),
            ),
          SizedBox(width: 48, child: heading ? null : _rowAction(row)),
        ],
      ),
    );
    if (heading) {
      return ColoredBox(
        color: theme.colorScheme.primaryContainer,
        child: content,
      );
    }
    return Material(
      color: theme.colorScheme.surface,
      child: InkWell(
        onTap: () => showRecord(context, widget.titleOf(row), row),
        child: content,
      ),
    );
  }

  Widget _tableCell(BuildContext context, RecordColumn column, Json row) {
    final value = column.value(row);
    final tone = column.tone?.call(row);
    if (tone != null) {
      return Align(
        alignment: Alignment.centerLeft,
        child: RecordStatus(value, tone),
      );
    }
    return Text(
      value,
      textAlign: column.numeric ? TextAlign.right : TextAlign.left,
      style: Theme.of(context).textTheme.bodyMedium,
    );
  }

  Widget _card(BuildContext context, Json row) {
    final title = widget.titleOf(row);
    final subtitle = widget.subtitleOf?.call(row);
    final details = widget.detailsOf?.call(row);
    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: () => showRecord(context, title, row),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            ListTile(
              title: Text(title),
              subtitle: subtitle == null
                  ? null
                  : Text(
                      subtitle,
                      maxLines: 3,
                      overflow: TextOverflow.ellipsis,
                    ),
              trailing: _rowAction(row),
            ),
            if (details != null)
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 0, 16, 13),
                child: details,
              ),
          ],
        ),
      ),
    );
  }

  Widget _commandButton(BuildContext context, Command command) {
    final onPressed = _working ? null : () => _run(command);
    final icon = Icon(command.icon, size: 18);
    final label = Text(command.label);
    final scheme = Theme.of(context).colorScheme;
    return command.icon == Icons.add || command.icon == Icons.person_add_alt
        ? FilledButton.icon(onPressed: onPressed, icon: icon, label: label)
        : FilledButton.tonalIcon(
            onPressed: onPressed,
            icon: icon,
            label: label,
            style: FilledButton.styleFrom(
              backgroundColor: scheme.primaryContainer,
              foregroundColor: scheme.onPrimaryContainer,
            ),
          );
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      ?widget.header,
      if (_working) const LinearProgressIndicator(),
      if (widget.commands.isNotEmpty)
        LayoutBuilder(
          builder: (context, viewport) {
            final buttons = widget.commands
                .map((command) => _commandButton(context, command))
                .toList();
            const padding = EdgeInsets.fromLTRB(16, 6, 16, 6);
            if (viewport.maxWidth >= 600) {
              return Padding(
                padding: padding,
                child: Align(
                  alignment: Alignment.centerLeft,
                  child: Wrap(spacing: 8, runSpacing: 6, children: buttons),
                ),
              );
            }
            return SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              padding: padding,
              child: Row(spacing: 8, children: buttons),
            );
          },
        ),
      Expanded(
        child: FutureBuilder<List<Json>>(
          future: _data,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting &&
                !snapshot.hasData) {
              return const Center(child: CircularProgressIndicator());
            }
            if (snapshot.hasError) {
              return LoadError(snapshot.error!, _reload);
            }
            final records = snapshot.data ?? [];
            final showInternalIds = RecordViewScope.showsInternalIds(context);
            final filtered = records
                .where(
                  (row) =>
                      (_field == null || row[_field] == _filter) &&
                      (widget.titleOf(row).toLowerCase().contains(_query) ||
                          row.entries.any(
                            (entry) =>
                                (showInternalIds ||
                                    !_isInternalField(entry.key)) &&
                                entry.value is String &&
                                visibleServerMessage(
                                  entry.value as String,
                                  showInternalIds: showInternalIds,
                                ).toLowerCase().contains(_query),
                          )),
                )
                .toList();
            final lastPage = filtered.isEmpty
                ? 0
                : (filtered.length - 1) ~/ _pageSize;
            final page = _page.clamp(0, lastPage);
            final visible = filtered
                .skip(page * _pageSize)
                .take(_pageSize)
                .toList();
            return LayoutBuilder(
              builder: (context, viewport) {
                final useTable =
                    widget.columns.isNotEmpty &&
                    viewport.maxWidth >= 600 &&
                    MediaQuery.textScalerOf(context).scale(14) <= 18;
                return Column(
                  children: [
                    Padding(
                      padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                      child: Row(
                        children: [
                          Expanded(
                            child: TextField(
                              controller: _search,
                              decoration: const InputDecoration(
                                labelText: 'Rechercher',
                                prefixIcon: Icon(Icons.search),
                              ),
                              onChanged: (value) => setState(() {
                                _query = value.trim().toLowerCase();
                                _page = 0;
                              }),
                            ),
                          ),
                          if (widget.filters.isNotEmpty) ...[
                            const SizedBox(width: 8),
                            IconButton.filledTonal(
                              onPressed: () => _selectFilter(records),
                              tooltip: _field != null
                                  ? 'Filtre actif  ${_filterText(_field!, _filter)}'
                                  : 'Filtrer',
                              icon: Icon(
                                _field == null
                                    ? Icons.filter_list
                                    : Icons.filter_alt,
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                    if (_field != null || _query.isNotEmpty)
                      Padding(
                        padding: const EdgeInsets.fromLTRB(16, 0, 16, 6),
                        child: Row(
                          children: [
                            Expanded(
                              child: Text(
                                _field == null
                                    ? '${filtered.length} résultat(s)'
                                    : '${widget.filters[_field]} · ${_filterText(_field!, _filter)}',
                              ),
                            ),
                            TextButton(
                              onPressed: _clearFilters,
                              child: const Text('Effacer'),
                            ),
                          ],
                        ),
                      ),
                    if (useTable && visible.isNotEmpty)
                      Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 12),
                        child: ClipRRect(
                          borderRadius: const BorderRadius.vertical(
                            top: Radius.circular(12),
                          ),
                          child: _tableRow(context),
                        ),
                      ),
                    Expanded(
                      child: RefreshIndicator(
                        onRefresh: _reload,
                        child: ListView.separated(
                          physics: const AlwaysScrollableScrollPhysics(),
                          padding: const EdgeInsets.fromLTRB(12, 2, 12, 12),
                          itemCount: visible.isEmpty ? 1 : visible.length,
                          separatorBuilder: (context, _) => useTable
                              ? const Divider(height: 1)
                              : const SizedBox.shrink(),
                          itemBuilder: (context, index) {
                            if (visible.isEmpty) {
                              return Padding(
                                padding: const EdgeInsets.all(28),
                                child: Column(
                                  children: [
                                    Icon(
                                      _query.isEmpty && _field == null
                                          ? Icons.inbox_outlined
                                          : Icons.search_off_outlined,
                                      color: Theme.of(context)
                                          .colorScheme
                                          .primary,
                                      size: 32,
                                    ),
                                    const SizedBox(height: 10),
                                    const Text('Aucun résultat'),
                                  ],
                                ),
                              );
                            }
                            final row = visible[index];
                            return useTable
                                ? _tableRow(context, row: row)
                                : _card(context, row);
                          },
                        ),
                      ),
                    ),
                    if (lastPage > 0)
                      Row(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          IconButton(
                            onPressed: page == 0
                                ? null
                                : () => setState(() => _page = page - 1),
                            icon: const Icon(Icons.chevron_left),
                            tooltip: 'Page précédente',
                          ),
                          Text('${page + 1} / ${lastPage + 1}'),
                          IconButton(
                            onPressed: page == lastPage
                                ? null
                                : () => setState(() => _page = page + 1),
                            icon: const Icon(Icons.chevron_right),
                            tooltip: 'Page suivante',
                          ),
                        ],
                      ),
                  ],
                );
              },
            );
          },
        ),
      ),
    ],
  );
}

class LoadError extends StatelessWidget {
  const LoadError(this.error, this.retry, {super.key});
  final Object error;
  final VoidCallback retry;
  @override
  Widget build(BuildContext context) => Center(
    child: Padding(
      padding: const EdgeInsets.all(24),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            Icons.cloud_off_outlined,
            color: Theme.of(context).colorScheme.primary,
            size: 32,
          ),
          const SizedBox(height: 12),
          Text(recordErrorMessage(context, error), textAlign: TextAlign.center),
          const SizedBox(height: 12),
          FilledButton.tonal(onPressed: retry, child: const Text('Réessayer')),
        ],
      ),
    ),
  );
}
