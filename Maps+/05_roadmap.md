# Maps+ — 05. Roadmap de Développement

> **Document** : Planning de développement MVP (10 jours) et vision V2  
> **Version** : 1.0  
> **Date** : 16 février 2026

---

## 1. Planning MVP — 10 Jours

### Vue d'Ensemble

```
Semaine 1                                          Semaine 2
J1      J2      J3      J4      J5      J6      J7      J8      J9      J10
├───────┼───────┼───────┼───────┼───────┼───────┼───────┼───────┼───────┤
│▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓│                                               │
│   FONDATIONS (J1-J3)  │                                               │
│                       │▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓│                       │
│                       │   BOUCLE CORE (J4-J6)  │                       │
│                       │                       │▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓│
│                       │                       │   POLISH & SHIP (J7-10)│
└───────────────────────┴───────────────────────┴───────────────────────┘
```

---

### Sprint 1 — Fondations (Jours 1–3)

#### Jour 1 : Setup Projet & Architecture

| Tâche                          | Détail                                                                     | Livrable                                |
| ------------------------------ | -------------------------------------------------------------------------- | --------------------------------------- |
| Créer le projet Android Studio | Kotlin, Compose, min SDK 26, Gradle KTS                                    | Projet compilable                       |
| Structurer les packages        | `ui/`, `domain/`, `data/`, `di/`                                           | Arborescence Clean Arch                 |
| Configurer Hilt                | Modules DI de base                                                         | `AppModule`, `VoiceModule`, `NlpModule` |
| Définir les interfaces         | `VoiceProcessor`, `NlpProcessor`, `PlacesRepository`, `NavigationLauncher` | Interfaces Kotlin                       |
| Définir les entités            | `ConversationSession`, `NavigationIntent`, `Destination`                   | Data classes                            |

#### Jour 2 : Intégration Vocale (STT + TTS)

| Tâche                               | Détail                                                | Livrable             |
| ----------------------------------- | ----------------------------------------------------- | -------------------- |
| Implémenter `AndroidVoiceProcessor` | Wrapper autour de `SpeechRecognizer` + `TextToSpeech` | Classe fonctionnelle |
| Gérer les permissions               | `RECORD_AUDIO` runtime avec rationale                 | Flow de permissions  |
| Tester STT → Texte                  | Dire une phrase, afficher le texte reconnu            | Démo fonctionnelle   |
| Tester Texte → TTS                  | Faire parler le device                                | TTS fonctionnel      |

#### Jour 3 : UI Minimale + ViewModel

| Tâche                                     | Détail                                             | Livrable                            |
| ----------------------------------------- | -------------------------------------------------- | ----------------------------------- |
| Créer `MainScreen` (Compose)              | Bouton micro central, zone texte, indicateur état  | Écran principal                     |
| Créer `ConversationViewModel`             | StateFlow `ConversationUiState`, gestion des états | ViewModel                           |
| Connecter UI ↔ ViewModel ↔ VoiceProcessor | Appui bouton → écoute → affichage texte → TTS      | Flow bout-en-bout (voix uniquement) |

**Checkpoint Sprint 1** : L'app écoute, transcrit, et parle. Pas encore de logique métier.

---

### Sprint 2 — Boucle Conversationnelle Core (Jours 4–6)

#### Jour 4 : Extracteur NLP (Regex)

| Tâche                           | Détail                                                               | Livrable             |
| ------------------------------- | -------------------------------------------------------------------- | -------------------- |
| Implémenter `RegexNlpProcessor` | Pipeline : normalisation → action → lieu → qualificateur → confiance | Classe fonctionnelle |
| Rédiger le corpus de test       | 50+ phrases FR couvrant SEARCH, NAVIGATE, CONFIRM, CANCEL, REFINE    | `test_corpus.csv`    |
| Tests unitaires                 | Valider chaque phrase du corpus → intent attendu                     | Tests passants       |

#### Jour 5 : Intégration Places API + Lancement Maps

| Tâche                                     | Détail                                                | Livrable               |
| ----------------------------------------- | ----------------------------------------------------- | ---------------------- |
| Configurer Google Cloud Console           | Activer Places API, créer clé API                     | Clé API fonctionnelle  |
| Implémenter `GooglePlacesRepository`      | Nearby Search + Text Search via SDK                   | Repository fonctionnel |
| Implémenter `IntentNavigationLauncher`    | Intent `google.navigation:` + fallback web            | Lancement Maps         |
| Implémenter `FusedLocationProviderClient` | Position courante + permission `ACCESS_FINE_LOCATION` | GPS fonctionnel        |

#### Jour 6 : Boucle Complète + Reformulation

| Tâche                               | Détail                                                       | Livrable                 |
| ----------------------------------- | ------------------------------------------------------------ | ------------------------ |
| Implémenter `FormatResponseUseCase` | Templates de réponse en français                             | Réponses naturelles      |
| Implémenter `ConversationSession`   | Stockage du contexte, enrichissement, timeout                | Contexte multi-tours     |
| Câbler le flux complet              | VOIX → NLP → PLACES → RÉPONSE → TTS → ITÉRATION              | **Boucle fonctionnelle** |
| Test du scénario principal          | "Trouve un restaurant" → clarification → confirmation → Maps | Scénario passant         |

