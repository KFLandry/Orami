# Maps+ — 03. Analyse Technologique

> **Document** : Tour d'horizon des technologies requises  
> **Version** : 1.0  
> **Date** : 16 février 2026

---

## 1. Stack Technique Globale

| Catégorie        | Technologie               | Version | Justification                                                |
| ---------------- | ------------------------- | ------- | ------------------------------------------------------------ |
| **Langage**      | Kotlin                    | 2.0+    | Langage officiel Android, coroutines natives, null-safety    |
| **UI**           | Jetpack Compose           | 1.6+    | UI déclarative moderne, recomposition réactive sur StateFlow |
| **Architecture** | MVVM + Clean Architecture | —       | Séparation des responsabilités, testabilité                  |
| **DI**           | Hilt                      | 2.51+   | Injection standard Android, intégration ViewModel            |
| **Asynchrone**   | Kotlin Coroutines + Flow  | 1.8+    | Gestion des flux vocaux et réseau                            |
| **Min SDK**      | API 26 (Android 8.0)      | —       | Couverture ~95% du parc, SpeechRecognizer stable             |

---

## 2. Analyse par Composant

### 2.1 Voice — Speech-to-Text (STT)

#### V1 MVP : `android.speech.SpeechRecognizer`

| Aspect           | Détail                                                |
| ---------------- | ----------------------------------------------------- |
| **API**          | `SpeechRecognizer` + `RecognizerIntent`               |
| **Dépendance**   | Aucune (framework Android natif)                      |
| **Permission**   | `RECORD_AUDIO` (runtime)                              |
| **Mode offline** | Oui, si modèle de langue téléchargé (API 23+)         |
| **Langues**      | Dépend des packs installés sur le device              |
| **Latence**      | ~500ms–1.5s selon la longueur de l'énoncé             |
| **Précision**    | Bonne en conditions calmes, dégradée en bruit ambiant |

**Limites identifiées :**

- Reconnaissance par session (pas de streaming continu)
- Nécessite Google App sur certains OEM
- Pas de compréhension sémantique (texte brut uniquement)
- Callback `onResults()` renvoie une liste de candidats avec scores

#### V2 : Gemini Live API

| Aspect            | Détail                                                             |
| ----------------- | ------------------------------------------------------------------ |
| **API**           | Gemini Live (multimodal streaming)                                 |
| **Dépendance**    | Google AI SDK for Android                                          |
| **Connexion**     | Requise (cloud)                                                    |
| **Avantage clé**  | Audio bidirectionnel + compréhension contextuelle en un seul appel |
| **Coût**          | Pay-per-use (à monitorer)                                          |
| **Disponibilité** | GA prévue 2025/2026, vérifier stabilité                            |

**Impact migration** : Remplace STT + NLP + TTS en un seul composant. L'interface `VoiceProcessor` doit être conçue pour absorber cette fusion.

---

### 2.2 Voice — Text-to-Speech (TTS)

#### V1 MVP : `android.speech.tts.TextToSpeech`

| Aspect         | Détail                                                   |
| -------------- | -------------------------------------------------------- |
| **API**        | `TextToSpeech` (framework Android)                       |
| **Dépendance** | Aucune                                                   |
| **Qualité**    | Correcte, voix robotique sur certains OEM                |
| **Langues**    | Dépend du moteur TTS installé (Google, Samsung, etc.)    |
| **Callbacks**  | `OnUtteranceCompletedListener` pour enchaîner les phases |

**Point d'attention** : Initialisation asynchrone (`OnInitListener`). Ne pas appeler `speak()` avant `STATUS_SUCCESS`.

#### V2 : Voix synthétique Gemini

- Qualité vocale naturelle
- Intégrée dans le flux Gemini Live (pas de composant séparé)

---

### 2.3 NLP — Extraction d'Intent

#### V1 MVP : Pattern Matching Kotlin

