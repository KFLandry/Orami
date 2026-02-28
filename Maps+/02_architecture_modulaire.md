# Maps+ — 02. Architecture Modulaire

> **Document** : Architecture logicielle & modèle de données  
> **Version** : 1.0  
> **Date** : 16 février 2026  
> **Schémas associés** : `schemas/architecture_couches.drawio`, `schemas/modele_donnees.drawio`

---

## 1. Principes Architecturaux

| Principe                  | Application                                                                                        |
| ------------------------- | -------------------------------------------------------------------------------------------------- |
| **Clean Architecture**    | Séparation stricte Présentation → Domaine → Data                                                   |
| **MVVM**                  | ViewModel expose des `StateFlow` consommés par Compose                                             |
| **Dependency Inversion**  | Les use cases dépendent d'interfaces, pas d'implémentations                                        |
| **Strategy Pattern**      | `VoiceProcessor` et `NlpProcessor` ont des implémentations interchangeables (V1 regex ↔ V2 Gemini) |
| **Single Responsibility** | Chaque composant a un rôle unique et testable                                                      |

---

## 2. Vue d'Ensemble des Couches

### Couche 1 — Présentation (UI)

| Composant             | Technologie       | Responsabilité                                                       |
| --------------------- | ----------------- | -------------------------------------------------------------------- |
| `MainScreen`          | Jetpack Compose   | Écran principal minimal (bouton micro, indicateur état)              |
| `VoiceStateIndicator` | Compose Animation | Feedback visuel : écoute (pulse), traitement (spinner), parle (wave) |
| `ResultCard`          | Compose           | Affichage optionnel des résultats (nom, distance, note)              |

**Philosophie UI** : L'interface est intentionnellement minimale. L'interaction principale est vocale. L'écran sert uniquement de feedback visuel et de fallback.

### Couche 2 — ViewModel

| Composant               | Responsabilité                            |
| ----------------------- | ----------------------------------------- |
| `ConversationViewModel` | Orchestre le flux conversationnel complet |

**StateFlow exposés :**

```
ConversationUiState {
    state: ConversationState        // IDLE, LISTENING, PROCESSING, SPEAKING, ERROR
    currentQuery: String?           // Texte reconnu
    results: List<PlaceResult>      // Résultats affichés
    spokenResponse: String?         // Texte prononcé par TTS
    errorMessage: String?           // Message d'erreur éventuel
}
```

### Couche 3 — Domaine (Use Cases)

| Use Case                   | Entrée                           | Sortie                     | Rôle                               |
| -------------------------- | -------------------------------- | -------------------------- | ---------------------------------- |
| `ProcessVoiceInputUseCase` | Texte brut STT                   | `NavigationIntent`         | Orchestre STT → NLP                |
| `SearchPlaceUseCase`       | `NavigationIntent`               | `List<Destination>`        | Appelle Places API via repository  |
| `RefineSearchUseCase`      | Nouveau texte + contexte session | `NavigationIntent` enrichi | Fusionne l'intent avec le contexte |
| `FormatResponseUseCase`    | Résultats + contexte             | Texte naturel              | Génère la réponse vocale           |
| `LaunchNavigationUseCase`  | `Destination` confirmée          | Intent Android / URL       | Déclenche Google Maps              |

### Couche 4 — Data / Infrastructure

#### 4.1 Interfaces Contracts (ports)

```
┌─────────────────────────────────────────────────────────────────┐
│  interface VoiceProcessor {                                     │
│      fun startListening(): Flow<VoiceResult>                    │
│      fun speak(text: String): Flow<TtsState>                    │
│      fun stop()                                                 │
│  }                                                              │
│                                                                 │
│  interface NlpProcessor {                                       │
│      suspend fun extractIntent(                                 │
│          text: String,                                          │
│          context: ConversationSession?                           │
│      ): NavigationIntent                                        │
│                                                                 │
│      suspend fun isConfirmation(text: String): Boolean           │
│      suspend fun isCancellation(text: String): Boolean           │
│  }                                                              │
│                                                                 │
│  interface PlacesRepository {                                   │
│      suspend fun searchNearby(                                  │
│          query: String,                                         │
│          location: LatLng,                                      │
│          radiusMeters: Int = 5000                                │
│      ): Result<List<Destination>>                               │
│                                                                 │
│      suspend fun textSearch(                                    │
│          query: String                                          │
│      ): Result<List<Destination>>                               │
│  }                                                              │
│                                                                 │
│  interface NavigationLauncher {                                  │
│      fun launch(destination: Destination): LaunchResult          │
│  }                                                              │
└─────────────────────────────────────────────────────────────────┘
```

#### 4.2 Implémentations (adapters)

| Interface            | Implémentations V1 (MVP)                                  | Implémentation V2 (AI)                                |
| -------------------- | --------------------------------------------------------- | ----------------------------------------------------- |
| `VoiceProcessor`     | `AndroidVoiceProcessor` (SpeechRecognizer + TextToSpeech) | `GeminiLiveVoiceProcessor` (streaming bidirectionnel) |
| `NlpProcessor`       | `RegexNlpProcessor` (pattern matching Kotlin)             | `GeminiNlpProcessor` (Gemini Nano on-device ou Cloud) |
| `PlacesRepository`   | `GooglePlacesRepository` (Places API REST/SDK)            | idem (stable)                                         |
| `NavigationLauncher` | `IntentNavigationLauncher` (Intent + fallback web)        | idem (stable)                                         |

