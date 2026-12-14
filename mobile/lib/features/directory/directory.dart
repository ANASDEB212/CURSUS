import 'dart:convert';

import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../academic/academic.dart';
import '../auth/session.dart';

const _names = [
  Field('firstName', 'Prénom', maximumLength: 50),
  Field('lastName', 'Nom', maximumLength: 50),
];
const _studentCredentials = [
  Field('username', 'Identifiant', minimumLength: 3, maximumLength: 50),
  Field('email', 'Adresse e-mail', type: FieldType.email, maximumLength: 100),
  Field(
    'password',
    'Mot de passe',
    type: FieldType.password,
    minimumLength: 8,
    validate: _validateStudentPassword,
  ),
];
const _studentFields = [
  ..._names,
  Field('cin', 'CIN', required: false),
  Field(
    'birthDate',
    'Date de naissance',
    type: FieldType.date,
    required: false,
  ),
  Field(
    'phone',
    'Téléphone (+212…)',
    type: FieldType.phone,
    required: false,
    normalize: _normalizePhone,
    validate: _validatePhone,
  ),
  Field('groupId', 'Groupe', source: 'groups', required: false),
];
const _teacherFields = [
  Field('firstName', 'Prénom', maximumLength: 50),
  Field('lastName', 'Nom', maximumLength: 50),
  Field(
    'phone',
    'Téléphone',
    type: FieldType.phone,
    hint: 'Ex. 06 45 23 07 50 ou +212645230750',
    normalize: _normalizePhone,
    validate: _validatePhone,
  ),
  Field('speciality', 'Spécialité', maximumLength: 100),
  Field('grade', 'Grade', maximumLength: 50),
];

const _teacherCredentials = [
  Field('username', 'Identifiant', minimumLength: 3, maximumLength: 50),
  Field(
    'email',
    'Adresse e-mail',
    type: FieldType.email,
    maximumLength: 100,
    hint: 'Ex. prenom.nom@edu.uiz.ac.ma',
    normalize: _normalizeTeacherEmail,
    validate: _validateTeacherEmail,
  ),
  Field(
    'password',
    'Mot de passe',
    type: FieldType.password,
    minimumLength: 8,
    hint: '8 caractères, une majuscule, un chiffre et un caractère spécial',
    validate: _validateTeacherPassword,
  ),
];

String _normalizePhone(String value) {
  if (value.startsWith('-')) return value;
  final phone = value.replaceAll(RegExp(r'[\s().-]'), '');
  if (phone.startsWith('00')) return '+${phone.substring(2)}';
  final local = RegExp(r'^(?:0|212)?([5-8][0-9]{8})$').firstMatch(phone);
  return local == null ? phone : '+212${local.group(1)}';
}

String? _validatePhone(String phone) =>
    RegExp(r'^\+[1-9][0-9]{6,14}$').hasMatch(phone)
    ? null
    : 'Saisissez un numéro valide avec son indicatif international.';

String? _validateStudentPassword(String password) =>
    utf8.encode(password).length > 72
    ? 'Le mot de passe dépasse la limite de 72 octets.'
    : null;

String _normalizeTeacherEmail(String email) {
  final separator = email.lastIndexOf('@');
  if (separator == -1) return email;
  final domain = email.substring(separator + 1).toLowerCase();
  return '${email.substring(0, separator + 1)}$domain';
}

String? _validateTeacherEmail(String email) =>
    RegExp(r'^[\w.+-]+@edu\.uiz\.ac\.ma$').hasMatch(email)
    ? null
    : 'L’adresse doit se terminer par @edu.uiz.ac.ma.';

String? _validateTeacherPassword(String password) =>
    RegExp(r'[A-Z]').hasMatch(password) &&
        RegExp(r'[0-9]').hasMatch(password) &&
        RegExp(r'[^A-Za-z0-9]').hasMatch(password)
    ? null
    : 'Ajoutez une majuscule, un chiffre et un caractère spécial.';

