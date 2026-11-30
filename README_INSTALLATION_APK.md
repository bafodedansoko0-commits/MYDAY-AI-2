# MYDAY AI — Guide d'installation APK, Permissions et Utilisation

> **Slogan :** « Ton assistant personnel, du réveil au coucher. »

## 1. Compiler et installer l'APK Android

Ce dossier contient le projet Android natif complet (Kotlin, Jetpack Compose, Room, AlarmManager, WorkManager, Android TextToSpeech).

### Méthode A — Avec Android Studio (recommandée)
1. Ouvrez **Android Studio** (Ladybug ou plus récent) avec JDK 17.
2. Choisissez **Open** et sélectionnez ce dossier `android-project`.
3. Laissez Gradle synchroniser les dépendances (première ouverture uniquement).
4. Branchez votre téléphone Android en USB (avec *Débogage USB* activé) ou générez l'APK :
   - Menu **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
   - Récupérez le fichier dans `app/build/outputs/apk/debug/app-debug.apk`.
5. Transférez `app-debug.apk` sur votre téléphone et ouvrez-le pour installer **MYDAY AI**.

### Méthode B — En ligne de commande (avec Gradle / Android SDK)
```bash
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Méthode C — Sans ordinateur (Compilation automatique sur GitHub Actions)
1. Créez un dépôt GitHub et envoyez-y le contenu de ce dossier (`.github/workflows/build-apk.yml` est déjà inclus).
2. Ouvrez l'onglet **Actions** du dépôt et lancez le workflow **Build MYDAY AI Android APK**.
3. Téléchargez directement l'artifact **`MYDAY-AI-debug-apk`** contenant `app-debug.apk` prêt à installer sur votre téléphone.

---

## 2. Permissions obligatoires à activer sur Android

Pour que les alarmes et annonces vocales fonctionnent **écran éteint**, **application fermée** et **après redémarrage** :

1. **Notifications (`POST_NOTIFICATIONS`)** : Acceptez la demande au premier lancement, ou activez dans *Paramètres > Applications > MYDAY AI > Notifications*.
2. **Alarmes et rappels (`SCHEDULE_EXACT_ALARM`)** : Sur Android 12+, ouvrez l'onglet **Paramètres** dans MYDAY AI et appuyez sur *Autoriser Alarmes et rappels*.
3. **Batterie sans restriction** : Dans *Paramètres > Batterie*, choisissez **Non restreinte** pour MYDAY AI afin qu'Android ne bloque pas le service d'alarme pendant la nuit.
4. **Voix française hors connexion** : Vérifiez dans *Paramètres Android > Langue et saisie > Synthèse vocale (TTS)* qu'un pack vocal **Français (France)** est téléchargé hors ligne.

---

## 3. Guide d'utilisation rapide

- **Accueil** : Affiche l'heure, la prochaine activité, le compte à rebours, l'état du **Mode Cours** et le bouton pour démarrer/mettre en pause le programme.
- **Mon Emploi du temps** : Vue quotidienne et hebdomadaire avec modification libre des horaires, ajout et suppression. Les heures de cours (**Lun–Ven 08h00–16h30**, **Sam 08h00–14h30**) bloquent automatiquement toute annonce personnelle.
- **Mon Réveil** : Configuré par défaut à **06h00** (Lun–Dim), sonnerie + annonce vocale du matin, répétition 5 ou 10 min, désactivation temporaire.
- **Mon Assistant Vocal** : Choix voix féminine/masculine, vitesse, volume, test vocal hors connexion.
- **Mes Activités** : Boutons rapides *Activité terminée*, *Reporter de 5 minutes* (avec proposition d'adaptation intelligente validée par l'utilisateur) et *Répéter l'annonce*.
- **Paramètres** : Mode sombre/clair, mode vacances, permissions et sauvegarde/restauration locale JSON (aucun compte ni cloud requis).
