# CURSUS

CURSUS est une application de gestion des notes pour les établissements d’enseignement supérieur. Le client web React se trouve dans `frontend/`, le client Flutter pour Android dans `mobile/`, l’API Spring Boot dans `backend/` et le suivi de la migration dans `migration_docs/`.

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

Dans Android Studio, ouvrez `mobile/`, sélectionnez un émulateur et lancez l’application. Elle utilise automatiquement `http://10.0.2.2:8080/api` pour joindre Spring Boot sur le même ordinateur.

Les étapes de compilation de l’APK et de test sur un téléphone sont détaillées dans le [guide Flutter](mobile/README.md).
