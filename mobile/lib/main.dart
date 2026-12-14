import 'package:material_ui/material_ui.dart';

import 'core/config/api_config.dart';
import 'core/network/api_client.dart';
import 'core/theme.dart';
import 'core/widgets/records.dart';
import 'features/auth/session.dart';
import 'features/auth/server_address.dart';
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
  Uri? _base;
  ApiClient? _api;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    Uri? base;
    try {
      base = await ApiConfig.load();
    } catch (_) {
      // The server can be configured again from the setup screen.
    }
    if (mounted) _useServer(base);
  }

  void _useServer(Uri? base) {
    final previous = _api;
    setState(() {
      _loading = false;
      _base = base;
      _api = base == null
          ? null
          : ApiClient(base, SecureSessionStore(base.toString()));
    });
    previous?.dispose();
  }

  Future<void> _configure(BuildContext context) async {
    final base = await showDialog<Uri>(
      context: context,
      barrierDismissible: false,
      builder: (_) => ServerAddressDialog(_base),
    );
    if (mounted && base != null && base != _base) _useServer(base);
  }

  @override
  void dispose() {
    _api?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = _api;
    if (api != null) {
      return GradeApp(api, key: ValueKey(_base), onConfigure: _configure);
    }
    return _materialApp(
      home: Scaffold(
        appBar: AppBar(title: const Text('Adresse du serveur')),
        body: Center(
          child: _loading
              ? const CircularProgressIndicator()
              : Builder(
                  builder: (context) => FilledButton(
                    onPressed: () => _configure(context),
                    child: const Text('Configurer le serveur'),
                  ),
                ),
        ),
      ),
    );
  }
}

class GradeApp extends StatefulWidget {
  const GradeApp(this.api, {super.key, this.onConfigure});
  final ApiClient api;
  final Future<void> Function(BuildContext)? onConfigure;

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
            body: Builder(
              builder: (context) => Column(
                children: [
                  Expanded(
                    child: LoadError(
                      snapshot.error!,
                      () => setState(() => _restore = widget.api.restore()),
                    ),
                  ),
                  if (widget.onConfigure case final configure?)
                    SafeArea(
                      child: TextButton(
                        onPressed: () => configure(context),
                        child: const Text('Adresse du serveur'),
                      ),
                    ),
                ],
              ),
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
                ? SignIn(widget.api, onConfigure: widget.onConfigure)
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