**Checkpoint Sprint 2** : La boucle conversationnelle complète fonctionne de bout en bout.

---

### Sprint 3 — Polish, Edge Cases & Ship (Jours 7–10)

#### Jour 7 : Gestion d'Erreurs & Edge Cases

| Tâche                          | Détail                       | Livrable           |
| ------------------------------ | ---------------------------- | ------------------ |
| Erreur STT (no match, timeout) | Messages vocaux clairs       | Robustesse STT     |
| Aucun résultat Places          | "Je n'ai rien trouvé pour X" | Feedback explicite |
| Réseau indisponible            | Détection + message          | Mode dégradé       |
| Annulation ("stop", "annule")  | Retour à IDLE propre         | Flow annulation    |

#### Jour 8 : UX Polish

| Tâche                       | Détail                                                       | Livrable              |
| --------------------------- | ------------------------------------------------------------ | --------------------- |
| Indicateur visuel d'état    | Animation micro (écoute), spinner (traitement), wave (parle) | UI polish             |
| Feedback sonore entre tours | Bip subtil avant ré-écoute                                   | Fluidité perçue       |
| Sélection ordinale          | "Le deuxième" → résultats[1]                                 | Interaction naturelle |
| Disclaimer conduite         | Écran premier lancement                                      | Conformité légale     |

#### Jour 9 : Tests & Stabilisation

| Tâche                       | Détail                              | Livrable        |
| --------------------------- | ----------------------------------- | --------------- |
| Tests d'intégration         | Scénarios E2E sur device physique   | Rapport de test |
| Tests en conditions réelles | Voiture, rue, intérieur bruyant     | Retour terrain  |
| Fix bugs identifiés         | Corrections                         | Code stable     |
| Revue de code               | Qualité, conventions, documentation | Code propre     |

#### Jour 10 : Packaging & Livraison

| Tâche             | Détail                                    | Livrable      |
| ----------------- | ----------------------------------------- | ------------- |
| Build APK release | ProGuard, signature                       | APK signé     |
| README projet     | Installation, architecture, démo          | Documentation |
| Screencast démo   | Vidéo du scénario principal               | Démo          |
| Rétrospective     | Ce qui a fonctionné, ce qui reste à faire | Notes V2      |

---

## 2. Critères de Done MVP

| Critère                                                  | Validation                        |
| -------------------------------------------------------- | --------------------------------- |
| ✅ L'utilisateur peut parler et être compris             | STT → texte affiché               |
| ✅ L'intent est extrait correctement (>80% du corpus)    | Tests unitaires passants          |
| ✅ La recherche de lieu fonctionne                       | Places API retourne des résultats |
| ✅ La réponse est prononcée en langage naturel           | TTS fonctionnel                   |
| ✅ La conversation peut itérer (clarification, affinage) | Multi-tours OK                    |
| ✅ La porte de sortie fonctionne (confirmation → Maps)   | Navigation lancée                 |
| ✅ Le fallback web fonctionne si Maps absent             | URL web ouverte                   |
| ✅ Les erreurs sont gérées vocalement                    | Pas de crash, feedback clair      |

---

## 3. Vision V2 — Post-MVP

### 3.1 Fonctionnalités V2

| Feature                           | Priorité   | Effort estimé         | Dépendance         |
| --------------------------------- | ---------- | --------------------- | ------------------ |
| Migration NLP → Gemini Nano       | 🔴 Haute   | 3–5 jours             | Device compatible  |
| Multi-langue (EN, ES, DE, …)      | 🔴 Haute   | 2–3 jours (si Gemini) | Gemini NLP         |
| Favoris & historique (Room)       | 🟡 Moyenne | 2–3 jours             | —                  |
| Mode Gemini Live (full streaming) | 🟡 Moyenne | 5–7 jours             | API GA + stabilité |
| Rappels géolocalisés              | 🟡 Moyenne | 3–4 jours             | Geofencing API     |
| Widget home screen                | 🟢 Basse   | 1–2 jours             | —                  |
| Wear OS companion                 | 🟢 Basse   | 5+ jours              | —                  |
| Publication Play Store            | 🔴 Haute   | 2–3 jours             | Review Google      |

### 3.2 Timeline V2 Estimée

```
MVP DONE ──▶ Semaine 3-4           Semaine 5-6           Semaine 7-8
             ┌─────────────────┐   ┌─────────────────┐   ┌─────────────────┐
             │ Gemini Nano NLP │   │ Multi-langue     │   │ Play Store      │
             │ + Favoris Room  │   │ + Rappels        │   │ + Gemini Live   │
             │ + Tests users   │   │ + Widget         │   │ + Monetization  │
             └─────────────────┘   └─────────────────┘   └─────────────────┘
```

---

## 4. Dépendances Critiques

| Dépendance                        | Risque si indisponible     | Plan B                                         |
| --------------------------------- | -------------------------- | ---------------------------------------------- |
| Clé API Google Cloud (Places)     | App non fonctionnelle      | Préparer la clé J1                             |
| Device physique avec micro        | Tests STT impossibles      | Utiliser un émulateur avec micro host (limité) |
| Connexion réseau                  | Places API inaccessible    | Cache + mode dégradé                           |
| Google Maps sur le device de test | Test navigation impossible | Tester via fallback web                        |
