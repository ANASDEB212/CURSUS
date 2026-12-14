import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';

const yearField = Field(
  'academicYearId',
  'Année universitaire',
  source: 'academic-years',
);
const departmentField = Field(
  'departmentId',
  'Département',
  source: 'departments',
);
const groupField = Field('groupId', 'Groupe', source: 'groups');
const semesterField = Field('semesterId', 'Semestre', source: 'semesters');
const moduleField = Field('moduleId', 'Module', source: 'modules');

final _coefficientFormat = RegExp(r'^[+-]?\d*(?:\.\d{0,2}0*)?$');

bool _hasPracticalWork(Json values) => values['hasTp'] == true;

String? _validateCoefficient(
  String text, {
  double minimum = 0,
  double maximum = 1,
}) {
  final normalized = text.replaceAll(',', '.');
  final value = double.parse(normalized);
  if (value < minimum || value > maximum) {
    return 'Saisissez un coefficient entre ${minimum.toString().replaceAll('.', ',')} '
        'et ${maximum.toString().replaceAll('.', ',')}.';
  }
  return _coefficientFormat.hasMatch(normalized)
      ? null
      : 'Saisissez un nombre avec deux décimales maximum.';
}

String? _validateModuleCoefficient(String text) =>
    _validateCoefficient(text, minimum: 0.5, maximum: 99.99);

int _coefficientInHundredths(num value) => (value * 100).round();

enum AcademicCatalog {
  years('Années universitaires', 'academic-years', [
    Field('label', 'Libellé'),
    Field('startDate', 'Début', type: FieldType.date),
    Field('endDate', 'Fin', type: FieldType.date),
  ]),
  departments('Départements', 'departments', [
    Field('name', 'Nom'),
    Field('code', 'Code'),
    Field('headTeacherId', 'Chef de département', source: 'teachers'),
    yearField,
  ]),
  groups('Groupes', 'groups', [
    Field('name', 'Nom'),
    departmentField,
    yearField,
  ]),
  modules('Modules', 'modules', [
    Field('name', 'Nom', maximumLength: 100),
    Field('code', 'Code', maximumLength: 20),
    departmentField,
    semesterField,
    Field(
      'coefModule',
      'Coefficient du module',
      type: FieldType.decimal,
      validate: _validateModuleCoefficient,
    ),
    Field('hasTp', 'Travaux pratiques', choices: {true: 'Oui', false: 'Non'}),
    Field(
      'coefCc',
      'Coefficient CC',
      type: FieldType.decimal,
      validate: _validateCoefficient,
    ),
    Field(
      'coefTp',
      'Coefficient TP',
      type: FieldType.decimal,
      required: false,
      hint: 'Facultatif',
      validate: _validateCoefficient,
      enabledWhen: _hasPracticalWork,
    ),
    Field(
      'coefEf',
      'Coefficient EF',
      type: FieldType.decimal,
      validate: _validateCoefficient,
    ),
  ]),
  semesters('Semestres', 'semesters', [
    Field('name', 'Nom', maximumLength: 50),
    Field(
      'number',
      'Numéro de semestre',
      choices: {1: '1', 2: '2', 3: '3', 4: '4', 5: '5', 6: '6'},
    ),
    yearField,
    Field('startDate', 'Début', type: FieldType.date, required: false),
    Field('endDate', 'Fin', type: FieldType.date, required: false),
  ]);

  const AcademicCatalog(this.title, this.path, this.fields);
  final String title;
  final String path;
  final List<Field> fields;
}

class CatalogPage extends StatelessWidget {
  const CatalogPage(this.api, this.catalog, {super.key});
  final ApiClient api;
  final AcademicCatalog catalog;

  Command _addSemester() => Command('Ajouter', (context) async {
    final saved = await editRecord(
      context,
      api,
      'Nouveau semestre',
      AcademicCatalog.semesters.fields,
      onSubmit: (values) async => api.send('POST', 'semesters', data: values),
    );
    if (saved != null && context.mounted) notice(context, 'Semestre créé');
  }, icon: Icons.add);