| Aspect        | Détail                                                              |
| ------------- | ------------------------------------------------------------------- |
| **Approche**  | Regex + listes de mots-clés + heuristiques                          |
| **Langue**    | Français uniquement (V1)                                            |
| **Avantages** | Déterministe, rapide, zéro dépendance, testable                     |
| **Limites**   | Ne gère pas les formulations inattendues, non scalable multi-langue |

**Pipeline de traitement :**

```
Texte brut
  │
  ├── 1. Normalisation : lowercase, suppression accents, trim
  │
  ├── 2. Tokenisation : split par espaces
  │
  ├── 3. Détection d'action : matching keywords → IntentAction
  │
  ├── 4. Extraction lieu : mots restants après keywords d'action
  │
  ├── 5. Détection qualificateur : "proche" → NEARBY, "mieux noté" → BEST_RATED
  │
  └── 6. Score de confiance : nombre de tokens matchés / total
```

**Corpus de test minimum (50 phrases)** : Indispensable pour valider la couverture du regex avant livraison.

#### V2 : Gemini Nano (on-device) ou Gemini Cloud

| Aspect            | Gemini Nano                      | Gemini Cloud            |
| ----------------- | -------------------------------- | ----------------------- |
| **Exécution**     | On-device                        | Cloud                   |
| **Latence**       | ~200ms                           | ~500ms+                 |
| **Compatibilité** | Pixel 8+, Samsung S24+ (AICore)  | Tout device avec réseau |
| **Coût**          | Gratuit                          | Pay-per-use             |
| **Qualité**       | Bonne pour extraction structurée | Excellente              |
| **SDK**           | ML Kit / Google AI on-device     | Google AI SDK           |
| **Min SDK**       | API 31+                          | API 26+                 |

**Stratégie recommandée** : Tenter Gemini Nano, fallback vers RegexNlpProcessor si device non compatible.

---

### 2.4 Maps — Recherche de Lieux

#### Google Places API (New)

| Endpoint          | Usage                       | Coût / 1000 req | Champs utiles                    |
| ----------------- | --------------------------- | --------------- | -------------------------------- |
| **Nearby Search** | Lieux par type + rayon      | $32             | name, location, rating, types    |
| **Text Search**   | Recherche libre             | $32             | name, formattedAddress, location |
| **Place Details** | Détails d'un lieu           | $17             | name, address, phone, hours      |
| **Autocomplete**  | Suggestions temps réel (V2) | $2.83           | predictions                      |

**Quota gratuit** : $200/mois de crédit Google Cloud = ~6 250 recherches Nearby/Text.

**SDK** : Places SDK for Android (recommandé) ou appels REST directs via Retrofit/Ktor.

#### Geocoding API (complémentaire)

| Endpoint              | Usage                 | Coût / 1000 req |
| --------------------- | --------------------- | --------------- |
| **Geocoding**         | Adresse → coordonnées | $5              |
| **Reverse Geocoding** | Coordonnées → adresse | $5              |

Utile pour convertir "12 rue de la Paix" en coordonnées exploitables.

---

### 2.5 Maps — Lancement Navigation

#### Intent Android (méthode principale)

```
URI Scheme: google.navigation:q={lat},{lng}
            ou
            google.navigation:q={nom+du+lieu}
Action:     Intent.ACTION_VIEW
Package:    com.google.android.apps.maps  (optionnel, pour forcer l'app)
```

#### Fallback URL Web

```
https://www.google.com/maps/dir/?api=1
    &destination={lat},{lng}
    &travelmode=driving
```

**Détection Google Maps :**

```
packageManager.resolveActivity(intent, 0)
  → Non null : lancer via Intent
  → Null : ouvrir le navigateur web
```

---

### 2.6 Localisation Utilisateur

