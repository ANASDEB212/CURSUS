import 'package:flutter/services.dart' show PlatformException;
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../core/network/api_client.dart';
import '../../core/theme.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';

class SignIn extends StatefulWidget {
  const SignIn(this.api, {super.key, this.onConfigure});
  final ApiClient api;
  final Future<void> Function(BuildContext)? onConfigure;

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
                if (widget.onConfigure case final configure?)
                  TextButton.icon(
                    onPressed: _busy ? null : () => configure(context),
                    icon: const Icon(Icons.settings_outlined, size: 18),
                    label: const Text('Adresse du serveur'),
                  ),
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
      decoration: const BoxDecoration(gradient: estlGradient),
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
                                  _SignInContacts(),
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
                            const _SignInContacts(
                              alignment: WrapAlignment.center,
                            ),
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
        const EstlEmblem(size: 64),
        const SizedBox(width: 16),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'MyESTL',
                style: text.headlineMedium?.copyWith(
                  color: Colors.white,
                  fontWeight: FontWeight.w800,
                ),
              ),
              Text(
                'Université Ibn Zohr',
                style: text.bodyMedium?.copyWith(color: estlOnBlue),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _SignInContacts extends StatelessWidget {
  const _SignInContacts({this.alignment = WrapAlignment.start});

  final WrapAlignment alignment;

  Future<void> _openLink(BuildContext context, String address) async {
    try {
      if (await launchUrl(
        Uri.parse(address),
        mode: LaunchMode.externalApplication,
      )) {
        return;
      }
    } on PlatformException {
      // The device may not have an app that can open the address.
    }
    if (context.mounted) notice(context, 'Impossible d’ouvrir ce lien.');
  }

  @override
  Widget build(BuildContext context) {
    final linkStyle = TextButton.styleFrom(
      foregroundColor: Colors.white,
      backgroundColor: Colors.white.withValues(alpha: .11),
      minimumSize: const Size(48, 48),
      padding: const EdgeInsets.symmetric(horizontal: 14),
      side: BorderSide(color: Colors.white.withValues(alpha: .24)),
    );
    return Column(
      crossAxisAlignment: alignment == WrapAlignment.center
          ? CrossAxisAlignment.center
          : CrossAxisAlignment.start,
      children: [
        Wrap(
          alignment: alignment,
          spacing: 8,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            TextButton.icon(
              style: linkStyle,
              onPressed: () => _openLink(context, 'https://www.estl.ac.ma/'),
              icon: const Icon(Icons.language_rounded, size: 19),
              label: const Text('www.estl.ac.ma'),
            ),
            IconButton(
              tooltip: 'Instagram',
              onPressed: () =>
                  _openLink(context, 'https://www.instagram.com/est.laayoune'),
              icon: const DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.bottomLeft,
                    end: Alignment.topRight,
                    colors: [Color(0xFFC03056), Color(0xFF8D28A5)],
                  ),
                  shape: BoxShape.circle,
                ),
                child: Padding(
                  padding: EdgeInsets.all(10),
                  child: CustomPaint(
                    size: Size.square(22),
                    painter: _InstagramLogo(),
                  ),
                ),
              ),
            ),
            IconButton(
              tooltip: 'Facebook',
              onPressed: () => _openLink(
                context,
                'https://www.facebook.com/share/1A6vWrKidD/',
              ),
              icon: const CircleAvatar(
                radius: 21,
                backgroundColor: Color(0xFF1877F2),
                child: Icon(Icons.facebook, color: Colors.white, size: 27),
              ),
            ),
          ],
        ),
        const SizedBox(height: 8),
        TextButton.icon(
          style: linkStyle,
          onPressed: () => _openLink(context, 'tel:+212658566033'),
          icon: const Icon(Icons.phone_rounded, size: 19),
          label: const Text('+212 6 58 56 60 33'),
        ),
      ],
    );
  }
}

class _InstagramLogo extends CustomPainter {
  const _InstagramLogo();

  @override
  void paint(Canvas canvas, Size size) {
    final stroke = Paint()
      ..color = Colors.white
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.9;
    canvas.drawRRect(
      RRect.fromRectAndRadius(
        (Offset.zero & size).deflate(1.5),
        const Radius.circular(5.5),
      ),
      stroke,
    );
    canvas.drawCircle(size.center(Offset.zero), 4.2, stroke);
    canvas.drawCircle(
      Offset(size.width - 6, 6),
      1.15,
      Paint()..color = Colors.white,
    );
  }

  @override
  bool shouldRepaint(_InstagramLogo oldDelegate) => false;
}