class StudentDirectory extends StatelessWidget {
  const StudentDirectory(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  Future<List<Json>> _load() async {
    if (role == Role.head) {
      final department = await api.object('departments/my');
      return api.list('students/department/${department['id']}');
    }
    if (role == Role.teacher) {
      final assignments = await api.list('teachers/me/modules');
      final groups = assignments.map((row) => row['groupId']).toSet();
      return (await api.list('students'))
          .where((row) => groups.contains(row['groupId']))
          .toList();
    }
    return api.list('students');
  }

  Future<Field?> _enrollmentGroup(BuildContext context) async {
    final groups = await api.list('groups');
    if (!context.mounted) return null;
    final choices = <Object, String>{
      for (final row in groups)
        if (row['id'] case final Object id)
          id: [
            recordName(row),
            row['departmentName'],
            row['academicYearLabel'],
          ].whereType<Object>().join(' · '),
    };
    if (choices.isEmpty) {
      notice(context, 'Créez un groupe pour inscrire des étudiants.');
      return null;
    }
    return Field('groupId', 'Groupe', choices: choices);
  }

  Command _addStudent() => Command('Ajouter', (context) async {
    final group = await _enrollmentGroup(context);
    if (group == null || !context.mounted) return;
    final saved = await editRecord(context, api, 'Ajouter un étudiant', [
      ..._names,
      const Field('cne', 'CNE', maximumLength: 20),
      const Field('cin', 'CIN', maximumLength: 20),
      const Field('birthDate', 'Date de naissance', type: FieldType.date),
      const Field(
        'phone',
        'Téléphone',
        type: FieldType.phone,
        hint: 'Ex. 06 45 23 07 50 ou +212645230750',
        normalize: _normalizePhone,
        validate: _validatePhone,
      ),
      group,
      ..._studentCredentials,
    ], onSubmit: (data) async => api.send('POST', 'students', data: data));
    if (saved != null && context.mounted) notice(context, 'Étudiant ajouté');
  }, icon: Icons.person_add_alt);

  Command _importStudents() => Command('Importer Excel', (context) async {
    final group = await _enrollmentGroup(context);
    if (group == null || !context.mounted) return;
    await importExcel(
      api,
      'students/import/excel',
      fields: [group],
      receiveTimeout: const Duration(minutes: 2),
    ).run(context);
  }, icon: Icons.upload_file);

  @override
  Widget build(BuildContext context) => Records(
    load: _load,
    titleOf: recordName,
    subtitleOf: (row) => [
      row['cne'],
      row['groupName'],
      row['departmentName'],
    ].whereType<Object>().join(' · '),
    tableTitle: 'Étudiant',
    columns: [
      RecordColumn('CNE', (row) => displayValue(row['cne'])),
      RecordColumn('Groupe', (row) => displayValue(row['groupName'])),
      RecordColumn(
        'Filière',
        (row) => displayValue(row['departmentName']),
        flex: 3,
      ),
      RecordColumn(
        'Statut',
        (row) => switch (row['enabled']) {
          true => 'Actif',
          false => 'Inactif',
          _ => '—',
        },
        tone: (row) =>
            row['enabled'] == true ? RecordTone.success : RecordTone.neutral,
      ),
    ],
    detailsOf: (row) => switch (row['enabled']) {
      true => const Align(
        alignment: Alignment.centerLeft,
        child: RecordStatus('Actif', RecordTone.success),
      ),
      false => const Align(
        alignment: Alignment.centerLeft,
        child: RecordStatus('Inactif', RecordTone.neutral),
      ),
      _ => const SizedBox.shrink(),
    },
    filters: const {
      'academicYearLabel': 'Année',
      'groupName': 'Groupe',
      'departmentName': 'Département',
      'enabled': 'Compte actif',
    },
    commands: [
      if (role == Role.admin) ...[
        _addStudent(),
        _importStudents(),
        exportFile(
          api,
          'Modèle Excel',
          'students/import/template',
          'modele_etudiants.xlsx',
        ),
        exportFile(api, 'Exporter Excel', 'export/students', 'etudiants.xlsx'),
        Command('Exporter un groupe ou département', (context) async {
          final values = await editRecord(
            context,
            api,
            'Filtres d’export',
            const [
              Field('groupId', 'Groupe', source: 'groups', required: false),
              Field(
                'departmentId',
                'Département',
                source: 'departments',
                required: false,
              ),
            ],
          );
          if (values == null || !context.mounted) return;
          values.removeWhere((_, value) => value == null);
          await exportFile(
            api,
            'Exporter',
            'export/students',
            'etudiants.xlsx',
            query: values,
          ).run(context);
        }, icon: Icons.download_outlined),
      ],
      if (role == Role.head)
        Command('Exporter Excel', (context) async {
          final dept = await api.object('departments/my');
          if (context.mounted) {
            await exportFile(
              api,
              'Export',
              'export/students',
              'etudiants.xlsx',
              query: {'departmentId': dept['id']},
            ).run(context);
          }
        }, icon: Icons.download_outlined),
    ],
    rowCommands: (row) {
      final path = 'students/${row['id']}';
      final enabled = row['enabled'] == true;
      return [
        if (role == Role.admin || role == Role.head)
          Command(
            'Relevé de notes',
            (context) => openTranscript(context, api, row['id']),
          ),
        if (role == Role.admin || role == Role.head)
          Command(
            'Résultats',
            (context) => openResults(context, api, row['id']),
          ),
        if (role == Role.admin) ...[
          formCommand(api, 'Modifier', 'PUT', path, const [
            ..._studentFields,
            Field('email', 'E-mail', type: FieldType.email),
          ], initial: row),
          formCommand(api, 'Changer de groupe', 'PUT', '$path/group', const [
            groupField,
          ], initial: row),
          mutate(
            api,
            enabled ? 'Désactiver le compte' : 'Activer le compte',
            'PATCH',
            '$path/enabled',
            body: {'enabled': !enabled},
          ),
          mutate(api, 'Supprimer', 'DELETE', path),
        ],
      ];
    },
  );
}

class TeacherDirectory extends StatelessWidget {
  const TeacherDirectory(this.api, {super.key});
  final ApiClient api;

