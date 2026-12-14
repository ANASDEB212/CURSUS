import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/services.dart' show MethodChannel;
import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart'
    show FlutterSecureStorage;
import 'package:grade_management/core/config/api_config.dart';
import 'package:grade_management/core/network/api_client.dart';
import 'package:grade_management/core/theme.dart';
import 'package:grade_management/features/academic/academic.dart';
import 'package:grade_management/features/auth/session.dart';
import 'package:grade_management/features/claims/claims.dart';
import 'package:grade_management/features/dashboard/dashboard.dart';
import 'package:grade_management/features/directory/directory.dart';
import 'package:grade_management/features/grades/grades.dart';
import 'package:grade_management/main.dart';
import 'package:share_plus/share_plus.dart' show XFile;

void main() {
  testWidgets(
    'tablet uses the sidebar and student table with searchable rows',
    (tester) async {
      tester.view.devicePixelRatio = 1;
      tester.view.physicalSize = const Size(960, 680);
      addTearDown(tester.view.resetDevicePixelRatio);
      addTearDown(tester.view.resetPhysicalSize);
      final store = _Store()
        ..session = const Session('access', 'refresh', 'admin', Role.admin);
      final api = _api(
        store,
        (options) async => switch (options.path) {
          'profile/me' => _json(200, {
            'role': Role.admin.code,
            'username': 'admin',
          }),
          'notifications/stream' => _json(403, {}),
          'students' => _json(200, [
            {
              'id': 15,
              'firstName': 'Lina',
              'lastName': 'Amrani',
              'cne': 'EX-001',
              'groupName': 'Groupe A',
              'enabled': true,
            },
          ]),
          _ => _json(200, []),
        },
      );
      await tester.pumpWidget(GradeApp(api));
      await tester.pumpAndSettle();
      expect(find.byType(NavigationBar), findsNothing);
      expect(
        tester.getCenter(find.text('Déconnexion')).dy,
        greaterThan(tester.getCenter(find.text('Profil')).dy),
      );
      await tester.tap(find.widgetWithText(ListTile, 'Étudiants'));
      await tester.pumpAndSettle();
      expect(find.text('CNE'), findsOneWidget);
      expect(find.text('EX-001'), findsOneWidget);
      await tester.enterText(find.byType(TextField), 'absent');
      await tester.pumpAndSettle();
      expect(find.text('Aucun résultat'), findsOneWidget);
      await tester.tap(find.text('Effacer'));
      await tester.pumpAndSettle();
      expect(find.text('Lina Amrani'), findsOneWidget);
      await tester.pumpWidget(const SizedBox.shrink());
      await tester.pump(const Duration(seconds: 30));
    },
  );

  testWidgets(
    'phone keeps the mark labels and zero visible with enlarged text',
    (tester) async {
      tester.view.devicePixelRatio = 1;
      tester.view.physicalSize = const Size(320, 670);
      addTearDown(tester.view.resetDevicePixelRatio);
      addTearDown(tester.view.resetPhysicalSize);
      final store = _Store()
        ..session = const Session('access', 'refresh', 'student', Role.student);
      final api = _api(
        store,
        (options) async => switch (options.path) {
          'profile/me' => _json(200, {'role': Role.student.code}),
          'students/me' => _json(200, {'id': 9}),
          'grades/student/9' => _json(200, [
            {
              'moduleName': 'Algorithmique',
              'ccGrade': 0,
              'efGrade': 12,
              'nfFinal': 6,
              'status': 'RETAKE',
              'hasTp': false,
            },
          ]),
          _ => _json(200, []),
        },
      );
      await tester.runAsync(api.restore);
      await tester.pumpWidget(
        MaterialApp(
          theme: myEstlTheme(Brightness.dark),
          builder: (context, child) => MediaQuery(
            data: MediaQuery.of(context)
                .copyWith(textScaler: const TextScaler.linear(1.6)),
            child: child!,
          ),
          home: Scaffold(body: MyGrades(api)),
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Algorithmique'), findsOneWidget);
      expect(find.text('CC'), findsOneWidget);
      expect(find.text('0'), findsOneWidget);
      expect(find.text('NF'), findsOneWidget);
      expect(find.text('TP'), findsNothing);
      expect(find.text('Rattrapage'), findsOneWidget);
      expect(tester.takeException(), isNull);
    },
  );

  test('dashboard greeting follows the local hour', () {
    final greetings = {
      (0, 0): 'Bonne nuit',
      (4, 59): 'Bonne nuit',
      (5, 0): 'Bonjour',
      (11, 59): 'Bonjour',
      (12, 0): 'Bon après-midi',
      (17, 59): 'Bon après-midi',
      (18, 0): 'Bonsoir',
      (21, 59): 'Bonsoir',
      (22, 0): 'Bonne nuit',
      (23, 59): 'Bonne nuit',
    };
    for (final entry in greetings.entries) {
      final (hour, minute) = entry.key;
      expect(
        Dashboard.greetingAt(DateTime(2026, 12, 14, hour, minute)),
        entry.value,
      );
    }
  });

  for (final role in Role.values) {
    testWidgets(
      'clicked details show database IDs only to admins for ${role.name}',
      (tester) async {
        final store = _Store()
          ..session = Session('access', 'refresh', 'staff', role);
        final api = _api(store, (options) async {
          if (options.path == 'profile/me') {
            return _json(200, {
              'role': role.code,
              'firstName': 'Profil',
              'lastName': 'Test',
              'userId': 9181,
              'username': 'staff',
              'grades': [
                {
                  'id': 9182,
                  'moduleId': 9183,
                  'student_id': 9184,
                  'moduleName': 'Algorithmique',
                  'nfFinal': 14,
                },
              ],
            });
          }
          if (options.path == 'notifications/stream') return _json(403, {});
          if (options.path == 'students/me') return _json(200, {'id': 1});
          if (options.path == 'departments/my') return _json(200, {'id': 1});
          return _json(200, []);
        });
        await tester.pumpWidget(GradeApp(api));
        await tester.pumpAndSettle();
        await tester.tap(find.text('Plus'));
        await tester.pumpAndSettle();
        final drawer = find.byType(Drawer);
        final profile = find.descendant(
          of: drawer,
          matching: find.text('Profil'),
        );
        await tester.scrollUntilVisible(
          profile,
          250,
          scrollable: find.descendant(
            of: drawer,
            matching: find.byType(Scrollable),
          ),
        );
        await tester.pumpAndSettle();
        await tester.tap(profile);
        await tester.pumpAndSettle();
        await tester.tap(find.text('Profil Test'));
        await tester.pumpAndSettle();
        expect(find.textContaining('Identifiant  staff'), findsOneWidget);
        await tester.tap(find.text('Grades (1)'));
        await tester.pumpAndSettle();
        expect(find.textContaining('Algorithmique'), findsOneWidget);
        expect(find.textContaining('Note finale  14'), findsOneWidget);
        for (final id in ['9181', '9182', '9183', '9184']) {
          expect(
            find.textContaining(id),
            role == Role.admin ? findsOneWidget : findsNothing,
          );
        }
        await tester.pumpWidget(const SizedBox.shrink());
        await tester.pump(const Duration(seconds: 30));
      },
    );
  }

  for (final role in [Role.teacher, Role.head]) {
    testWidgets(
      'retake entry lists only module retake students for ${role.name}',
      (tester) async {
        final store = _Store()
          ..session = Session('access', 'refresh', 'staff', role);
        final submissions = <Json>[];
        final api = _api(
          store,
          (options) async => switch (options.path) {
            'departments/my' => _json(200, {'id': 2}),
            'teachers/me/modules' => _json(200, [
              {
                'groupId': 11,
                'groupName': 'Groupe test',
                'moduleId': 10,
                'moduleName': 'Algorithmique',
                'semesterId': 3,
              },
            ]),
            'grade-periods' || 'grade-periods/active' => _json(200, [
              {
                'type': 'RETAKE',
                'semesterId': 3,
                'openDate': '2020-01-01T00:00:00',
              },
            ]),
            'grades/group/11' => _json(200, [
              {
                'id': 17,
                'moduleId': 10,
                'studentName': 'À rattraper',
                'studentCne': 'CNE17',
                'status': 'RETAKE',
              },
              {
                'id': 18,
                'moduleId': 10,
                'studentName': 'Déjà saisi',
                'status': 'VALIDATED',
                'isRetakeDone': true,
              },
              {
                'id': 19,
                'moduleId': 10,
                'studentName': 'Validé en normale',
                'status': 'VALIDATED',
              },
              {
                'id': 20,
                'moduleId': 20,
                'studentName': 'Autre module',
                'status': 'RETAKE',
              },
            ]),
            'grades/17/retake' => (() {
              submissions.add(options.data as Json);
              return _json(200, {});
            })(),
            _ => _json(200, []),
          },
        );
        await tester.runAsync(api.restore);
        await tester.pumpWidget(
          MaterialApp(home: Scaffold(body: StaffGrades(api, role))),
        );
        await tester.pumpAndSettle();
        expect(find.text('Importer Excel'), findsOneWidget);
        expect(find.text('Modèle Excel'), findsOneWidget);
        expect(find.text('À rattraper'), findsOneWidget);
        expect(find.text('Déjà saisi'), findsOneWidget);
        expect(find.text('Validé en normale'), findsNothing);
        expect(find.text('Autre module'), findsNothing);

        Future<void> pumpDialog() async {
          await tester.pump();
          await tester.pump(const Duration(milliseconds: 400));
        }

        await tester.tap(find.text('Ajouter une note de rattrapage'));
        await pumpDialog();
        await tester.tap(
          find.descendant(
            of: find.byType(AlertDialog),
            matching: find.text('Étudiant'),
          ),
        );
        await pumpDialog();
        // The summary list behind the picker still shows the completed retake.
        expect(find.text('Déjà saisi'), findsOneWidget);
        await tester.tap(find.text('À rattraper · CNE17').last);
        await pumpDialog();
        final note = find.widgetWithText(
          TextField,
          'Note de rattrapage (0–20)',
        );
        await tester.enterText(note, '12,5');
        await tester.tap(find.text('Valider'));
        await tester.pumpAndSettle();
        expect(submissions.single, {'retakeGrade': 12.5});
      },
    );
  }

  for (final role in [Role.teacher, Role.head]) {
    testWidgets(
      'rejecting an assigned claim hides the corrected grade for ${role.name}',
      (tester) async {
        final store = _Store()
          ..session = Session('access', 'refresh', 'staff', role);
        final decisions = <Json>[];
        final api = _api(store, (options) async {
          switch (options.path) {
            case 'claim-periods/active':
              return _json(200, [
                {'id': 1},
              ]);
            case 'departments/my':
              return _json(200, {'id': 2});
            case 'claims/teacher/assigned':
              return _json(200, [
                {
                  'id': 7,
                  'moduleName': 'Algorithmique',
                  'status': 'UNDER_REVIEW',
                },
              ]);
            case 'claims/7/teacher-review':
              decisions.add(options.data as Json);
              return _json(200, {});
            default:
              return _json(200, []);
          }
        });
        await tester.runAsync(api.restore);
        await tester.pumpWidget(
          MaterialApp(home: Scaffold(body: ClaimsPage(api, role))),
        );
        await tester.pumpAndSettle();
        await tester.tap(find.byTooltip('Actions'));
        await tester.pumpAndSettle();

        Future<void> pumpDialog() async {
          // The records page keeps its progress indicator active behind the dialog.
          await tester.pump();
          await tester.pump(const Duration(milliseconds: 400));
        }

        await tester.tap(find.text('Examiner la réclamation'));
        await pumpDialog();

        final grade = find.byWidgetPredicate(
          (widget) =>
              widget is TextField &&
              widget.decoration?.labelText == 'Note corrigée (0–20)',
        );
        final decision = find.byType(DropdownButtonFormField<Object>);
        expect(grade, findsNothing);
        await tester.tap(decision);
        await pumpDialog();
        await tester.tap(find.text('Accepter').last);
        await pumpDialog();
        expect(grade, findsOneWidget);
        await tester.enterText(grade, '16');
        await tester.tap(decision);
        await pumpDialog();
        await tester.tap(find.text('Rejeter').last);
        await pumpDialog();
        expect(grade, findsNothing);
        await tester.tap(find.text('Valider'));
        await tester.pumpAndSettle();
        expect(decisions.single['decision'], 'REJECTED');
        expect(decisions.single.containsKey('correctedGrade'), isFalse);
      },
    );
  }

  testWidgets('admin grades offer only Excel export and deletion', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final api = _api(
      store,
      (options) async => switch (options.path) {
        'profile/me' => _json(200, {'role': Role.admin.code}),
        'groups' => _json(200, [
          {'id': 11, 'name': 'Groupe test', 'departmentId': 1},
        ]),
        'modules' => _json(200, [
          {
            'id': 10,
            'name': 'Algorithmique',
            'departmentId': 1,
            'semesterId': 3,
          },
        ]),
        'grade-periods/active' => _json(200, [
          {'type': 'NORMAL', 'semesterId': 3},
          {'type': 'RETAKE', 'semesterId': 3},
        ]),
        'grades/group/11' => _json(200, [
          {
            'id': 17,
            'moduleId': 10,
            'studentName': 'Étudiant test',
            'status': 'RETAKE',
          },
        ]),
        _ => _json(200, []),
      },
    );
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: StaffGrades(api, Role.admin))),
    );
    await tester.pumpAndSettle();
    expect(find.text('Exporter Excel'), findsOneWidget);
    expect(find.text('Supprimer les notes du module'), findsOneWidget);
    expect(find.text('Saisir une note'), findsNothing);
    expect(find.text('Importer Excel'), findsNothing);
    expect(find.text('Modèle Excel'), findsNothing);
    await tester.tap(find.byTooltip('Actions'));
    await tester.pumpAndSettle();
    expect(find.text('Supprimer'), findsOneWidget);
    expect(find.text('Modifier la note'), findsNothing);
    expect(find.text('Saisir le rattrapage'), findsNothing);
  });

  testWidgets(
    'grade period actions separate open, closed and scheduled periods',
    (tester) async {
      final store = _Store()
        ..session = const Session('access', 'refresh', 'admin', Role.admin);
      final now = DateTime.now();
      Json period(
        int id,
        String name,
        int start,
        int end, {
        bool locked = false,
      }) => {
        'id': id,
        'semesterId': id,
        'semesterName': name,
        'type': 'NORMAL',
        'isLocked': locked,
        'openDate': now.add(Duration(days: start)).toIso8601String(),
        'closeDate': now.add(Duration(days: end)).toIso8601String(),
      };
      final open = period(1, 'Période ouverte', -1, 1);
      final api = _api(
        store,
        (options) async => switch (options.path) {
          'profile/me' => _json(200, {'role': Role.admin.code}),
          'grade-periods' => _json(200, [
            open,
            period(2, 'Période clôturée', -2, -1, locked: true),
            period(3, 'Période expirée', -2, -1),
            period(4, 'Période à venir', 1, 2),
          ]),
          'grade-periods/active' => _json(200, [open]),
          _ => _json(200, []),
        },
      );
      await tester.runAsync(api.restore);
      await tester.pumpWidget(
        MaterialApp(home: Scaffold(body: GradePeriods(api, Role.admin))),
      );
      await tester.pumpAndSettle();

      Future<void> checkActions(
        String title, {
        bool lock = false,
        bool extend = false,
      }) async {
        final tile = find.ancestor(
          of: find.text(title),
          matching: find.byType(ListTile),
        );
        final actions = find.descendant(
          of: tile,
          matching: find.byTooltip('Actions'),
        );
        await tester.ensureVisible(actions);
        await tester.tap(actions);
        await tester.pumpAndSettle();
        expect(find.text('Verrouiller'), lock ? findsOneWidget : findsNothing);
        expect(find.text('Prolonger'), extend ? findsOneWidget : findsNothing);
        expect(find.text('Déverrouiller'), findsNothing);
        await tester.binding.handlePopRoute();
        await tester.pumpAndSettle();
      }

      await checkActions('Période ouverte', lock: true);
      await checkActions('Période clôturée', extend: true);
      await checkActions('Période expirée', extend: true);
      await checkActions('Période à venir');
    },
  );

  testWidgets(
    'department head can grade their own assignment in another department',
    (tester) async {
      final store = _Store()
        ..session = const Session('access', 'refresh', 'chef', Role.head);
      final submissions = <Json>[];
      var open = false;
      final api = _api(store, (options) async {
        if (options.method == 'POST' && options.path == 'grades') {
          submissions.add(options.data as Json);
          return _json(200, {});
        }
        return switch (options.path) {
          'profile/me' => _json(200, {'role': Role.head.code}),
          'departments/my' => _json(200, {'id': 2}),
          'groups/department/2' => _json(200, [
            {'id': 22, 'name': 'Groupe de la filière', 'departmentId': 2},
          ]),
          'modules' => _json(200, [
            {
              'id': 10,
              'name': 'Algorithmique',
              'departmentId': 1,
              'semesterId': 3,
              'hasTp': false,
            },
            {'id': 20, 'name': 'Réseaux', 'departmentId': 2, 'semesterId': 3},
          ]),
          'teachers/me/modules' => _json(200, [
            {
              'groupId': 11,
              'groupName': 'Mon groupe',
              'moduleId': 10,
              'moduleName': 'Algorithmique',
              'semesterId': 3,
            },
          ]),
          'grade-periods/active' => _json(200, [
            if (open) {'type': 'NORMAL', 'semesterId': 3, 'isLocked': false},
          ]),
          'students' => _json(200, [
            {'id': 4, 'firstName': 'Étudiant test', 'groupId': 11},
          ]),
          _ => _json(200, []),
        };
      });
      await tester.runAsync(api.restore);
      await tester.pumpWidget(
        MaterialApp(home: Scaffold(body: StaffGrades(api, Role.head))),
      );
      await tester.pumpAndSettle();
      expect(find.text('Mon groupe'), findsOneWidget);
      expect(find.text('Algorithmique'), findsOneWidget);
      expect(find.text('Saisie fermée pour ce semestre'), findsOneWidget);
      expect(find.text('Saisir une note'), findsNothing);
      expect(find.text('Modèle Excel'), findsOneWidget);
      expect(find.text('Importer Excel'), findsNothing);

      open = true;
      await tester.tap(find.byTooltip('Actualiser les périodes'));
      await tester.pumpAndSettle();
      expect(find.text('Importer Excel'), findsOneWidget);
      await tester.tap(find.text('Saisir une note'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      expect(find.text('Travaux pratiques (0–20)'), findsNothing);
      await tester.tap(find.text('Étudiant'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('Étudiant test').last);
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      final cc = find.byWidgetPredicate(
        (widget) =>
            widget is TextField &&
            widget.decoration?.labelText == 'Contrôle continu (0–20)',
      );
      await tester.enterText(cc, '14');
      await tester.tap(find.text('Valider'));
      await tester.pumpAndSettle();
      expect(submissions.single['studentId'], 4);
      expect(submissions.single['moduleId'], 10);
      expect(submissions.single['ccGrade'], 14);

      await tester.tap(find.text('Mon groupe'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Groupe de la filière').last);
      await tester.pumpAndSettle();
      expect(find.text('Réseaux'), findsOneWidget);
      expect(find.text('Importer Excel'), findsNothing);
      expect(find.text('Modèle Excel'), findsNothing);
    },
  );

  for (final validated in [false, true]) {
    testWidgets(
      'head dashboard loads department overview independently of results ($validated)',
      (tester) async {
        tester.view.devicePixelRatio = 1;
        tester.view.physicalSize = const Size(800, 860);
        addTearDown(tester.view.resetDevicePixelRatio);
        addTearDown(tester.view.resetPhysicalSize);
        final stats = Completer<ResponseBody>();
        final store = _Store()
          ..session = const Session('access', 'refresh', 'chef', Role.head);
        final api = _api(
          store,
          (options) async => switch (options.path) {
            'profile/me' => _json(200, {
              'username': 'chef',
              'role': Role.head.code,
            }),
            'academic-years' => _json(200, [
              {'label': '2026-2027', 'isCurrent': true},
              {'label': '2027-2028', 'isCurrent': false},
            ]),
            'departments/my' => _json(200, {
              'id': 8,
              'name': 'Génie informatique',
            }),
            'students/department/8' => _json(
              200,
              List.generate(5, (id) => {'id': id}),
            ),
            'modules' => _json(200, [
              {'id': 1, 'departmentId': 8},
              {'id': 2, 'departmentId': 8},
              {'id': 3, 'departmentId': 9},
            ]),
            'groups/department/8' => _json(200, [
              {'id': 4},
            ]),
            'stats/department/8' => await stats.future,
            _ => throw StateError('Unexpected API request ${options.path}'),
          },
        );
        await tester.runAsync(api.restore);
        await tester.pumpWidget(
          MaterialApp(home: Scaffold(body: Dashboard(api, Role.head))),
        );
        await tester.pumpAndSettle();
        expect(find.text('Génie informatique'), findsOneWidget);
        expect(find.text('2026-2027'), findsOneWidget);
        expect(find.text('2027-2028'), findsNothing);

        void expectMetric(String label, String count) {
          final card = find.ancestor(
            of: find.text(label),
            matching: find.byType(Card),
          );
          expect(
            find.descendant(of: card, matching: find.text(count)),
            findsOneWidget,
          );
        }

        expectMetric('Étudiants', '5');
        expectMetric('Modules', '2');
        expectMetric('Groupes', '1');
        expect(find.text('Moyenne'), findsNothing);

        stats.complete(
          validated
              ? _json(200, {
                  'overallAverageGrade': 13.5,
                  'deliberationsTotal': 5,
                  'successRate': 80,
                })
              : _json(403, {
                  'message': 'Les statistiques ne sont pas disponibles.',
                }),
        );
        await tester.pumpAndSettle();
        expectMetric('Étudiants', '5');
        if (validated) {
          expectMetric('Moyenne', '13.50');
          expect(find.text('Taux de réussite  80.0%'), findsOneWidget);
        } else {
          expect(
            find.text(
              'Statistiques disponibles après validation des délibérations.',
            ),
            findsOneWidget,
          );
          expect(find.text('Moyenne'), findsNothing);
        }
      },
    );
  }

  testWidgets('teacher dashboard shows only the active academic year', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'teacher', Role.teacher);
    final api = _api(
      store,
      (options) async => switch (options.path) {
        'profile/me' => _json(200, {
          'username': 'teacher',
          'role': 'ROLE_TEACHER',
        }),
        'academic-years' => _json(200, [
          {'label': '2027-2028', 'isCurrent': false},
          {'label': '2026-2027', 'isCurrent': true},
        ]),
        _ => _json(200, []),
      },
    );
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: Dashboard(api, Role.teacher))),
    );
    await tester.pumpAndSettle();
    expect(find.text('Année universitaire active'), findsOneWidget);
    expect(find.text('2026-2027'), findsOneWidget);
    expect(find.text('2027-2028'), findsNothing);
  });

  testWidgets('configures a private IP and restores it when reopened', (
    tester,
  ) async {
    FlutterSecureStorage.setMockInitialValues({});

    await tester.pumpWidget(const ServerApp());
    await tester.pumpAndSettle();
    await tester.tap(find.text('Configurer le serveur'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), '8.8.8.8');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Saisissez une IPv4'), findsOneWidget);

    await tester.enterText(find.byType(TextField), '192.168.1.100');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(find.text('Se connecter'), findsOneWidget);
    expect(await ApiConfig.load(), Uri.parse('http://192.168.1.100:8080/api/'));

    await tester.pumpWidget(const SizedBox.shrink());
    await tester.pumpWidget(const ServerApp());
    await tester.pumpAndSettle();
    await tester.tap(find.text('Adresse du serveur'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField).last, '192.168.8.20');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(find.text('Se connecter'), findsOneWidget);
    expect(await ApiConfig.load(), Uri.parse('http://192.168.8.20:8080/api/'));
  });

  test('accepts HTTPS and private IPv4 HTTP API origins', () {
    expect(
      ApiConfig.parse(' http://192.168.1.100:8080/api ').toString(),
      'http://192.168.1.100:8080/api/',
    );
    expect(ApiConfig.parse('https://grades.example.org/api/').scheme, 'https');
    for (final url in [
      '',
      'http://127.0.0.1:8080/api',
      'http://localhost:8080/api',
      'http://8.8.8.8:8080/api',
      'http://172.32.0.1/api',
      'https://grades.example.org/',
      'https://grades.example.org/api?foo=x',
      'https://user@grades.example.org/api',
      'http://192.168.1.100:99999/api',
    ]) {
      expect(() => ApiConfig.parse(url), throwsFormatException, reason: url);
    }
  });

  test(
    'concurrent 401 requests refresh once and replay with fresh access token',
    () async {
      final refreshArrived = Completer<void>();
      final gate = Completer<void>();
      var refreshCalls = 0;
      var expiredRequests = 0;
      final store = _Store();
      final api = _api(store, (options) async {
        if (options.path == 'auth/login') {
          return _json(200, _tokens('old', 'refresh-old'));
        }
        if (options.path == 'auth/refresh') {
          refreshCalls++;
          expect(options.headers['Authorization'], isNull);
          expect(options.data, {'refreshToken': 'refresh-old'});
          refreshArrived.complete();
          await gate.future;
          return _json(200, _tokens('new', 'refresh-new'));
        }
        final authorization = options.headers['Authorization'];
        if (authorization == 'Bearer old') {
          expiredRequests++;
          return _json(401, {});
        }
        expect(authorization, 'Bearer new');
        return _json(200, []);
      });
      await api.login('student', 'password');
      final requests = Future.wait([
        api.list('grades/student/1'),
        api.list('notifications/me'),
      ]);
      await refreshArrived.future;
      gate.complete();
      expect(await requests, [[], []]);
      expect(expiredRequests, 2);
      expect(refreshCalls, 1);
      expect(store.session?.refreshToken, 'refresh-new');
    },
  );

  test('HTTP 403 does not refresh an authenticated user', () async {
    final paths = <String>[];
    final api = _api(_Store(), (options) async {
      paths.add(options.path);
      return options.path == 'auth/login'
          ? _json(200, _tokens('old', 'refresh'))
          : _json(403, {});
    });
    await api.login('student', 'password');
    await expectLater(api.list('teachers'), throwsA(isA<DioException>()));
    expect(paths, ['auth/login', 'teachers']);
    expect(api.session, isNotNull);
  });

  test('a rejected refresh removes the persisted session', () async {
    final store = _Store();
    final api = _api(
      store,
      (options) async => options.path == 'auth/login'
          ? _json(200, _tokens('old', 'refresh'))
          : _json(401, {}),
    );
    await api.login('student', 'password');
    await expectLater(
      api.list('notifications/me'),
      throwsA(isA<DioException>()),
    );
    expect(store.session, isNull);
    expect(api.session, isNull);
  });

  test(
    'logout while refreshing prevents the old session from being restored',
    () async {
      final started = Completer<void>();
      final release = Completer<void>();
      final store = _Store();
      final api = _api(store, (options) async {
        if (options.path == 'auth/login') {
          return _json(200, _tokens('old', 'refresh-old'));
        }
        if (options.path == 'auth/refresh') {
          started.complete();
          await release.future;
          return _json(200, _tokens('new', 'refresh-new'));
        }
        return _json(401, {});
      });
      await api.login('student', 'password');
      final assertion = expectLater(
        api.list('notifications/me'),
        throwsA(isA<DioException>()),
      );
      await started.future;
      await api.logout();
      release.complete();
      await assertion;
      expect(api.session, isNull);
      expect(store.session, isNull);
    },
  );

  testWidgets(
    'sign-in validates empty fields and exposes both recovery steps',
    (tester) async {
      final api = _api(
        _Store(),
        (_) async => throw StateError('Unexpected network request'),
      );
      await tester.pumpWidget(GradeApp(api));
      await tester.pumpAndSettle();
      expect(find.text('MyESTL'), findsOneWidget);
      expect(find.text('Mot de passe oublié ?'), findsOneWidget);
      expect(find.text('J’ai reçu un code'), findsNothing);
      await tester.tap(find.text('Mot de passe oublié ?'));
      await tester.pumpAndSettle();
      expect(find.text('Demander un code'), findsOneWidget);
      await tester.tap(find.text('J’ai reçu un code'));
      await tester.pumpAndSettle();
      expect(find.text('Code de réinitialisation'), findsOneWidget);
      await tester.tap(find.text('Annuler'));
      await tester.pumpAndSettle();
      await tester.ensureVisible(
        find.widgetWithText(FilledButton, 'Se connecter'),
      );
      await tester.tap(find.widgetWithText(FilledButton, 'Se connecter'));
      await tester.pumpAndSettle();
      expect(find.text('Identifiant obligatoire'), findsOneWidget);
      expect(find.text('Mot de passe obligatoire'), findsOneWidget);
    },
  );

  testWidgets('sign-in shows only the site, social links and phone contacts', (
    tester,
  ) async {
    tester.view.devicePixelRatio = 1;
    tester.view.physicalSize = const Size(360, 720);
    addTearDown(tester.view.resetDevicePixelRatio);
    addTearDown(tester.view.resetPhysicalSize);
    const launcher = MethodChannel('plugins.flutter.io/url_launcher');
    final messenger =
        TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
    final launched = <String>[];
    messenger.setMockMethodCallHandler(launcher, (call) async {
      expect(call.method, 'launch');
      launched.add(call.arguments['url'] as String);
      return true;
    });
    addTearDown(() => messenger.setMockMethodCallHandler(launcher, null));
    final api = _api(
      _Store(),
      (_) async => throw StateError('Unexpected network request'),
    );
    await tester.pumpWidget(GradeApp(api));
    await tester.pumpAndSettle();
    expect(
      find.text('École Supérieure de Technologie de Laâyoune'),
      findsNothing,
    );
    expect(
      find.text('Quartier 25 Mars · BP 3007\nLaâyoune, Maroc'),
      findsNothing,
    );

    final links = {
      find.text('www.estl.ac.ma'): 'https://www.estl.ac.ma/',
      find.byTooltip('Instagram'): 'https://www.instagram.com/est.laayoune',
      find.byTooltip('Facebook'): 'https://www.facebook.com/share/1A6vWrKidD/',
      find.text('+212 6 58 56 60 33'): 'tel:+212658566033',
    };
    for (final link in links.keys) {
      await tester.ensureVisible(link);
      await tester.pumpAndSettle();
      await tester.tap(link);
      await tester.pumpAndSettle();
    }
    expect(launched, links.values.toList());
  });

  testWidgets('the drawer signs out beneath the profile after confirmation', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final api = _api(store, (options) async {
      if (options.path == 'notifications/stream') return _json(403, {});
      if (options.path == 'profile/me') {
        return _json(200, {'username': 'admin', 'role': 'ROLE_ADMIN'});
      }
      return _json(200, []);
    });
    await tester.pumpWidget(GradeApp(api));
    await tester.pumpAndSettle();
    final bar = tester.widget<NavigationBar>(find.byType(NavigationBar));
    expect(
      bar.destinations.whereType<NavigationDestination>().map(
        (item) => item.label,
      ),
      ['Accueil', 'Notes', 'Réclamations', 'Plus'],
    );
    expect(find.text('Déconnexion'), findsNothing);

    Future<void> openLogout() async {
      await tester.tap(find.text('Plus'));
      await tester.pumpAndSettle();
      final drawer = find.byType(Drawer);
      final logout = find.descendant(
        of: drawer,
        matching: find.text('Déconnexion'),
      );
      await tester.scrollUntilVisible(
        logout,
        250,
        scrollable: find.descendant(
          of: drawer,
          matching: find.byType(Scrollable),
        ),
      );
      await tester.pumpAndSettle();
      final profile = find.descendant(
        of: drawer,
        matching: find.text('Profil'),
      );
      expect(
        tester.getCenter(logout).dy,
        greaterThan(tester.getCenter(profile).dy),
      );
      await tester.tap(logout);
      await tester.pumpAndSettle();
      expect(find.text('Se déconnecter'), findsOneWidget);
    }

    await openLogout();
    await tester.tap(find.text('Annuler'));
    await tester.pumpAndSettle();
    expect(store.session, isNotNull);
    await openLogout();
    await tester.tap(find.text('Confirmer'));
    await tester.pumpAndSettle();
    expect(find.text('Se connecter'), findsOneWidget);
    expect(store.session, isNull);
    await tester.pump(const Duration(seconds: 30));
  });

  testWidgets(
    'teacher form validates, keeps corrections, and submits normalized data',
    (tester) async {
      final store = _Store()
        ..session = const Session('access', 'refresh', 'admin', Role.admin);
      final submissions = <Json>[];
      final api = _api(store, (options) async {
        if (options.path == 'profile/me') {
          return _json(200, {'role': 'ROLE_ADMIN'});
        }
        if (options.method == 'POST' && options.path == 'teachers') {
          final data = options.data as Json;
          submissions.add(data);
          if (submissions.length == 1) {
            return _json(400, {
              'message': 'Validation failed',
              'errors': {'email': 'E-mail indisponible'},
            });
          }
          return _json(201, {'id': 1, ...data});
        }
        return _json(200, submissions.length < 2 ? [] : [submissions.last]);
      });
      await tester.runAsync(api.restore);
      await tester.pumpWidget(
        MaterialApp(home: Scaffold(body: TeacherDirectory(api))),
      );
      await tester.pumpAndSettle();

      Future<void> pumpDialog() async {
        // The directory keeps its progress indicator active behind the dialog.
        await tester.pump();
        await tester.pump(const Duration(milliseconds: 400));
      }

      await tester.tap(find.text('Ajouter'));
      await pumpDialog();
      await tester.tap(find.text('Valider'));
      await pumpDialog();
      expect(find.text('Champ obligatoire'), findsWidgets);
      expect(submissions, isEmpty);

      Finder field(String label) => find.byWidgetPredicate(
        (widget) =>
            widget is TextField && widget.decoration?.labelText == label,
      );
      Future<void> enter(String label, String value) async {
        await tester.ensureVisible(field(label));
        await tester.enterText(field(label), value);
      }

      await enter('Prénom', 'Test');
      await enter('Nom', 'Enseignant');
      await enter('Téléphone', '06 45 23 07 50');
      await enter('Spécialité', 'Informatique');
      await enter('Grade', 'PA');
      await enter('Identifiant', 'testprof');
      await enter('Adresse e-mail', 'test@example.org');
      await enter('Mot de passe', 'simplepassword');
      await tester.tap(find.text('Valider'));
      await pumpDialog();
      expect(
        find.text('L’adresse doit se terminer par @edu.uiz.ac.ma.'),
        findsOneWidget,
      );
      expect(
        find.text('Ajoutez une majuscule, un chiffre et un caractère spécial.'),
        findsOneWidget,
      );
      expect(submissions, isEmpty);

      await enter('Prénom', 'A' * 51);
      await enter('Adresse e-mail', 'test@EDU.UIZ.AC.MA');
      await enter('Mot de passe', 'Exemple9!');
      await tester.tap(find.text('Valider'));
      await pumpDialog();
      expect(find.text('50 caractères maximum').hitTestable(), findsOneWidget);
      expect(submissions, isEmpty);

      await enter('Prénom', 'Test');
      await tester.ensureVisible(field('Mot de passe'));
      await tester.tap(find.text('Valider'));
      await pumpDialog();
      expect(submissions.single['phone'], '+212645230750');
      expect(submissions.single['email'], 'test@edu.uiz.ac.ma');
      expect(find.text('E-mail indisponible').hitTestable(), findsOneWidget);
      expect(
        (tester.widget<TextField>(field('Prénom'))).controller?.text,
        'Test',
      );

      await enter('Adresse e-mail', 'test2@edu.uiz.ac.ma');
      await enter('Téléphone', '212645230750');
      await tester.tap(find.text('Valider'));
      await tester.pumpAndSettle();
      expect(submissions.last['email'], 'test2@edu.uiz.ac.ma');
      expect(submissions.last['phone'], '+212645230750');
      expect(find.text('Ajouter un enseignant'), findsNothing);
      expect(find.text('Test Enseignant'), findsOneWidget);
    },
  );

  testWidgets('admin confirms a replacement before appointing a teacher', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final assignments = <Json>[];
    final api = _api(store, (options) async {
      switch (options.path) {
        case 'profile/me':
          return _json(200, {'role': Role.admin.code});
        case 'teachers':
          return _json(200, [
            {
              'id': 3,
              'firstName': 'Nadia',
              'lastName': 'Amrani',
              'enabled': true,
              'role': assignments.isEmpty ? Role.teacher.code : Role.head.code,
            },
          ]);
        case 'departments':
          return _json(200, [
            {
              'id': 4,
              'name': 'Informatique',
              'academicYearLabel': '2026–2027',
              'headTeacherId': 7,
              'headTeacherName': 'Samir Saidi',
            },
          ]);
        case 'departments/4/head-teacher':
          expect(options.method, 'PUT');
          assignments.add(options.data as Json);
          return _json(200, {'id': 4, 'headTeacherId': 3});
        default:
          throw StateError('Unexpected API request ${options.path}');
      }
    });
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: TeacherDirectory(api))),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Actions'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Nommer chef de filière'));

    Future<void> pumpDialog() async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
    }

    await pumpDialog();
    await tester.tap(find.text('Filière'));
    await pumpDialog();
    await tester.tap(find.text('Informatique · 2026–2027 · Samir Saidi').last);
    await pumpDialog();
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(
      find.textContaining('Samir Saidi retrouvera le rôle'),
      findsOneWidget,
    );
    expect(assignments, isEmpty);
    await tester.tap(find.text('Confirmer'));
    await tester.pumpAndSettle();
    expect(assignments, [
      {'teacherId': 3, 'currentHeadTeacherId': 7},
    ]);
    expect(find.text('Chef de filière'), findsOneWidget);
  });

  testWidgets('semester creation keeps the form open after a server error', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final attempts = <Json>[];
    final api = _api(store, (options) async {
      if (options.path == 'profile/me') {
        return _json(200, {'role': Role.admin.code});
      }
      if (options.path == 'academic-years') {
        return _json(200, [
          {'id': 12, 'label': '2026–2027'},
        ]);
      }
      if (options.path == 'semesters' && options.method == 'POST') {
        attempts.add(options.data as Json);
        return attempts.length == 1
            ? _json(400, {'message': 'Vérifiez les données du semestre.'})
            : _json(201, {'id': 8, ...attempts.last});
      }
      if (options.path == 'semesters') {
        return _json(
          200,
          attempts.length > 1
              ? [
                  {'id': 8, ...attempts.last},
                ]
              : [],
        );
      }
      throw StateError('Unexpected API request ${options.path}');
    });
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(body: CatalogPage(api, AcademicCatalog.semesters)),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Ajouter'));

    Future<void> pumpDialog() async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
    }

    await pumpDialog();
    final name = find.byWidgetPredicate(
      (widget) => widget is TextField && widget.decoration?.labelText == 'Nom',
    );
    await tester.enterText(name, 'A' * 51);
    await tester.tap(find.text('Numéro de semestre'));
    await pumpDialog();
    await tester.tap(find.text('1').last);
    await pumpDialog();
    await tester.tap(find.text('Année universitaire'));
    await pumpDialog();
    await tester.tap(find.text('2026–2027').last);
    await pumpDialog();
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(find.text('50 caractères maximum'), findsOneWidget);
    expect(attempts, isEmpty);

    await tester.enterText(name, 'Semestre 1');
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(find.text('Nouveau semestre'), findsOneWidget);
    expect(find.text('Vérifiez les données du semestre.'), findsOneWidget);
    expect(tester.widget<TextField>(name).controller?.text, 'Semestre 1');
    expect(attempts.single, {
      'name': 'Semestre 1',
      'number': 1,
      'academicYearId': 12,
      'startDate': null,
      'endDate': null,
    });

    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();
    expect(find.text('Nouveau semestre'), findsNothing);
    expect(find.text('Semestre 1'), findsOneWidget);
  });

  testWidgets('module coefficients follow TP selection and must sum to one', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final submissions = <Json>[];
    final api = _api(store, (options) async {
      switch ((options.method, options.path)) {
        case ('GET', 'profile/me'):
          return _json(200, {'role': Role.admin.code});
        case ('GET', 'departments'):
          return _json(200, [
            {'id': 11, 'name': 'Informatique'},
          ]);
        case ('GET', 'semesters'):
          return _json(200, [
            {'id': 12, 'name': 'Semestre 1'},
          ]);
        case ('GET', 'modules'):
          return _json(200, [
            if (submissions.isNotEmpty) {'id': 1, ...submissions.last},
          ]);
        case ('POST', 'modules'):
        case ('PUT', 'modules/1'):
          submissions.add(options.data as Json);
          return _json(options.method == 'POST' ? 201 : 200, {
            'id': 1,
            ...submissions.last,
          });
        default:
          throw StateError('Unexpected API request ${options.path}');
      }
    });
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(
        home: Scaffold(body: CatalogPage(api, AcademicCatalog.modules)),
      ),
    );
    await tester.pumpAndSettle();

    Future<void> pumpDialog() async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
    }

    Finder input(String label) => find.byWidgetPredicate(
      (widget) => widget is TextField && widget.decoration?.labelText == label,
    );
    Future<void> enter(String label, String value) async {
      await tester.ensureVisible(input(label));
      await tester.enterText(input(label), value);
    }

    Future<void> select(String label, String choice) async {
      await tester.ensureVisible(find.text(label));
      await tester.tap(find.text(label));
      await pumpDialog();
      await tester.tap(find.text(choice).last);
      await pumpDialog();
    }

    await tester.tap(find.text('Ajouter'));
    await pumpDialog();
    final tp = input('Coefficient TP');
    expect(tester.widget<TextField>(tp).enabled, isFalse);
    await enter('Nom', 'Algorithmique');
    await enter('Code', 'ALGO');
    await select('Département', 'Informatique');
    await select('Semestre', 'Semestre 1');
    await enter('Coefficient du module', '1');
    await enter('Coefficient CC', '0,40');
    await enter('Coefficient EF', '0,50');
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(find.textContaining('CC + EF doit être égale à 1'), findsOneWidget);
    expect(submissions, isEmpty);

    await select('Travaux pratiques', 'Oui');
    expect(tester.widget<TextField>(tp).enabled, isTrue);
    await enter('Coefficient TP', '0,101');
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(
      find.text('Saisissez un nombre avec deux décimales maximum.'),
      findsOneWidget,
    );
    expect(submissions, isEmpty);
    await enter('Coefficient TP', '0,10');
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();
    expect(submissions.single['hasTp'], isTrue);
    expect(submissions.single['coefTp'], 0.10);
    expect(find.text('Algorithmique'), findsOneWidget);

    await tester.tap(find.byTooltip('Actions'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Modifier'));
    await pumpDialog();
    await select('Travaux pratiques', 'Non');
    expect(tester.widget<TextField>(tp).enabled, isFalse);
    await enter('Coefficient EF', '0,60');
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();
    expect(submissions.last['hasTp'], isFalse);
    expect(submissions.last['coefTp'], 0);
    expect(submissions.last['coefEf'], 0.60);
  });

  testWidgets('student creation validates required data and normalizes phone', (
    tester,
  ) async {
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final attempts = <Json>[];
    final api = _api(store, (options) async {
      switch ((options.method, options.path)) {
        case ('GET', 'profile/me'):
          return _json(200, {'role': Role.admin.code});
        case ('GET', 'groups'):
          return _json(200, [_studentGroup]);
        case ('GET', 'students'):
          return _json(200, [
            if (attempts.length > 1) {'id': 1, ...attempts.last},
          ]);
        case ('POST', 'students'):
          attempts.add(options.data as Json);
          return attempts.length == 1
              ? _json(400, {'message': 'CNE déjà utilisé.'})
              : _json(201, {'id': 1, ...attempts.last});
        default:
          throw StateError('Unexpected API request ${options.path}');
      }
    });
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: StudentDirectory(api, Role.admin))),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Ajouter'));

    Future<void> pumpDialog() async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
    }

    Finder field(String label) => find.byWidgetPredicate(
      (widget) => widget is TextField && widget.decoration?.labelText == label,
    );
    Future<void> enter(String label, String value) async {
      await tester.ensureVisible(field(label));
      await tester.enterText(field(label), value);
    }

    await pumpDialog();
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(find.text('Champ obligatoire'), findsWidgets);
    expect(attempts, isEmpty);

    await enter('Prénom', 'Nadia');
    await enter('Nom', 'Amrani');
    await enter('CNE', 'D123456789');
    await enter('CIN', 'AB123456');
    await tester.ensureVisible(field('Date de naissance'));
    await tester.tap(field('Date de naissance'));
    await pumpDialog();
    await tester.tap(find.text('OK'));
    await pumpDialog();
    await enter('Téléphone', '06 45 23 07 50');
    await tester.ensureVisible(find.text('Groupe'));
    await tester.tap(find.text('Groupe'));
    await pumpDialog();
    await tester.tap(find.text('G1 · Informatique · 2026–2027').last);
    await pumpDialog();
    await enter('Identifiant', 'nadia');
    await enter('Adresse e-mail', 'nadia@example.org');
    await enter('Mot de passe', 'Exemple9!');
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    expect(find.text('CNE déjà utilisé.'), findsOneWidget);
    expect(find.text('Ajouter un étudiant'), findsOneWidget);
    expect(attempts.single['groupId'], 17);
    expect(attempts.single.containsKey('academicYearId'), isFalse);
    expect(attempts.single['phone'], '+212645230750');
    expect(attempts.single['birthDate'], matches(r'^\d{4}-\d{2}-\d{2}$'));
    expect(tester.widget<TextField>(field('Prénom')).controller?.text, 'Nadia');

    await enter('CNE', 'D123456780');
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();
    expect(find.text('Nadia Amrani'), findsOneWidget);
    expect(attempts.last['cne'], 'D123456780');
  });

  testWidgets('student Excel import sends the group and shows row errors', (
    tester,
  ) async {
    final picker = FilePickerPlatform.instance;
    FilePickerPlatform.instance = _WorkbookPicker();
    addTearDown(() => FilePickerPlatform.instance = picker);
    final store = _Store()
      ..session = const Session('access', 'refresh', 'admin', Role.admin);
    final api = _api(store, (options) async {
      switch (options.path) {
        case 'profile/me':
          return _json(200, {'role': Role.admin.code});
        case 'groups':
          return _json(200, [_studentGroup]);
        case 'students':
          return _json(200, []);
        case 'students/import/excel':
          expect(options.method, 'POST');
          expect(options.receiveTimeout, const Duration(minutes: 2));
          final body = options.data as FormData;
          expect(Map.fromEntries(body.fields), {'groupId': '17'});
          expect(body.files.single.key, 'file');
          expect(body.files.single.value.filename, 'etudiants.xlsx');
          return _json(200, {
            'totalRows': 3,
            'importedRows': 2,
            'errorRows': 1,
            'errors': ['Ligne 5 : CNE déjà utilisé.'],
          });
        default:
          throw StateError('Unexpected API request ${options.path}');
      }
    });
    await tester.runAsync(api.restore);
    await tester.pumpWidget(
      MaterialApp(home: Scaffold(body: StudentDirectory(api, Role.admin))),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Importer Excel'));

    Future<void> pumpDialog() async {
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
    }

    await pumpDialog();
    await tester.tap(find.text('Groupe'));
    await pumpDialog();
    await tester.tap(find.text('G1 · Informatique · 2026–2027').last);
    await pumpDialog();
    await tester.tap(find.text('Valider'));
    await pumpDialog();
    await pumpDialog();
    expect(find.text('Résultat de l’import'), findsOneWidget);
    expect(find.text('Lignes importées  2'), findsOneWidget);
    expect(find.text('Ligne 5 : CNE déjà utilisé.'), findsOneWidget);
  });
}

