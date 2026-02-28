# Maps+ — 04. Analyse des Contraintes

> **Document** : Contraintes techniques, produit, légales et risques  
> **Version** : 1.0  
> **Date** : 16 février 2026

---

## 1. Contraintes Techniques

### 1.1 Couche Vocale (STT / TTS)

| ID    | Contrainte                                                                                     | Sévérité   | Impact                                          | Mitigation                                                                                             |
| ----- | ---------------------------------------------------------------------------------------------- | ---------- | ----------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| CT-01 | `SpeechRecognizer` nécessite Google App installée sur certains OEM (Huawei, Xiaomi ROM custom) | 🟡 Moyenne | Non-fonctionnement du STT sur ces devices       | Vérification au lancement via `SpeechRecognizer.isRecognitionAvailable()` ; écran explicatif si absent |
| CT-02 | STT natif = session discrète (pas de streaming continu). Pause obligatoire entre chaque tour   | 🔴 Élevée  | Conversation moins fluide, latence perçue       | Ré-ouvrir le listener immédiatement après le TTS ; feedback sonore/visuel pendant la transition        |
| CT-03 | Permission `RECORD_AUDIO` (runtime, catégorie "dangerous")                                     | 🟡 Moyenne | Refus utilisateur → app inutilisable            | UX de demande contextualisée (expliquer pourquoi) ; écran dégradé si refus                             |
| CT-04 | Qualité STT variable selon constructeur et moteur TTS                                          | 🟡 Moyenne | Transcriptions incorrectes sur certains devices | Utiliser la liste de candidats `onResults()` et le score de confiance                                  |
| CT-05 | TTS : initialisation asynchrone (`OnInitListener`)                                             | 🟢 Faible  | Crash si `speak()` appelé avant init            | Attendre `STATUS_SUCCESS` avant toute synthèse vocale                                                  |

### 1.2 Couche NLP

| ID    | Contrainte                                                                   | Sévérité   | Impact                                                 | Mitigation                                                              |
| ----- | ---------------------------------------------------------------------------- | ---------- | ------------------------------------------------------ | ----------------------------------------------------------------------- |
| CT-06 | Regex MVP fragile face aux formulations imprévues                            | 🔴 Élevée  | Échec de compréhension → frustration                   | Corpus de test 50+ phrases ; fallback "Je n'ai pas compris, reformulez" |
| CT-07 | Multi-langue non scalable en regex                                           | 🔴 Élevée  | V1 limitée au français                                 | V1 = français uniquement ; V2 Gemini résout nativement                  |
| CT-08 | Gemini Nano limité à certains devices (Pixel 8+, Samsung S24+, Pixel Tablet) | 🟡 Moyenne | Fonctionnalité IA indisponible sur la majorité du parc | Interface commune ; fallback transparent vers regex si Nano absent      |

### 1.3 Couche Maps / Réseau

| ID    | Contrainte                                                  | Sévérité   | Impact                                                                | Mitigation                                                          |
| ----- | ----------------------------------------------------------- | ---------- | --------------------------------------------------------------------- | ------------------------------------------------------------------- |
| CT-09 | Places API payante : $32/1000 requêtes (Nearby/Text Search) | 🔴 Élevée  | Dépassement du quota gratuit ($200/mois ≈ 6 250 req) en cas de succès | Cache agressif, limiter à 3 résultats, rate limiting côté client    |
| CT-10 | Google Maps app potentiellement absente du device           | 🟢 Faible  | Impossible de lancer la navigation native                             | Fallback URL web via navigateur ; détection via `resolveActivity()` |
| CT-11 | Latence réseau (Places API : 200–800ms selon connexion)     | 🟡 Moyenne | Temps de réponse perçu élevé                                          | Feedback vocal immédiat ("Je cherche…"), indicateur visuel          |
| CT-12 | Mode hors-ligne : aucune recherche possible sans réseau     | 🟡 Moyenne | App inutilisable hors connexion                                       | Message clair "Pas de connexion" ; cache des derniers résultats     |

