# Maps+ — 01. Flux Conversationnel

> **Document** : Analyse du flux utilisateur vocal  
> **Version** : 1.0  
> **Date** : 16 février 2026  
> **Schémas associés** : `schemas/flux_principal.drawio`, `schemas/sequence_conversation.drawio`, `schemas/machine_etats.drawio`

---

## 1. Principe Général

Le flux Maps+ repose sur une **boucle conversationnelle itérative** entre l'utilisateur et l'assistant vocal. Chaque tour de conversation affine la requête jusqu'à atteindre une **porte de sortie** : une destination précise, confirmée par l'utilisateur, qui déclenche le lancement de l'itinéraire dans Google Maps.

```
ENTRÉE : Commande vocale de l'utilisateur
SORTIE : Lancement navigation Google Maps (App ou Web)
BOUCLE : Clarification / Affinage entre les deux
```

---

## 2. Les 6 Phases du Flux

### Phase 1 — Activation & Écoute

| Élément         | Détail                                                      |
| --------------- | ----------------------------------------------------------- |
| **Déclencheur** | Appui sur bouton / widget / wake word (V2)                  |
| **Composant**   | `VoiceProcessor` → `SpeechRecognizer` (V1)                  |
| **Sortie**      | Texte brut de la parole utilisateur                         |
| **Erreurs**     | Micro non disponible, permission refusée, silence (timeout) |

### Phase 2 — Extraction d'Intent

| Élément       | Détail                                                                |
| ------------- | --------------------------------------------------------------------- |
| **Entrée**    | Texte brut (ex: "Emmène-moi au restaurant italien le plus proche")    |
| **Composant** | `NlpProcessor` → Regex/Keywords (V1) ou Gemini (V2)                   |
| **Sortie**    | `NavigationIntent` structuré (action, lieu, qualificateur, confiance) |
| **Logique**   | Si confiance < seuil → Phase 4 (clarification)                        |

**Mapping des actions détectées :**

| Action     | Keywords déclencheurs (FR)                         | Exemples            |
| ---------- | -------------------------------------------------- | ------------------- |
| `SEARCH`   | "trouve", "cherche", "où est", "montre"            | "Trouve un café"    |
| `NAVIGATE` | "emmène", "va", "direction", "itinéraire", "route" | "Va au Louvre"      |
| `CONFIRM`  | "oui", "ok", "c'est bon", "on y va", "parfait"     | "Oui, on y va"      |
| `CANCEL`   | "non", "annule", "stop", "laisse tomber"           | "Annule"            |
| `REFINE`   | "plutôt", "non mais", "autre", "pas celui-là"      | "Plutôt un italien" |

### Phase 3 — Recherche de Lieu

| Élément          | Détail                                                             |
| ---------------- | ------------------------------------------------------------------ |
| **Entrée**       | `NavigationIntent` avec query et qualificateur                     |
| **Composant**    | `MapsRepository` → Google Places API (Nearby Search / Text Search) |
| **Sortie**       | Liste de `Destination` (1 à 3 résultats)                           |
| **Optimisation** | Cache local des résultats récents pour limiter les appels API      |

### Phase 4 — Reformulation & Présentation

| Élément       | Détail                                                          |
| ------------- | --------------------------------------------------------------- |
| **Entrée**    | Résultats Places ou demande de clarification                    |
| **Composant** | `FormatResponseUseCase` → Template (V1) ou Gemini (V2)          |
| **Sortie**    | Texte en langage naturel lu par TTS                             |
| **Exemples**  | "J'ai trouvé Le Bistrot à 300 mètres. On y va ?"                |
|               | "Je n'ai pas compris. Vous cherchez un lieu ou un itinéraire ?" |

### Phase 5 — Itération (Boucle)

L'utilisateur répond vocalement. Trois issues possibles :

| Réponse utilisateur  | Intent détecté      | Transition                             |
| -------------------- | ------------------- | -------------------------------------- |
| Confirmation         | `CONFIRM`           | → Phase 6 (sortie)                     |
| Refus / Modification | `REFINE`            | → Retour Phase 2 avec contexte enrichi |
| Nouvelle requête     | `SEARCH`/`NAVIGATE` | → Retour Phase 2 (nouveau contexte)    |
| Annulation           | `CANCEL`            | → Retour à IDLE                        |

**Point clé** : le contexte conversationnel est **conservé** entre les tours. Si l'utilisateur dit "plutôt un italien", le système sait qu'il parlait de restaurants.

### Phase 6 — Porte de Sortie (Lancement Navigation)

| Élément         | Détail                                                                      |
| --------------- | --------------------------------------------------------------------------- |
| **Condition**   | `NavigationIntent.action == CONFIRM` ET `resolvedDestination != null`       |
| **Composant**   | `LaunchNavigationUseCase`                                                   |
| **Stratégie 1** | Intent Android : `google.navigation:q=lat,lng` → App Google Maps            |
| **Stratégie 2** | Fallback Web : `https://www.google.com/maps/dir/?api=1&destination=lat,lng` |
| **Feedback**    | TTS : "C'est parti, itinéraire lancé vers [nom du lieu]"                    |

---

## 3. Gestion du Contexte Conversationnel

Le contexte est maintenu dans un objet `ConversationSession` qui persiste entre les tours :

```
Tour 1 : "Trouve un restaurant"
  → intent: SEARCH, query: "restaurant", qualifier: null

Tour 2 : "Plutôt un italien"
  → intent: REFINE
  → Enrichissement : query: "restaurant italien" (fusion avec tour 1)

Tour 3 : "Oui, le premier"
  → intent: CONFIRM
  → Résolution : destination = résultats[0]
  → SORTIE → Google Maps
```

**Règles d'enrichissement :**

- `REFINE` → **fusionne** avec le contexte précédent (ne le remplace pas)
- `SEARCH` / `NAVIGATE` → **remplace** le contexte (nouvelle recherche)
- `CONFIRM` → **verrouille** la destination et déclenche la sortie
- `CANCEL` → **efface** tout le contexte

---

## 4. Scénarios d'Erreur

| Scénario                        | Détection                   | Réponse système                                           |
| ------------------------------- | --------------------------- | --------------------------------------------------------- |
| STT ne comprend rien            | `onError(ERROR_NO_MATCH)`   | "Je n'ai pas compris. Pouvez-vous répéter ?"              |
| Aucun résultat Places           | Liste vide                  | "Je n'ai rien trouvé pour [query]. Essayez autre chose ?" |
| Intent ambigu (confiance < 0.5) | Score NLP bas               | "Vous voulez chercher un lieu ou lancer un itinéraire ?"  |
| Timeout (60s sans réponse)      | Timer                       | Retour à IDLE silencieux                                  |
| Google Maps absent              | `resolveActivity() == null` | Fallback web automatique                                  |
| Réseau indisponible             | Exception réseau            | "Pas de connexion. Réessayez plus tard."                  |

---

## 5. Schémas Associés

| Schéma          | Fichier                                                                        | Description                                                 |
| --------------- | ------------------------------------------------------------------------------ | ----------------------------------------------------------- |
| Flux principal  | [`schemas/flux_principal.drawio`](schemas/flux_principal.drawio)               | Vue d'ensemble du flux avec boucle et porte de sortie       |
| Séquence        | [`schemas/sequence_conversation.drawio`](schemas/sequence_conversation.drawio) | Diagramme de séquence multi-acteurs sur un scénario complet |
| Machine à états | [`schemas/machine_etats.drawio`](schemas/machine_etats.drawio)                 | Automate à états finis de la conversation                   |
