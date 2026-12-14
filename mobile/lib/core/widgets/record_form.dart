import 'package:material_ui/material_ui.dart';

import '../network/api_client.dart';
import 'records.dart';

enum FieldType {
  text,
  email,
  password,
  phone,
  integer,
  decimal,
  date,
  dateTime,
}

class Field {
  const Field(
    this.key,
    this.label, {
    this.type = FieldType.text,
    this.required = true,
    this.choices,
    this.source,
    this.minimumLength,
    this.maximumLength,
    this.hint,
    this.normalize,
    this.validate,
    this.enabledWhen,
    this.visibleWhen,
  });

  final String key;
  final String label;
  final FieldType type;
  final bool required;
  final Map<Object, String>? choices;
  final String? source;
  final int? minimumLength;
  final int? maximumLength;
  final String? hint;
  final String Function(String)? normalize;
  final String? Function(String)? validate;
  final bool Function(Json)? enabledWhen;
  final bool Function(Json)? visibleWhen;

  String inputValue(String input) {
    final value = type == FieldType.password ? input : input.trim();
    return normalize?.call(value) ?? value;
  }
}

String recordName(Json row) {
  final fullName = [
    row['firstName'],
    row['lastName'],
  ].whereType<String>().join(' ');
  return (row['name'] ??
          row['label'] ??
          (fullName.isEmpty ? null : fullName) ??
          row['studentName'] ??
          row['moduleName'] ??
          'Sans nom')
      .toString();
}

Future<Json?> editRecord(
  BuildContext context,
  ApiClient api,
  String title,
  List<Field> fields, {
  Json initial = const {},
  Future<void> Function(Json)? onSubmit,
}) async {
  final choices = await Future.wait(
    fields.map((field) async {
      if (field.source == null) return field.choices;
      return {
        for (final row in await api.list(field.source!))
          if (row['id'] != null) row['id'] as Object: recordName(row),
      };
    }),
  );
  if (!context.mounted) return null;
  return showDialog<Json>(
    context: context,
    builder: (_) => _RecordForm(title, fields, choices, initial, onSubmit),
  );
}

class _RecordForm extends StatefulWidget {
  const _RecordForm(
    this.title,
    this.fields,
    this.choices,
    this.initial,
    this.onSubmit,
  );
  final String title;
  final List<Field> fields;
  final List<Map<Object, String>?> choices;
  final Json initial;
  final Future<void> Function(Json)? onSubmit;

  @override
  State<_RecordForm> createState() => _RecordFormState();
}

class _RecordFormState extends State<_RecordForm> {
  final _form = GlobalKey<FormState>();
  final _errorMessage = GlobalKey();
  final Json _values = {};
  bool _saving = false;
  String? _error;
  late final Map<String, TextEditingController> _controllers = {
    for (final field in widget.fields)
      field.key: TextEditingController(
        text: widget.initial[field.key]?.toString() ?? '',
      ),
  };

  @override
  void initState() {
    super.initState();
    _values.addAll(widget.initial);
  }

  @override
  void dispose() {
    for (final controller in _controllers.values) {
      controller.dispose();
    }
    super.dispose();
  }

  Future<void> _chooseDate(Field field) async {
    final controller = _controllers[field.key]!;
    final current = DateTime.tryParse(controller.text) ?? DateTime.now();
    final date = await showDatePicker(
      context: context,
      initialDate: current,
      firstDate: DateTime(1900),
      lastDate: DateTime(2150),
    );
    if (date == null || !mounted) return;
    if (field.type == FieldType.date) {
      controller.text = date.toIso8601String().split('T').first;
      return;
    }
    final time = await showTimePicker(
      context: context,
      initialTime: TimeOfDay.fromDateTime(current),
    );
    if (time == null || !mounted) return;
    controller.text = DateTime(
      date.year,
      date.month,
      date.day,
      time.hour,
      time.minute,
    ).toIso8601String().split('.').first;
  }

  Object? _parse(Field field, String text) => switch (field.type) {
    FieldType.integer => int.tryParse(text),
    FieldType.decimal => double.tryParse(text.replaceAll(',', '.')),
    _ => text.isEmpty ? null : text,
  };

  bool _isEnabled(Field field) => field.enabledWhen?.call(_values) ?? true;

  bool _isVisible(Field field) => field.visibleWhen?.call(_values) ?? true;