  Future<void> _appointHead(BuildContext context, Json teacher) async {
    final departments = <Object, Json>{
      for (final row in await api.list('departments'))
        if (row['id'] case final Object id) id: row,
    };
    if (!context.mounted) return;
    if (departments.isEmpty) {
      notice(context, 'Créez une filière avant de nommer son chef.');
      return;
    }

    final selection = await editRecord(context, api, 'Nommer chef de filière', [
      Field(
        'departmentId',
        'Filière',
        choices: {
          for (final MapEntry(key: id, value: department)
              in departments.entries)
            id: [
              recordName(department),
              department['academicYearLabel'],
              department['headTeacherName'],
            ].whereType<Object>().join(' · '),
        },
      ),
    ]);
    if (selection == null || !context.mounted) return;

    final department = departments[selection['departmentId']]!;
    final currentHead = department['headTeacherId'];
    final replacesHead = currentHead != null && currentHead != teacher['id'];
    final teacherName = recordName(teacher);
    final departmentName = recordName(department);
    final confirmed = await confirm(
      context,
      'Confirmer la nomination',
      message:
          'Nommer $teacherName à la tête de la filière $departmentName ?'
          '${replacesHead ? '\n\n${department['headTeacherName'] ?? 'Le chef actuel'} retrouvera le rôle d’enseignant.' : ''}',
    );
    if (!confirmed || !context.mounted) return;

    await api.send(
      'PUT',
      'departments/${department['id']}/head-teacher',
      data: {'teacherId': teacher['id'], 'currentHeadTeacherId': currentHead},
    );
    if (context.mounted) notice(context, '$teacherName nommé chef de filière');
  }

