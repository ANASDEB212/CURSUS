# MyESTL

MyESTL est l’application de gestion des notes de l’École Supérieure de Technologie de Laâyoune. Le client Flutter pour Android se trouve dans `mobile/`, l’API Spring Boot dans `backend/` et le suivi de la migration dans `migration_docs/`.

## MySQL et API Spring Boot

Installez Java 21, Maven et MySQL 8. Pour une nouvelle installation, démarrez MySQL et importez le schéma. Remplacez `compte_mysql` par un compte habilité à créer des bases. Si `est_grades` existe déjà, passez directement à la configuration de l’API.

```bash
sudo systemctl start mysql.service
mysql -u compte_mysql -p < backend/src/main/resources/db/schema.sql
```

Configurez `DB_USERNAME` et `DB_PASSWORD` avec un compte MySQL habilité sur `est_grades`. Définissez `JWT_SECRET` avec une clé Base64 stable et indépendante. `openssl rand -base64 32` permet d’en générer une. Pour créer le premier compte administrateur, renseignez aussi `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_EMAIL` et `BOOTSTRAP_ADMIN_PASSWORD` avant le premier démarrage.

Exportez ces variables dans votre terminal depuis des paramètres locaux privés, puis lancez l’API.

```bash
cd backend
mvn spring-boot:run
```

L’API écoute sur le port `8080` et expose ses routes sous `/api`. Lancez `mvn test` depuis `backend/` pour vérifier le backend.

## Flutter et Android

Installez Flutter avec une version de Dart compatible avec `mobile/pubspec.yaml` et configurez le SDK Android. Depuis la racine du projet :

```bash
cd mobile
flutter pub get
flutter test
flutter run
```

Pour tester sur un téléphone connecté au même Wi-Fi que le serveur, ouvrez **Configurer le serveur** dans l’application. Saisissez l’adresse IPv4 locale de l’ordinateur, ou une adresse complète comme `http://192.168.1.100:8080/api` en adaptant l’IP. Vous pouvez modifier l’adresse depuis l’écran de connexion. Utilisez HTTPS pour un accès hors du réseau local.

Les étapes de compilation de l’APK et de test sur un téléphone sont détaillées dans le [guide Flutter](mobile/README.md).