  Widget _input(int index) {
    final field = widget.fields[index];
    final choices = widget.choices[index];
    final fieldEnabled = _isEnabled(field);
    final interactive = !_saving && fieldEnabled;
    final decoration = InputDecoration(
      labelText: field.label,
      helperText: field.hint,
      helperMaxLines: 2,
    );
    if (choices != null) {
      final initial = _values[field.key];
      return DropdownButtonFormField<Object>(
        initialValue: choices.containsKey(initial) ? initial : null,
        isExpanded: true,
        decoration: decoration,
        items: [
          for (final entry in choices.entries)
            DropdownMenuItem(
              value: entry.key,
              child: Text(entry.value, overflow: TextOverflow.ellipsis),
            ),
        ],
        onChanged: interactive
            ? (value) => setState(() => _values[field.key] = value)
            : null,
        validator: (value) => fieldEnabled && field.required && value == null
            ? 'Sélection obligatoire'
            : null,
      );
    }
    final isDate =
        field.type == FieldType.date || field.type == FieldType.dateTime;
    return TextFormField(
      controller: _controllers[field.key],
      enabled: interactive,
      decoration: decoration,
      obscureText: field.type == FieldType.password,
      readOnly: isDate,
      onTap: interactive && isDate ? () => _chooseDate(field) : null,
      keyboardType: switch (field.type) {
        FieldType.email => TextInputType.emailAddress,
        FieldType.phone => TextInputType.phone,
        FieldType.integer => TextInputType.number,
        FieldType.decimal => const TextInputType.numberWithOptions(
          decimal: true,
        ),
        _ => TextInputType.text,
      },
      validator: (value) {
        if (!fieldEnabled) return null;
        final text = field.inputValue(value ?? '');
        if (text.trim().isEmpty) {
          return field.required ? 'Champ obligatoire' : null;
        }
        final parsed = _parse(field, text);
        if (parsed == null || parsed is num && !parsed.isFinite) {
          return 'Nombre invalide';
        }
        if (field.type == FieldType.email &&
            !RegExp(r'^\S+@\S+\.\S+$').hasMatch(text)) {
          return 'Adresse e-mail invalide';
        }
        if (field.minimumLength case final minimum?) {
          if (text.length < minimum) return '$minimum caractères minimum';
        }
        if (field.maximumLength case final maximum?) {
          if (text.length > maximum) return '$maximum caractères maximum';
        }
        return field.validate?.call(text);
      },
    );
  }

  void _revealAfterLayout(BuildContext? Function() target) {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      final targetContext = target();
      if (targetContext == null || !targetContext.mounted) return;
      Scrollable.ensureVisible(targetContext);
    });
  }

  Future<void> _submit() async {
    if (_saving) return;
    FocusScope.of(context).unfocus();
    if (_error != null) setState(() => _error = null);
    final invalidFields = _form.currentState!.validateGranularly();
    if (invalidFields.isNotEmpty) {
      _revealAfterLayout(() => invalidFields.first.context);
      return;
    }
    final values = <String, dynamic>{
      for (var i = 0; i < widget.fields.length; i++)
        if (_isVisible(widget.fields[i]) && _isEnabled(widget.fields[i]))
          widget.fields[i].key: widget.choices[i] != null
              ? _values[widget.fields[i].key]
              : _parse(
                  widget.fields[i],
                  widget.fields[i].inputValue(
                    _controllers[widget.fields[i].key]!.text,
                  ),
                ),
    };
    if (widget.onSubmit != null) {
      setState(() => _saving = true);
      try {
        await widget.onSubmit!(values);
      } catch (error) {
        if (mounted) {
          setState(() {
            _saving = false;
            _error = recordErrorMessage(context, error);
          });
          _revealAfterLayout(() => _errorMessage.currentContext);
        }
        return;
      }
    }
    if (mounted) Navigator.pop(context, values);
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !_saving,
    child: AlertDialog(
      title: Text(widget.title),
      scrollable: true,
      content: SizedBox(
        width: 420,
        child: Form(
          key: _form,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (_error != null)
                Padding(
                  key: _errorMessage,
                  padding: const EdgeInsets.only(bottom: 12),
                  child: Text(
                    _error!,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                ),
              for (var i = 0; i < widget.fields.length; i++)
                if (_isVisible(widget.fields[i]))
                  Padding(
                    key: ValueKey(widget.fields[i].key),
                    padding: const EdgeInsets.only(bottom: 12),
                    child: _input(i),
                  ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: _saving ? null : () => Navigator.pop(context),
          child: const Text('Annuler'),
        ),
        FilledButton(
          onPressed: _saving ? null : _submit,
          child: Text(_saving ? 'Enregistrement…' : 'Valider'),
        ),
      ],
    ),
  );
}
