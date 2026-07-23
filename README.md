# VoiceOverlay 🎤

Bulle micro flottante par-dessus Albion Online (ou tout autre jeu Android).
Appuyez sur le bouton → dictez → le texte s'injecte avec [Entrée] avant et après.

---

## Structure du projet

```
VoiceOverlay/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/voiceoverlay/
│   │   ├── MainActivity.kt              ← Écran de configuration
│   │   ├── FloatingButtonService.kt     ← Bulle rouge flottante + micro
│   │   └── VoiceAccessibilityService.kt ← Injection texte dans le jeu
│   └── res/
│       ├── layout/activity_main.xml
│       ├── layout/floating_button.xml
│       ├── drawable/circle_button_bg.xml
│       ├── values/strings.xml
│       ├── values/themes.xml
│       └── xml/accessibility_service_config.xml
├── app/build.gradle
├── build.gradle
└── settings.gradle
```

---

## Compilation (Android Studio)

### Prérequis
- Android Studio Hedgehog (2023.1) ou plus récent
- SDK Android 26+ installé
- Tablette Android avec le mode développeur activé (optionnel pour debug)

### Étapes
1. Ouvre Android Studio → **Open** → sélectionne le dossier `VoiceOverlay/`
2. Attends la synchronisation Gradle (quelques minutes)
3. **Build → Build APK(s)**
4. L'APK se trouve dans `app/build/outputs/apk/debug/app-debug.apk`
5. Transfère l'APK sur la tablette (USB, Google Drive, email…)
6. Sur la tablette : **Paramètres → Sécurité → Sources inconnues → Activer**
7. Installe l'APK

---

## Configuration sur la tablette (une seule fois)

Lance l'app VoiceOverlay. Elle t'affiche 2 étapes :

### Étape 1 — Permission Overlay
- Appuie sur **"Autoriser l'affichage par-dessus"**
- Dans la liste, trouve **VoiceOverlay** et active le toggle

### Étape 2 — Service d'accessibilité
- Appuie sur **"Activer le service d'accessibilité"**
- Dans la liste, trouve **"VoiceOverlay Injection"** et active-le
- Accepte l'avertissement Android (normal pour les services d'accessibilité)

### Lancement
- Les deux coches sont vertes → appuie sur **"🚀 Lancer la bulle micro"**
- L'app retourne à l'écran d'accueil
- Un **bouton rouge 🎤** apparaît par-dessus tout

---

## Utilisation dans Albion Online

1. Lance Albion Online normalement
2. La bulle rouge est visible par-dessus le jeu
3. Quand tu veux dicter dans le chat :
   - **Appuie** sur la bulle rouge
   - **Parle** (en français par défaut)
   - Le texte s'envoie automatiquement : `[Entrée]` + ton texte + `[Entrée]`
4. Tu peux **déplacer** la bulle en la faisant glisser

---

## Personnalisation

### Changer la langue de dictée
Dans `FloatingButtonService.kt`, ligne avec `EXTRA_LANGUAGE` :
```kotlin
putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")  // Français
// putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")  // Anglais
```

### Changer la couleur de la bulle
Dans `res/drawable/circle_button_bg.xml` :
```xml
<solid android:color="#E94560" />  ← Remplace par la couleur souhaitée
```

---

## Dépannage

| Problème | Solution |
|---|---|
| Le texte ne s'injecte pas dans le jeu | Vérifie que le service d'accessibilité est bien activé |
| "Erreur réseau" lors de la dictée | La reconnaissance vocale Google nécessite Internet |
| La bulle disparaît | Relance VoiceOverlay depuis le tiroir d'apps |
| Albion bloque le focus | Tape d'abord dans le chat du jeu, puis parle |

---

## Permissions utilisées

| Permission | Raison |
|---|---|
| `RECORD_AUDIO` | Reconnaissance vocale |
| `SYSTEM_ALERT_WINDOW` | Afficher la bulle par-dessus les autres apps |
| `FOREGROUND_SERVICE` | Maintenir le service actif en arrière-plan |
| `BIND_ACCESSIBILITY_SERVICE` | Injecter le texte dans les autres apps |