  @override
  Widget build(BuildContext context) => Records(
    load: () => api.list('teachers'),
    titleOf: recordName,
    subtitleOf: (row) => [
      if (row['role'] == Role.head.code) 'Chef de filière',
      row['speciality'],
      row['email'],
    ].whereType<Object>().join(' · '),
    filters: const {'enabled': 'Compte actif', 'speciality': 'Spécialité'},
    commands: [
      Command('Ajouter', (context) async {
        final saved = await editRecord(
          context,
          api,
          'Ajouter un enseignant',
          const [..._teacherFields, ..._teacherCredentials],
          onSubmit: (data) async => api.send('POST', 'teachers', data: data),
        );
        if (saved != null && context.mounted) {
          notice(context, 'Enseignant ajouté');
        }
      }, icon: Icons.person_add_alt),
      importExcel(
        api,
        'teachers/import/excel',
        receiveTimeout: const Duration(minutes: 2),
      ),
      exportFile(
        api,
        'Modèle Excel',
        'teachers/import/template',
        'modele_enseignants.xlsx',
      ),
      exportFile(api, 'Exporter Excel', 'export/teachers', 'enseignants.xlsx'),
    ],
    rowCommands: (row) {
      final path = 'teachers/${row['id']}';
      final enabled = row['enabled'] == true;
      return [
        if (enabled && row['role'] != Role.head.code)
          Command(
            'Nommer chef de filière',
            (context) => _appointHead(context, row),
            icon: Icons.manage_accounts_outlined,
          ),
        inspectRecord(api, 'Résumé', '$path/summary'),
        Command(
          'Modules et groupes',
          (context) => Navigator.push<void>(
            context,
            MaterialPageRoute(
              builder: (_) => Scaffold(
                appBar: AppBar(title: Text(recordName(row))),
                body: SafeArea(child: TeacherAssignments(api, row['id'])),
              ),
            ),
          ),
        ),
        formCommand(api, 'Modifier', 'PUT', path, _teacherFields, initial: row),
        mutate(
          api,
          enabled ? 'Désactiver le compte' : 'Activer le compte',
          'PATCH',
          '$path/enabled',
          body: {'enabled': !enabled},
        ),
        mutate(api, 'Supprimer', 'DELETE', path),
      ];
    },
  );
}

class TeacherAssignments extends StatelessWidget {
  const TeacherAssignments(this.api, this.teacherId, {super.key});
  final ApiClient api;
  final Object teacherId;

  @override
  Widget build(BuildContext context) => Records(
    load: () => api.list('teacher-modules/teacher/$teacherId'),
    titleOf: (row) => row['moduleName'].toString(),
    subtitleOf: (row) => '${row['groupName']} · ${row['semesterName']}',
    commands: [
      formCommand(
        api,
        'Affecter',
        'POST',
        'teacher-modules',
        const [moduleField, groupField],
        fixed: {'teacherId': teacherId},
        icon: Icons.add,
      ),
    ],
    rowCommands: (row) => [
      formCommand(
        api,
        'Modifier l’affectation',
        'PUT',
        'teacher-modules',
        const [
          Field('newModuleId', 'Module', source: 'modules'),
          Field('newGroupId', 'Groupe', source: 'groups'),
        ],
        initial: {'newModuleId': row['moduleId'], 'newGroupId': row['groupId']},
        fixed: {
          'teacherId': teacherId,
          'oldModuleId': row['moduleId'],
          'oldGroupId': row['groupId'],
        },
      ),
      mutate(
        api,
        'Retirer l’affectation',
        'DELETE',
        'teacher-modules',
        query: {
          'teacherId': teacherId,
          'moduleId': row['moduleId'],
          'groupId': row['groupId'],
        },
      ),
    ],
  );
}

Future<void> openTranscript(BuildContext context, ApiClient api, Object id) =>
    Navigator.push<void>(
      context,
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: const Text('Relevé de notes')),
          body: SafeArea(child: TranscriptPage(api, studentId: id)),
        ),
      ),
    );

