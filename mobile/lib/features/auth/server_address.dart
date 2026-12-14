import 'package:material_ui/material_ui.dart';

import '../../core/config/api_config.dart';

class ServerAddressDialog extends StatefulWidget {
  const ServerAddressDialog(this.current, {super.key});

  final Uri? current;

  @override
  State<ServerAddressDialog> createState() => _ServerAddressDialogState();
}

class _ServerAddressDialogState extends State<ServerAddressDialog> {
  late final _address = TextEditingController(
    text: widget.current?.toString().replaceFirst(RegExp(r'/$'), ''),
  );
  bool _saving = false;
  String? _error;

  @override
  void dispose() {
    _address.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    if (_saving) return;
    final Uri base;
    try {
      base = ApiConfig.parseAddress(_address.text);
    } on FormatException catch (error) {
      setState(() => _error = error.message);
      return;
    }
    setState(() {
      _error = null;
      _saving = true;
    });
    try {
      await ApiConfig.save(base);
      if (mounted) Navigator.pop(context, base);
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = 'Impossible d’enregistrer l’adresse du serveur.';
      });
    }
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !_saving,
    child: AlertDialog(
      scrollable: true,
      title: const Text('Adresse du serveur'),
      content: TextField(
        controller: _address,
        enabled: !_saving,
        keyboardType: TextInputType.url,
        textInputAction: TextInputAction.done,
        onSubmitted: (_) => _save(),
        decoration: InputDecoration(
          labelText: 'IP ou URL du backend',
          hintText: '192.168.1.100',
          errorText: _error,
          errorMaxLines: 4,
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.pop(context),
          child: const Text('Annuler'),
        ),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: const Text('Enregistrer'),
        ),
      ],
    ),
  );
}
