import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:file_picker/file_picker.dart';
import 'package:material_ui/material_ui.dart';
import 'package:share_plus/share_plus.dart';

import '../network/api_client.dart';
import 'record_form.dart';
import 'records.dart';

Command formCommand(
  ApiClient api,
  String label,
  String method,
  String path,
  List<Field> fields, {
  Json initial = const {},
  Json fixed = const {},
  IconData icon = Icons.edit_outlined,
}) => Command(label, (context) async {
  final body = await editRecord(context, api, label, fields, initial: initial);
  if (body == null) return;
  await api.send(method, path, data: {...body, ...fixed});
  if (context.mounted) notice(context, 'Opération enregistrée');
}, icon: icon);

Command mutate(
  ApiClient api,
  String label,
  String method,
  String path, {
  Json? body,
  Json? query,
  bool confirmation = true,
}) => Command(label, (context) async {
  if (confirmation && !await confirm(context, label)) return;
  await api.send(method, path, data: body, query: query);
  if (context.mounted) notice(context, 'Opération enregistrée');
});

Command inspectRecord(ApiClient api, String label, String path) =>
    Command(label, (context) async {
      final row = await api.object(path);
      if (context.mounted) await showRecord(context, label, row);
    });

Command exportFile(
  ApiClient api,
  String label,
  String path,
  String fallback, {
  Json? query,
}) => Command(label, (context) async {
  final response = await api.download(path, query: query);
  final data = Uint8List.fromList(response.data!);
  final disposition = response.headers.value('content-disposition') ?? '';
  final rawName =
      RegExp(r'filename="?([^";]+)').firstMatch(disposition)?.group(1) ??
      fallback;
  final name = rawName.replaceAll(RegExp(r'[^a-zA-Z0-9_.-]'), '_');
  final mime =
      response.headers.value('content-type')?.split(';').first ??
      'application/octet-stream';
  if (!context.mounted) return;
  final action = await showModalBottomSheet<String>(
    context: context,
    builder: (sheet) => SafeArea(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          ListTile(
            leading: const Icon(Icons.save_alt),
            title: const Text('Enregistrer le fichier'),
            onTap: () => Navigator.pop(sheet, 'save'),
          ),
          ListTile(
            leading: const Icon(Icons.share_outlined),
            title: const Text('Partager le fichier'),
            onTap: () => Navigator.pop(sheet, 'share'),
          ),
        ],
      ),
    ),
  );
  if (action == 'save') {
    final saved = await FilePicker.saveFile(
      fileName: name,
      bytes: data,
      mimeType: mime,
    );
    if (saved != null && context.mounted) notice(context, 'Fichier enregistré');
  } else if (action == 'share') {
    await SharePlus.instance.share(
      ShareParams(
        files: [XFile.fromData(data, name: name, mimeType: mime)],
        fileNameOverrides: [name],
      ),
    );
  }
}, icon: Icons.download_outlined);

Command importExcel(
  ApiClient api,
  String path, {
  List<Field> fields = const [],
  Json fixed = const {},
  Duration? receiveTimeout,
}) => Command('Importer Excel', (context) async {
  final values = fields.isEmpty
      ? <String, dynamic>{}
      : await editRecord(context, api, 'Paramètres d’import', fields);
  if (values == null || !context.mounted) return;
  final selected = await FilePicker.pickFiles(
    type: FileType.custom,
    allowedExtensions: ['xlsx', 'xls'],
  );
  if (selected.isEmpty) return;
  final file = selected.single;
  final upload = file.path != null
      ? await MultipartFile.fromFile(file.path!, filename: file.name)
      : MultipartFile.fromBytes(await file.readAsBytes(), filename: file.name);
  final result = await api.send(
    'POST',
    path,
    data: FormData.fromMap({...values, ...fixed, 'file': upload}),
    receiveTimeout: receiveTimeout,
  );
  if (context.mounted && result is Json) {
    await showRecord(context, 'Résultat de l’import', result);
  }
}, icon: Icons.upload_file);
