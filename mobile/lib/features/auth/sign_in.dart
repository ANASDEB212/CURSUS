import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/theme.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';

class SignIn extends StatefulWidget {
  const SignIn(this.api, {super.key});
  final ApiClient api;

  @override
  State<SignIn> createState() => _SignInState();
}

class _SignInState extends State<SignIn> {
  final _form = GlobalKey<FormState>();
  final _username = TextEditingController();
  final _password = TextEditingController();
  bool _hidden = true;
  bool _busy = false;
  String? _error;

  @override
  void dispose() {
    _username.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<bool> _run(Future<void> Function() action) async {
    if (_busy) return false;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      await action();
      return true;
    } catch (error) {
      if (mounted) setState(() => _error = errorMessage(error));
      return false;
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _login() async {
    if (!_form.currentState!.validate()) return;
    FocusManager.instance.primaryFocus?.unfocus();
    await _run(() => widget.api.login(_username.text.trim(), _password.text));
  }

  Future<void> _recoverPassword() async {
    FocusManager.instance.primaryFocus?.unfocus();
    final hasCode = await showDialog<bool>(
      context: context,
      builder: (dialog) => AlertDialog(
        title: const Text('Mot de passe oublié ?'),
        content: const Text(
          'Demandez un code de réinitialisation par e-mail ou saisissez le code reçu.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialog),
            child: const Text('Annuler'),
          ),
          TextButton(
            onPressed: () => Navigator.pop(dialog, true),
            child: const Text('J’ai reçu un code'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(dialog, false),
            child: const Text('Demander un code'),
          ),
        ],
      ),
    );
    if (hasCode == null || !mounted) return;
    if (!hasCode && !await _requestCode()) return;
    if (mounted) await _resetPassword();
  }

  Future<bool> _requestCode() async {
    final values = await editRecord(
      context,
      widget.api,
      'Réinitialiser le mot de passe',
      const [Field('email', 'E-mail du compte', type: FieldType.email)],
    );
    if (values == null) return false;
    return _run(() async {
      await widget.api.publicPost('auth/reset-password/request', values);
      if (mounted) {
        notice(
          context,
          'Si le compte existe, un code est envoyé à cette adresse.',
        );
      }
    });
  }

  Future<void> _resetPassword() async {
    final values = await editRecord(
      context,
      widget.api,
      'Saisir le code reçu',
      const [
        Field('token', 'Code de réinitialisation'),
        Field(
          'newPassword',
          'Nouveau mot de passe',
          type: FieldType.password,
          minimumLength: 6,
        ),
      ],
    );
    if (values == null) return;
    await _run(() async {
      await widget.api.publicPost('auth/reset-password/confirm', values);
      if (mounted) notice(context, 'Mot de passe modifié');
    });
  }

  Widget _credentials(BuildContext context) {
    final theme = Theme.of(context);
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: AutofillGroup(
          child: Form(
            key: _form,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text('Connexion', style: theme.textTheme.headlineSmall),
                const SizedBox(height: 22),
                TextFormField(
                  controller: _username,
                  autofillHints: const [AutofillHints.username],
                  textInputAction: TextInputAction.next,
                  decoration: const InputDecoration(
                    labelText: 'Identifiant',
                    prefixIcon: Icon(Icons.person_outline),
                  ),
                  validator: (value) => value == null || value.trim().isEmpty
                      ? 'Identifiant obligatoire'
                      : null,
                ),
                const SizedBox(height: 14),
                TextFormField(
                  controller: _password,
                  autofillHints: const [AutofillHints.password],
                  obscureText: _hidden,
                  onFieldSubmitted: (_) => _login(),
                  decoration: InputDecoration(
                    labelText: 'Mot de passe',
                    prefixIcon: const Icon(Icons.lock_outline),
                    suffixIcon: IconButton(
                      onPressed: () => setState(() => _hidden = !_hidden),
                      tooltip: _hidden
                          ? 'Afficher le mot de passe'
                          : 'Masquer le mot de passe',
                      icon: Icon(
                        _hidden
                            ? Icons.visibility_outlined
                            : Icons.visibility_off_outlined,
                      ),
                    ),
                  ),
                  validator: (value) => value?.isNotEmpty == true
                      ? null
                      : 'Mot de passe obligatoire',
                ),
                if (_error != null)
                  Container(
                    margin: const EdgeInsets.only(top: 12),
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: theme.colorScheme.errorContainer,
                      borderRadius: BorderRadius.circular(10),
                    ),
                    child: Text(
                      _error!,
                      style: TextStyle(
                        color: theme.colorScheme.onErrorContainer,
                      ),
                    ),
                  ),
                Align(
                  alignment: Alignment.centerRight,
                  child: TextButton(
                    onPressed: _busy ? null : _recoverPassword,
                    child: const Text('Mot de passe oublié ?'),
                  ),
                ),
                FilledButton.icon(
                  onPressed: _busy ? null : _login,
                  icon: const Icon(Icons.arrow_forward, size: 18),
                  label: const Text('Se connecter'),
                ),
                if (_busy) ...[
                  const SizedBox(height: 8),
                  const LinearProgressIndicator(),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: DecoratedBox(
      decoration: const BoxDecoration(gradient: cursusGradient),
      child: SafeArea(
        child: LayoutBuilder(
          builder: (context, viewport) {
            final wide = viewport.maxWidth >= 780;
            final credentials = _credentials(context);
            return Center(
              child: SingleChildScrollView(
                padding: EdgeInsets.symmetric(
                  horizontal: wide ? 32 : 18,
                  vertical: 24,
                ),
                child: ConstrainedBox(
                  constraints: BoxConstraints(maxWidth: wide ? 900 : 460),
                  child: wide
                      ? Row(
                          crossAxisAlignment: CrossAxisAlignment.center,
                          children: [
                            const Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.stretch,
                                children: [
                                  _SignInBrand(),
                                  SizedBox(height: 20),
                                  _SignInHelp(),
                                ],
                              ),
                            ),
                            const SizedBox(width: 28),
                            Expanded(child: credentials),
                          ],
                        )
                      : Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            const _SignInBrand(),
                            const SizedBox(height: 22),
                            credentials,
                            const SizedBox(height: 16),
                            const _SignInHelp(),
                          ],
                        ),
                ),
              ),
            );
          },
        ),
      ),
    ),
  );
}

class _SignInBrand extends StatelessWidget {
  const _SignInBrand();

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Row(
      children: [
        DecoratedBox(
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(14),
          ),
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Image.asset(
              'assets/cursus_logo.png',
              width: 128,
              height: 64,
              fit: BoxFit.contain,
              semanticLabel: 'CURSUS',
            ),
          ),
        ),
        const SizedBox(width: 16),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'Plateforme académique',
                style: text.titleMedium?.copyWith(
                  color: Colors.white,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _SignInHelp extends StatelessWidget {
  const _SignInHelp();

  @override
  Widget build(BuildContext context) => Text(
    'Besoin d’aide ? Contactez votre administrateur.',
    textAlign: TextAlign.center,
    style: Theme.of(context).textTheme.bodySmall?.copyWith(color: cursusOnBlue),
  );
}