const _studentGroup = {
  'id': 17,
  'name': 'G1',
  'departmentName': 'Informatique',
  'academicYearLabel': '2026–2027',
};

class _WorkbookPicker extends FilePickerPlatform {
  @override
  Future<List<PlatformFile>> pickFiles({
    String? dialogTitle,
    String? initialDirectory,
    FileType type = FileType.any,
    List<String>? allowedExtensions,
    Function(FilePickerStatus)? onFileLoading,
    int compressionQuality = 0,
    AndroidOptions androidOptions = const AndroidOptions(),
    DarwinOptions darwinOptions = const DarwinOptions(),
    WindowsOptions windowsOptions = const WindowsOptions(),
    LinuxOptions linuxOptions = const LinuxOptions(),
    WebOptions webOptions = const WebOptions(),
  }) async {
    expect(allowedExtensions, ['xlsx', 'xls']);
    return [_WorkbookFile()];
  }
}

final class _WorkbookFile extends PlatformFile {
  final _bytes = Uint8List.fromList([1, 2, 3]);

  @override
  String get name => 'etudiants.xlsx';

  @override
  Uri get uri => Uri.parse('content://fixtures/etudiants.xlsx');

  @override
  XFile get xFile => XFile.fromData(_bytes, name: name);

  @override
  int lengthSync() => _bytes.length;

  @override
  Future<int> length() async => _bytes.length;

  @override
  Future<Uint8List> readAsBytes() async => _bytes;

  @override
  Stream<Uint8List> readAsByteStream() => Stream.value(_bytes);
}

ApiClient _api(
  _Store store,
  Future<ResponseBody> Function(RequestOptions) handle,
) => ApiClient(
  Uri.parse('http://192.168.1.100:8080/api/'),
  store,
  adapter: _Adapter(handle),
);

Map<String, String> _tokens(String access, String refresh) => {
  'accessToken': access,
  'refreshToken': refresh,
  'username': 'student',
  'role': 'ROLE_STUDENT',
  'email': 'student@example.org',
};

ResponseBody _json(int status, Object value) => ResponseBody.fromString(
  jsonEncode(value),
  status,
  headers: {
    Headers.contentTypeHeader: [Headers.jsonContentType],
  },
);

class _Store implements SessionStore {
  Session? session;

  @override
  Future<Session?> read() async => session;

  @override
  Future<void> write(Session? value) async => session = value;
}

class _Adapter implements HttpClientAdapter {
  _Adapter(this.handle);
  final Future<ResponseBody> Function(RequestOptions) handle;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) => handle(options);

  @override
  void close({bool force = false}) {}
}