Future<void> openResults(BuildContext context, ApiClient api, Object id) =>
    Navigator.push<void>(
      context,
      MaterialPageRoute(
        builder: (_) => Scaffold(
          appBar: AppBar(title: const Text('Résultats')),
          body: SafeArea(child: StudentResults(api, studentId: id)),
        ),
      ),
    );

Future<Object> studentIdFor(ApiClient api, Object? id) async =>
    id ?? (await api.object('students/me'))['id'] as Object;

class TranscriptPage extends StatefulWidget {
  const TranscriptPage(this.api, {this.studentId, super.key});
  final ApiClient api;
  final Object? studentId;

  @override
  State<TranscriptPage> createState() => _TranscriptPageState();
}

class _TranscriptPageState extends State<TranscriptPage> {
  late Future<Json> _data = _load();

  Future<Json> _load() async {
    final id = await studentIdFor(widget.api, widget.studentId);
    return widget.api.object('students/$id/transcript');
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<Json>(
    future: _data,
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return LoadError(
          snapshot.error!,
          () => setState(() => _data = _load()),
        );
      }
      final data = snapshot.data;
      if (data == null) return const Center(child: CircularProgressIndicator());
      final api = widget.api;
      final id = data['studentId'];
      final semesters = (data['semesters'] as List<dynamic>? ?? [])
          .cast<Json>();
      return Records(
        header: Padding(
          padding: const EdgeInsets.all(12),
          child: Text(
            semesters.isEmpty && widget.studentId == null
                ? 'Le relevé sera disponible après publication par l’administration.'
                : '${recordName(data)} · Moyenne générale  ${displayValue(data['cumulativeAverage'])}',
            textAlign: TextAlign.center,
          ),
        ),
        load: () async {
          final updated = await _load();
          return (updated['semesters'] as List<dynamic>? ?? []).cast<Json>();
        },
        titleOf: (row) => row['semesterName'].toString(),
        subtitleOf: (row) =>
            '${displayValue(row['semesterAverage'])} / 20 · ${displayValue(row['result'])}',
        commands: [
          if (semesters.isNotEmpty && widget.studentId != null)
            exportFile(
              api,
              'Relevé PDF',
              'export/transcript/$id',
              'releve.pdf',
            ),
        ],
        rowCommands: (row) => [
          if (widget.studentId != null ||
              const {'VALIDATED', 'LOCKED'}.contains(row['deliberationStatus']))
            exportFile(
              api,
              'Relevé du semestre',
              'export/transcript/$id/semester/${row['semesterId']}',
              'releve_semestre.pdf',
            ),
        ],
      );
    },
  );
}

class StudentResults extends StatelessWidget {
  const StudentResults(this.api, {this.studentId, super.key});
  final ApiClient api;
  final Object? studentId;

  @override
  Widget build(BuildContext context) => Records(
    load: () async {
      final rows = await api.list(
        'deliberations/student/${await studentIdFor(api, studentId)}',
      );
      if (studentId != null) return rows;
      return rows.where((row) => row['status'] == 'LOCKED').toList();
    },
    titleOf: (row) => row['semesterName'].toString(),
    subtitleOf: (row) =>
        '${displayValue(row['semesterAverage'])} / 20 · ${displayValue(row['result'])}',
    filters: const {'status': 'Statut', 'result': 'Résultat'},
    rowCommands: (row) => [
      if (row['status'] == 'VALIDATED' || row['status'] == 'LOCKED')
        exportFile(
          api,
          'Relevé PDF',
          'export/transcript/${row['studentId']}/semester/${row['semesterId']}',
          'releve.pdf',
        ),
    ],
  );
}
