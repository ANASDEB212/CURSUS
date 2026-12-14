import 'package:material_ui/material_ui.dart';

import '../../core/network/api_client.dart';
import '../../core/widgets/record_actions.dart';
import '../../core/widgets/record_form.dart';
import '../../core/widgets/records.dart';
import '../auth/session.dart';

class ProfilePage extends StatelessWidget {
  const ProfilePage(this.api, this.role, {super.key});
  final ApiClient api;
  final Role role;

  @override
  Widget build(BuildContext context) => Records(
    load: () async => [await api.object('profile/me')],
    titleOf: recordName,
    subtitleOf: (row) => '${role.label}\n${displayValue(row['email'])}',
    rowCommands: (row) => [
      Command('Modifier le profil', (context) async {
        final values = await editRecord(context, api, 'Modifier le profil', [
          const Field('username', 'Identifiant'),
          const Field(
            'email',
            'E-mail',
            type: FieldType.email,
            required: false,
          ),
          if (role != Role.admin) ...const [
            Field('firstName', 'Prénom'),
            Field('lastName', 'Nom'),
            Field('phone', 'Téléphone (+212…)', required: false),
          ],
        ], initial: row);
        if (values == null) return;
        if (values['email'] == row['email']) values.remove('email');
        await api.send('PUT', 'profile/me', data: values);
        if (values['username'] != row['username']) {
          await api.logout();
        } else if (context.mounted) {
          notice(context, 'Profil mis à jour');
        }
      }, icon: Icons.edit_outlined),
    ],
    commands: [
      formCommand(
        api,
        'Changer le mot de passe',
        'POST',
        'auth/change-password',
        const [
          Field(
            'currentPassword',
            'Mot de passe actuel',
            type: FieldType.password,
          ),
          Field(
            'newPassword',
            'Nouveau mot de passe',
            type: FieldType.password,
            minimumLength: 8,
          ),
        ],
        icon: Icons.password,
      ),
    ],
  );
}