### 1.4 Couche Localisation

| ID    | Contrainte                                              | Sévérité   | Impact                              | Mitigation                                           |
| ----- | ------------------------------------------------------- | ---------- | ----------------------------------- | ---------------------------------------------------- |
| CT-13 | Permission `ACCESS_FINE_LOCATION` (runtime)             | 🟡 Moyenne | Refus → pas de "nearby"             | Mode dégradé : recherche textuelle sans rayon        |
| CT-14 | GPS lent en intérieur ou au démarrage (cold start ~15s) | 🟡 Moyenne | Recherche nearby imprécise au début | Utiliser last known location en attendant le fix GPS |

---

## 2. Contraintes Produit & UX

| ID    | Contrainte                                                                                          | Sévérité   | Impact                                                          | Mitigation                                                                                                                 |
| ----- | --------------------------------------------------------------------------------------------------- | ---------- | --------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| CP-01 | Différenciation vs Google Assistant : "pourquoi ne pas juste dire 'Hey Google, itinéraire vers…' ?" | 🔴 Élevée  | Valeur perçue faible                                            | Focus sur la simplicité du flow unique (VOIX → MAPS, rien d'autre). Assistant fait tout, Maps+ fait UNE chose parfaitement |
| CP-02 | Contextualisation multi-tours : la 2e réplique doit comprendre le contexte de la 1re                | 🔴 Élevée  | "Plutôt un italien" ne fonctionne pas → rupture de l'expérience | Stocker le contexte dans `ConversationSession` ; enrichir l'intent (pas le remplacer)                                      |
| CP-03 | Hands-free complet : le lancement initial nécessite un toucher d'écran                              | 🟡 Moyenne | Pas vraiment "mains libres" dès le départ                       | Widget bouton unique ; V2 : Assistant intent filter pour activation vocale                                                 |
| CP-04 | Bruit ambiant (voiture, rue, transports) dégrade le STT                                             | 🟡 Moyenne | Transcriptions erronées fréquentes                              | Seuil de confiance STT ; demander répétition si score bas                                                                  |
| CP-05 | Timeout conversation : l'utilisateur ne répond plus                                                 | 🟢 Faible  | Session fantôme en mémoire                                      | Auto-reset après 60s d'inactivité                                                                                          |
| CP-06 | Résultats multiples : comment choisir vocalement ?                                                  | 🟡 Moyenne | "Le deuxième" doit être compris                                 | Numérotation explicite dans la réponse ("1. Le Bistrot, 2. Chez Marie") ; mapping ordinal → index                          |

---

## 3. Contraintes Légales & Store

| ID    | Contrainte                                                                                        | Sévérité   | Impact                                           | Mitigation                                                                                      |
| ----- | ------------------------------------------------------------------------------------------------- | ---------- | ------------------------------------------------ | ----------------------------------------------------------------------------------------------- |
| CL-01 | **RGPD** : audio envoyé à Google STT = traitement de données personnelles                         | 🔴 Élevée  | Obligation d'information + base légale           | MVP tout on-device (`SpeechRecognizer`), privacy policy claire, consentement explicite si cloud |
| CL-02 | **Google Play** : utilisation de permissions sensibles (micro, localisation) = review approfondie | 🟡 Moyenne | Risque de rejet ou délai de publication          | Déclaration complète dans le manifest + policy, justification dans la console Play              |
| CL-03 | **Google Maps Platform ToS** : interdiction de masquer les attributions Google                    | 🟡 Moyenne | Violation des CGU → suspension de la clé API     | Afficher "Powered by Google" dans l'app, mentionner les attributions                            |
| CL-04 | **Conduite automobile** : distraction au volant = risque de responsabilité                        | 🔴 Élevée  | Risque juridique si accident pendant utilisation | Mode conduite simplifié (zéro UI complexe), disclaimer légal au premier lancement               |
| CL-05 | **Stockage de données de localisation** (V2 : favoris, historique)                                | 🟡 Moyenne | Données sensibles → RGPD renforcé                | Stockage local uniquement (Room), pas de serveur tiers, option de suppression                   |

---

## 4. Matrice des Risques

### 4.1 Grille Probabilité × Impact

```
              │  Impact FAIBLE     Impact MOYEN       Impact ÉLEVÉ
──────────────┼─────────────────┬──────────────────┬─────────────────────
 Probabilité  │                 │                  │
 ÉLEVÉE       │                 │ CT-04 (STT OEM)  │ CT-06 (regex fragile)
              │                 │ CP-04 (bruit)    │ CP-01 (vs Assistant)
              │                 │                  │ CT-07 (multi-langue)
──────────────┼─────────────────┼──────────────────┼─────────────────────
 Probabilité  │                 │ CT-02 (session)  │ CT-09 (coût API)
 MOYENNE      │                 │ CT-11 (latence)  │ CP-02 (contexte)
              │                 │ CT-08 (Nano)     │ CL-01 (RGPD)
              │                 │ CT-12 (offline)  │ CL-04 (conduite)
──────────────┼─────────────────┼──────────────────┼─────────────────────
 Probabilité  │ CT-05 (TTS init)│ CT-13 (GPS perm) │
 FAIBLE       │ CP-05 (timeout) │ CT-14 (cold GPS) │
              │ CT-10 (Maps abs)│ CL-02 (Play rev) │
              │                 │ CL-03 (attrib)   │
```

### 4.2 Top 5 des Risques (classement pondéré)

| Rang  | Risque                                                                       | Score       | Action prioritaire                                                    |
| ----- | ---------------------------------------------------------------------------- | ----------- | --------------------------------------------------------------------- |
| **1** | **CT-06** — Le regex MVP ne comprend pas assez de formulations → frustration | 🔴 Critique | Corpus de test 50+ phrases minimum ; fallback vocal systématique      |
| **2** | **CP-01** — Différenciation insuffisante vs Google Assistant natif           | 🔴 Critique | Focus UX sur la simplicité du flux unique, pas un assistant générique |
| **3** | **CT-09** — Coût Places API dépasse le gratuit en production                 | 🔴 Élevé    | Cache local, limiter à 3 résultats, rate limiting, monitoring quota   |
| **4** | **CP-02** — Perte de contexte entre les tours de conversation                | 🔴 Élevé    | `ConversationSession` avec enrichissement incrémental des intents     |
| **5** | **CL-01** — Conformité RGPD sur le traitement audio                          | 🟡 Élevé    | MVP tout on-device, privacy policy, consentement explicite V2         |

---

## 5. Plan de Mitigation Prioritaire

### Phase MVP (Jour 1–10)

| Risque | Action concrète                                         | Responsable | Livrable          |
| ------ | ------------------------------------------------------- | ----------- | ----------------- |
| CT-06  | Rédiger corpus de 50 phrases FR de test                 | Dev         | `test_corpus.csv` |
| CT-06  | Implémenter fallback "Je n'ai pas compris" systématique | Dev         | Code              |
| CP-02  | Implémenter `ConversationSession` avec enrichissement   | Dev         | Code              |
| CT-09  | Ajouter cache in-memory des résultats (5 min TTL)       | Dev         | Code              |
| CL-04  | Rédiger disclaimer conduite au 1er lancement            | Product     | Texte + UI        |
| CT-02  | Feedback sonore/visuel entre les tours STT              | Dev         | Code              |

### Phase Post-MVP

| Risque | Action concrète                                    | Livrable           |
| ------ | -------------------------------------------------- | ------------------ |
| CP-01  | Tests utilisateurs A/B vs Assistant Google         | Rapport UX         |
| CT-07  | Migration vers Gemini Nano/Cloud pour multi-langue | Code V2            |
| CL-01  | Audit RGPD complet avant publication               | Rapport conformité |
| CT-09  | Dashboard monitoring quota Places API              | Dashboard GCP      |
