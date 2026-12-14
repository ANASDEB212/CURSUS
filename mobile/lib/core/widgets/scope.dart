import 'package:material_ui/material_ui.dart';

import 'records.dart';

class Loaded<T> extends StatefulWidget {
  const Loaded({super.key, required this.load, required this.builder});
  final Future<T> Function() load;
  final Widget Function(T data) builder;

  @override
  State<Loaded<T>> createState() => _LoadedState<T>();
}

class _LoadedState<T> extends State<Loaded<T>> {
  late Future<T> _future = widget.load();

  @override
  Widget build(BuildContext context) => FutureBuilder<T>(
    future: _future,
    builder: (context, snapshot) {
      if (snapshot.hasError) {
        return LoadError(
          snapshot.error!,
          () => setState(() => _future = widget.load()),
        );
      }
      if (snapshot.connectionState != ConnectionState.done) {
        return const Center(child: CircularProgressIndicator());
      }
      return widget.builder(snapshot.requireData);
    },
  );
}

class ScopePicker extends StatelessWidget {
  const ScopePicker(
    this.label,
    this.choices,
    this.value,
    this.onChanged, {
    super.key,
  });
  final String label;
  final Map<Object, String> choices;
  final Object? value;
  final ValueChanged<Object?> onChanged;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 6, 16, 6),
    child: InputDecorator(
      decoration: InputDecoration(
        labelText: label,
        contentPadding: const EdgeInsets.symmetric(horizontal: 12),
      ),
      child: DropdownButtonHideUnderline(
        child: DropdownButton<Object>(
          value: choices.containsKey(value) ? value : null,
          isExpanded: true,
          hint: Text(choices.isEmpty ? 'Aucune option' : 'Sélectionner'),
          items: [
            for (final entry in choices.entries)
              DropdownMenuItem(
                value: entry.key,
                child: Text(entry.value, overflow: TextOverflow.ellipsis),
              ),
          ],
          onChanged: choices.isEmpty ? null : onChanged,
        ),
      ),
    ),
  );
}

class PickScope extends StatefulWidget {
  const PickScope({
    super.key,
    required this.label,
    required this.choices,
    required this.builder,
  });
  final String label;
  final Map<Object, String> choices;
  final Widget Function(Object selected) builder;

  @override
  State<PickScope> createState() => _PickScopeState();
}

class _PickScopeState extends State<PickScope> {
  Object? _selected;

  @override
  Widget build(BuildContext context) {
    final selected = widget.choices.containsKey(_selected)
        ? _selected
        : widget.choices.keys.firstOrNull;
    return Column(
      children: [
        ScopePicker(
          widget.label,
          widget.choices,
          selected,
          (value) => setState(() => _selected = value),
        ),
        Expanded(
          child: selected == null
              ? const Center(child: Text('Aucun résultat'))
              : KeyedSubtree(
                  key: ValueKey(selected),
                  child: widget.builder(selected),
                ),
        ),
      ],
    );
  }
}
