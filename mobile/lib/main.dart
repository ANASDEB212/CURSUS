import 'package:material_ui/material_ui.dart';

import 'core/config/api_config.dart';
import 'core/network/api_client.dart';
import 'core/theme.dart';
import 'core/widgets/records.dart';
import 'features/auth/session.dart';
import 'features/auth/sign_in.dart';
import 'routing/workspace.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const ServerApp());
}

class ServerApp extends StatefulWidget {
  const ServerApp({super.key});

  @override
  State<ServerApp> createState() => _ServerAppState();
}

class _ServerAppState extends State<ServerApp> {
  late final ApiClient _api;

  @override
  void initState() {
    super.initState();
    final base = ApiConfig.baseUri;
    _api = ApiClient(base, SecureSessionStore(base.toString()));
  }

  @override
  void dispose() {
    _api.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => GradeApp(_api);
}

class GradeApp extends StatefulWidget {
  const GradeApp(this.api, {super.key});
  final ApiClient api;

  @override
  State<GradeApp> createState() => _GradeAppState();
}

class _GradeAppState extends State<GradeApp> {
  late Future<void> _restore = widget.api.restore();

  @override
  Widget build(BuildContext context) => FutureBuilder<void>(
    future: _restore,
    builder: (context, snapshot) {
      if (snapshot.connectionState != ConnectionState.done) {
        return _materialApp(
          home: const Scaffold(
            body: Center(child: CircularProgressIndicator()),
          ),
        );
      }
      if (snapshot.hasError) {
        return _materialApp(
          home: Scaffold(
            body: LoadError(
              snapshot.error!,
              () => setState(() => _restore = widget.api.restore()),
            ),
          ),
        );
      }
      return ListenableBuilder(
        listenable: widget.api,
        builder: (_, _) {
          final session = widget.api.session;
          return _materialApp(
            key: ValueKey((session?.username, session?.role)),
            showInternalIds: session?.role == Role.admin,
            home: session == null
                ? SignIn(widget.api)
                : Workspace(widget.api, session),
          );
        },
      );
    },
  );
}

MaterialApp _materialApp({
  Key? key,
  required Widget home,
  bool showInternalIds = false,
}) => MaterialApp(
  key: key,
  title: 'MyESTL',
  debugShowCheckedModeBanner: false,
  localizationsDelegates: GlobalMaterialLocalizations.delegates,
  supportedLocales: const [Locale('fr')],
  locale: const Locale('fr'),
  theme: myEstlTheme(Brightness.light),
  darkTheme: myEstlTheme(Brightness.dark),
  builder: (_, child) =>
      RecordViewScope(showInternalIds: showInternalIds, child: child!),
  home: home,
);