---

## 3. Injection de Dépendances

**Framework** : Hilt (recommandé) ou Koin (alternative légère)

```
Module VoiceModule {
    V1 : bind VoiceProcessor → AndroidVoiceProcessor
    V2 : bind VoiceProcessor → GeminiLiveVoiceProcessor    ← changement 1 ligne
}

Module NlpModule {
    V1 : bind NlpProcessor → RegexNlpProcessor
    V2 : bind NlpProcessor → GeminiNlpProcessor             ← changement 1 ligne
}

Module DataModule {
    bind PlacesRepository → GooglePlacesRepository
    bind NavigationLauncher → IntentNavigationLauncher
}
```

**Point clé** : Le passage V1 → V2 se fait **uniquement** en changeant le binding dans le module DI. Zéro modification dans les use cases ou le ViewModel.

---

## 4. Modèle de Données

### 4.1 Entités Principales

#### ConversationSession

| Champ                 | Type                     | Description                             |
| --------------------- | ------------------------ | --------------------------------------- |
| `sessionId`           | `UUID`                   | Identifiant unique de session           |
| `state`               | `ConversationState`      | État courant (enum)                     |
| `turns`               | `List<ConversationTurn>` | Historique des échanges                 |
| `currentIntent`       | `NavigationIntent?`      | Intent en cours de résolution           |
| `resolvedDestination` | `Destination?`           | Destination confirmée (porte de sortie) |
| `startedAt`           | `Instant`                | Début de session                        |
| `lastActivityAt`      | `Instant`                | Dernière activité (pour timeout)        |

#### ConversationTurn

| Champ       | Type                   | Description |
| ----------- | ---------------------- | ----------- |
| `role`      | `Role` (USER / SYSTEM) | Qui parle   |
| `rawText`   | `String`               | Texte brut  |
| `timestamp` | `Instant`              | Horodatage  |

#### NavigationIntent

| Champ        | Type           | Description                               |
| ------------ | -------------- | ----------------------------------------- |
| `action`     | `IntentAction` | SEARCH, NAVIGATE, CONFIRM, CANCEL, REFINE |
| `query`      | `String?`      | Lieu recherché                            |
| `placeType`  | `String?`      | Type de lieu (restaurant, café, etc.)     |
| `qualifier`  | `Qualifier?`   | NEARBY, BEST_RATED, CHEAPEST, etc.        |
| `confidence` | `Float`        | Score de confiance [0.0, 1.0]             |

#### Destination

| Champ      | Type      | Description                          |
| ---------- | --------- | ------------------------------------ |
| `placeId`  | `String`  | ID Google Places                     |
| `name`     | `String`  | Nom du lieu                          |
| `address`  | `String`  | Adresse formatée                     |
| `lat`      | `Double`  | Latitude                             |
| `lng`      | `Double`  | Longitude                            |
| `rating`   | `Float?`  | Note moyenne                         |
| `distance` | `Double?` | Distance depuis la position courante |

### 4.2 Enums

```
enum ConversationState {
    IDLE, LISTENING, EXTRACTING, SEARCHING,
    PROPOSING, CLARIFYING, REFINING, NAVIGATING, ERROR
}

enum IntentAction {
    SEARCH, NAVIGATE, CONFIRM, CANCEL, REFINE
}

enum Qualifier {
    NEARBY, BEST_RATED, CHEAPEST, MOST_POPULAR
}

enum Role {
    USER, SYSTEM
}
```

---

## 5. Flux de Données dans l'Architecture

```
UI (Compose)
    │
    │  Événement: "bouton micro appuyé"
    ▼
ConversationViewModel
    │
    │  appelle
    ▼
ProcessVoiceInputUseCase
    │
    ├── VoiceProcessor.startListening()  →  texte brut
    │
    ├── NlpProcessor.extractIntent()     →  NavigationIntent
    │
    ├── Si intent complet :
    │   └── SearchPlaceUseCase
    │       └── PlacesRepository.searchNearby()  →  List<Destination>
    │
    ├── FormatResponseUseCase            →  texte réponse
    │
    ├── VoiceProcessor.speak(réponse)    →  TTS
    │
    └── Met à jour ConversationSession
            │
            ▼
        StateFlow<ConversationUiState>
            │
            ▼
        UI se recompose automatiquement
```

---

## 6. Schémas Associés

| Schéma                  | Fichier                                                                      | Description                                                    |
| ----------------------- | ---------------------------------------------------------------------------- | -------------------------------------------------------------- |
| Architecture en couches | [`schemas/architecture_couches.drawio`](schemas/architecture_couches.drawio) | Diagramme complet des 4 couches avec composants et dépendances |
| Modèle de données       | [`schemas/modele_donnees.drawio`](schemas/modele_donnees.drawio)             | Diagramme de classes UML des entités                           |