| API                           | Usage                                         |
| ----------------------------- | --------------------------------------------- |
| `FusedLocationProviderClient` | Position GPS courante (Google Play Services)  |
| **Permission**                | `ACCESS_FINE_LOCATION` (runtime)              |
| **Fallback**                  | `ACCESS_COARSE_LOCATION` (WiFi, moins précis) |

Nécessaire pour les recherches "nearby" et le calcul des distances.

---

### 2.7 Persistance (V2+)

| Besoin                  | Technologie             | Justification                 |
| ----------------------- | ----------------------- | ----------------------------- |
| Favoris sauvegardés     | Room (SQLite)           | Persistence locale structurée |
| Préférences utilisateur | DataStore (Preferences) | Clé-valeur pour settings      |
| Cache résultats API     | Room ou in-memory cache | Réduire les appels Places API |
| Historique recherche    | Room                    | Pour suggestions futures      |

---

## 3. Dépendances Projet

### 3.1 Librairies Attendues (MVP)

| Librairie                                          | Rôle              | Obligatoire   |
| -------------------------------------------------- | ----------------- | ------------- |
| `androidx.compose.*`                               | UI                | ✅            |
| `androidx.lifecycle:lifecycle-viewmodel-compose`   | ViewModel Compose | ✅            |
| `com.google.dagger:hilt-android`                   | DI                | ✅            |
| `com.google.android.libraries.places`              | Places SDK        | ✅            |
| `com.google.android.gms:play-services-location`    | Localisation GPS  | ✅            |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | Coroutines        | ✅            |
| `com.squareup.retrofit2:retrofit`                  | HTTP (si REST)    | ⚪ alternatif |
| `io.ktor:ktor-client-android`                      | HTTP (si Ktor)    | ⚪ alternatif |

### 3.2 Librairies Additionnelles (V2)

| Librairie                                    | Rôle                  |
| -------------------------------------------- | --------------------- |
| `com.google.ai.client.generativeai`          | Gemini Cloud SDK      |
| `com.google.android.gms:play-services-mlkit` | Gemini Nano on-device |
| `androidx.room:room-runtime`                 | Persistance locale    |
| `androidx.datastore:datastore-preferences`   | Préférences           |

---

## 4. Environnement de Développement

| Outil           | Version recommandée                     |
| --------------- | --------------------------------------- |
| Android Studio  | Ladybug (2024.2+)                       |
| Gradle          | 8.5+ (KTS)                              |
| JDK             | 17                                      |
| Emulateur       | API 34 (Pixel 7 image) avec Google APIs |
| Device physique | Recommandé pour test STT/TTS réaliste   |

---

## 5. Matrice de Décision V1 vs V2

```
                        V1 (MVP)                    V2 (AI)
                   ┌─────────────────┐         ┌─────────────────┐
  STT              │ SpeechRecognizer│ ──────▶ │ Gemini Live     │
                   │ (local)         │         │ (cloud stream)  │
                   └─────────────────┘         └─────────────────┘
                                                       │
  NLP              ┌─────────────────┐         ┌───────┴─────────┐
                   │ Regex/Keywords  │ ──────▶ │ Gemini Nano     │
                   │ (local)         │         │ (on-device)     │
                   └─────────────────┘         │ + Cloud fallback│
                                               └─────────────────┘
  TTS              ┌─────────────────┐         ┌─────────────────┐
                   │ TextToSpeech    │ ──────▶ │ Gemini Live     │
                   │ (local)         │         │ (intégré)       │
                   └─────────────────┘         └─────────────────┘

  Maps             ┌─────────────────┐         ┌─────────────────┐
                   │ Places API      │ ──────▶ │ Places API      │
                   │ + Intent launch │         │ + Autocomplete  │
                   └─────────────────┘         │ + Directions    │
                                               └─────────────────┘

  Persistance      ┌─────────────────┐         ┌─────────────────┐
                   │ In-memory       │ ──────▶ │ Room + DataStore│
                   │ (session only)  │         │ (favoris, etc.) │
                   └─────────────────┘         └─────────────────┘
```