  Command _editModule({Json? initial}) => Command(
    initial == null ? 'Ajouter' : 'Modifier',
    (context) async {
      final saved = await editRecord(
        context,
        api,
        initial == null ? 'Nouveau module' : 'Modifier le module',
        AcademicCatalog.modules.fields,
        initial: initial ?? const {'hasTp': false},
        onSubmit: (values) async {
          final hasTp = _hasPracticalWork(values);
          final tp = hasTp ? (values['coefTp'] as num? ?? 0) : 0;
          final sum =
              _coefficientInHundredths(values['coefCc'] as num) +
              _coefficientInHundredths(tp) +
              _coefficientInHundredths(values['coefEf'] as num);
          if (sum != 100) {
            final components = hasTp ? 'CC + TP + EF' : 'CC + EF';
            final total = (sum / 100).toStringAsFixed(2).replaceAll('.', ',');
            throw FormatException(
              'La somme $components doit être égale à 1 (actuellement $total).',
            );
          }
          await api.send(
            initial == null ? 'POST' : 'PUT',
            initial == null ? 'modules' : 'modules/${initial['id']}',
            data: {...values, 'coefTp': tp},
          );
        },
      );
      if (saved != null && context.mounted) {
        notice(context, initial == null ? 'Module créé' : 'Module mis à jour');
      }
    },
    icon: initial == null ? Icons.add : Icons.edit_outlined,
  );

  @override
  Widget build(BuildContext context) => Records(
    load: () => api.list(catalog.path),
    titleOf: recordName,
    subtitleOf: (row) => [
      row['code'],
      row['status'],
      row['departmentName'],
      row['semesterName'] ?? row['academicYearLabel'],
    ].whereType<Object>().join(' · '),
    filters: const {
      'academicYearLabel': 'Année',
      'departmentName': 'Département',
      'status': 'Statut',
    },
    commands: [
      if (catalog == AcademicCatalog.semesters)
        _addSemester()
      else if (catalog == AcademicCatalog.modules)
        _editModule()
      else
        formCommand(
          api,
          'Ajouter',
          'POST',
          catalog.path,
          catalog.fields,
          icon: Icons.add,
        ),
      importExcel(
        api,
        '${catalog.path}/import/excel',
        receiveTimeout: const Duration(minutes: 2),
      ),
      exportFile(
        api,
        'Exporter Excel',
        '${catalog.path}/export/excel',
        '${catalog.path}-export.xlsx',
      ),
      exportFile(
        api,
        'Télécharger le modèle',
        '${catalog.path}/import/template',
        '${catalog.path}-import-template.xlsx',
      ),
    ],
    rowCommands: (row) {
      final path = '${catalog.path}/${row['id']}';
      return [
        if (catalog == AcademicCatalog.modules)
          _editModule(initial: row)
        else
          formCommand(
            api,
            'Modifier',
            'PUT',
            path,
            catalog.fields,
            initial: row,
          ),
        if (catalog != AcademicCatalog.modules)
          inspectRecord(api, 'Résumé', '$path/summary'),
        if (catalog == AcademicCatalog.years && row['isCurrent'] != true)
          mutate(api, 'Activer cette année', 'PUT', '$path/activate'),
        if (catalog == AcademicCatalog.departments &&
            row['headTeacherId'] != null)
          mutate(api, 'Retirer le chef', 'DELETE', '$path/head-teacher'),
        if (catalog == AcademicCatalog.modules)
          Command('Prérequis', (context) async {
            final prerequisites = '$path/prerequisites';
            await Navigator.push<void>(
              context,
              MaterialPageRoute(
                builder: (_) => Scaffold(
                  appBar: AppBar(title: Text('Prérequis · ${recordName(row)}')),
                  body: SafeArea(
                    child: Records(
                      load: () => api.list(prerequisites),
                      titleOf: (row) => row['requiredModuleName'].toString(),
                      subtitleOf: (row) =>
                          'Note minimale  ${displayValue(row['minGradeRequired'])}',
                      commands: [
                        formCommand(
                          api,
                          'Ajouter un prérequis',
                          'POST',
                          prerequisites,
                          const [
                            Field(
                              'requiredModuleId',
                              'Module requis',
                              source: 'modules',
                            ),
                            Field(
                              'minGradeRequired',
                              'Note minimale',
                              type: FieldType.decimal,
                            ),
                          ],
                          icon: Icons.add,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            );
          }),
        if (catalog != AcademicCatalog.modules)
          mutate(api, 'Supprimer', 'DELETE', path),
      ];
    },
  );
}
