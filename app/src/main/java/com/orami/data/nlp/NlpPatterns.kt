package com.orami.data.nlp

import com.orami.data.nlp.NlpPatterns.PROPER_NAME
import com.orami.domain.model.Qualifier
import com.orami.domain.model.TravelMode

/**
 * Centralise l'ensemble des patterns Regex utilisés par [RegexNlpProcessor].
 *
 * Modifier ici pour ajuster la reconnaissance sans toucher à la logique
 * de traitement. Chaque section correspond à une entité NLP distincte.
 *
 * Conventions :
 * - Tous les patterns opèrent sur du texte **normalisé** (lowercase, sans accents)
 *   sauf [PROPER_NAME] qui opère sur le texte **original** (casse préservée).
 * - L'ordre des entrées dans les Maps est significatif : premier match gagne.
 */
object NlpPatterns {

    // ─────────────────────────────────────────────────────────────────────────
    // Actions
    // ─────────────────────────────────────────────────────────────────────────

    /** Intention de rechercher un lieu sans lancer la navigation */
    val SEARCH = listOf(
        Regex("\\b(trouve|cherche|montre|ou est|ou se trouve|recherche|affiche|localise|dis moi ou)\\b"),
        Regex("\\b(combien de temps|quelle duree|c est loin|ca prend combien|il faut combien|temps de trajet|duree du trajet|temps pour aller)\\b"),
        Regex("\\b(quelle distance|a quelle distance|c est a combien)\\b"),
        Regex("\\b(est ce que c est loin|c est long|ca met combien)\\b")
    )

    /** Intention de lancer une navigation vers un lieu */
    val NAVIGATE = listOf(
        Regex("\\b(emmene|conduis|amene|va vers|aller a|itineraire|direction|guide moi|navigue|demarre|lance la navigation)\\b")
    )

    /** Confirmation d'une proposition (destination ou résultat) */
    val CONFIRM = listOf(
        Regex("\\b(oui|yes|ok|c est ca|parfait|exactement|le premier|le deuxieme|le troisieme|le dernier| le cinquieme|celui la|d accord|valide|confirme|allons y|vas y)\\b")
    )

    /** Annulation de l'action ou de la session en cours */
    val CANCEL = listOf(
        Regex("\\b(annule|stop|arrete|laisse tomber|non|abandonne|quitte|pas ca|different|change|autre chose)\\b")
    )

    /** Affinage de la recherche précédente */
    val REFINE = listOf(
        Regex("\\b(plus pres|moins cher|ouvert maintenant|ouvert ce soir|le plus proche|filtre|trie|plutot|de preference|mieux note|plus populaire)\\b")
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Lieux — catégories génériques
    // Valeur : placeType compatible Google Places API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Map pattern normalisé → placeType Places API.
     * LinkedHashMap : le premier pattern qui matche est retenu.
     */
    val PLACE_CATEGORIES: Map<Regex, String> = linkedMapOf(
        // Restauration
        Regex("\\b(restaurant|resto|restau|manger|bouffer|bouffe)\\b")                     to "restaurant",
        Regex("\\b(cafe|brasserie|bar|bistrot|bistro|terrasse)\\b")                        to "cafe",
        Regex("\\b(boulangerie|boulanger|pain|croissant|viennoiserie)\\b")                 to "bakery",
        Regex("\\b(fast.?food|burger|pizza|kebab|sushi)\\b")                               to "meal_takeaway",

        // Santé
        Regex("\\b(pharmacie|pharma|medicament|parapharmacie)\\b")                         to "pharmacy",
        Regex("\\b(hopital|urgences|clinique|chu|samu)\\b")                               to "hospital",
        Regex("\\b(medecin|docteur|generaliste|cabinet medical)\\b")                       to "doctor",
        Regex("\\b(dentiste|orthodontiste)\\b")                                            to "dentist",

        // Mobilité
        Regex("\\b(station.?service|essence|carburant|pompe|gazole|gasoil)\\b")            to "gas_station",
        Regex("\\b(parking|se garer|stationnement|place de parking)\\b")                  to "parking",
        Regex("\\b(borne.?electrique|recharge.?electrique|ev.?charging)\\b")               to "electric_vehicle_charging_station",

        // Commerce
        Regex("\\b(supermarche|superette|epicerie|courses|grande surface)\\b")             to "supermarket",
        Regex("\\b(librairie|livres|bouquiniste|fnac)\\b")                                to "book_store",

        // Finance
        Regex("\\b(banque|agence bancaire|credit|agence)\\b")                              to "bank",
        Regex("\\b(distributeur|dab|retrait|guichet)\\b")                                  to "atm",

        // Hébergement
        Regex("\\b(hotel|auberge|logement|hebergement|chambre d hote)\\b")                 to "lodging",

        // Culture / Loisirs
        Regex("\\b(musee|exposition|galerie)\\b")                                          to "museum",
        Regex("\\b(cinema|film|seance|salle de cinema)\\b")                                to "movie_theater",
        Regex("\\b(theatre|spectacle|opera)\\b")                                           to "performing_arts_theater",
        Regex("\\b(salle de sport|gym|fitness|musculation|crossfit)\\b")                   to "gym",
        Regex("\\b(piscine|natation|aquatique|centre aquatique)\\b")                       to "swimming_pool",
        Regex("\\b(parc|jardin public|square|espace vert)\\b")                             to "park",

        // Éducation
        Regex("\\b(ecole|lycee|college|universite|fac|campus)\\b")                        to "school",

        // Religion
        Regex("\\b(eglise|cathedrale|mosque|synagogue|temple|lieu de culte)\\b")          to "place_of_worship"
    )

    /**
     * Nom propre dans le texte original (casse préservée).
     * Capture 1 à 4 mots commençant par une majuscule.
     */
    val PROPER_NAME = Regex(
        "\\b([A-Z][a-zA-ZÀ-ÿ'\\-]{1,}(?:\\s[A-Z][a-zA-ZÀ-ÿ'\\-]{1,}){0,3})\\b"
    )

    /**
     * Mots banals débutant par une majuscule à exclure de l'extraction
     * de noms propres (pronoms, articles, débuts de phrase courants).
     */
    val PROPER_NAME_BANWORDS: Set<String> = setOf(
        "Je", "Tu", "Il", "Elle", "On", "Nous", "Vous", "Ils", "Elles",
        "Le", "La", "Les", "Un", "Une", "Des", "Du", "De",
        "Ce", "Ca", "Cet", "Cette", "Ces",
        "Mon", "Ton", "Son", "Ma", "Ta", "Sa",
        "Que", "Qui", "Quoi", "Ou", "Comment", "Pourquoi", "Quand",
        "Emmene", "Conduis", "Amene", "Trouve", "Cherche", "Montre",
        "Annule", "Stop", "Ok", "Oui", "Non"
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Qualificateurs
    // Valeur : nom du [Qualifier] enum (utilisé via Qualifier.valueOf)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Map pattern normalisé → nom du [Qualifier].
     * Le premier pattern qui matche est retenu.
     */
    val QUALIFIERS: Map<Regex, Qualifier> = linkedMapOf(
        Regex("\\b(pres de moi|a proximite|proche|autour de moi|a moins de \\d+ ?km|le plus proche|pas loin)\\b")
                                                                                           to Qualifier.NEARBY,
        Regex("\\b(ouvert maintenant|ouvert ce soir|ouvert aujourd hui|ouvert le dimanche|ouvert|ouvre)\\b")
                                                                                           to Qualifier.OPEN_NOW,
        Regex("\\b(le premier|le deuxieme|le troisieme|le dernier|numero \\d+|le \\d+)\\b")
                                                                                           to Qualifier.ORDINAL,
        Regex("\\b(moins cher|pas cher|economique|bon marche|abordable|le moins cher)\\b") to Qualifier.CHEAPEST,
        Regex("\\b(mieux note|meilleur avis|le meilleur|top|populaire|le mieux note)\\b")  to Qualifier.BEST_RATED,
        Regex("\\b(le plus populaire|tendance|recommande|connu)\\b")                       to Qualifier.MOST_POPULAR
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Sélection ordinale → index 0-based
    // Opère sur du texte **normalisé** (sans accents, lowercase)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Map pattern normalisé → index 0-based dans la liste de résultats.
     * LinkedHashMap : premier match gagne. Ordre = du plus spécifique au plus vague.
     */
    val ORDINAL_INDEX: Map<Regex, Int> = linkedMapOf(
        Regex("\\b(le premier|premier|numero 1|numero un|le 1er|le 1)\\b")                to 0,
        Regex("\\b(le deuxieme|deuxieme|le second|second|numero 2|numero deux|le 2eme|le 2)\\b") to 1,
        Regex("\\b(le troisieme|troisieme|numero 3|numero trois|le 3eme|le 3)\\b")        to 2,
        Regex("\\b(le quatrieme|quatrieme|numero 4|numero quatre|le 4eme|le 4)\\b")       to 3,
        Regex("\\b(le cinquieme|cinquieme|numero 5|numero cinq|le 5eme|le 5)\\b")         to 4,
        Regex("\\b(le dernier|dernier)\\b")                                                to -1 // -1 = dernier élément
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Mode de transport
    // Valeur : [TravelMode] enum
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Map pattern normalisé → [TravelMode].
     * Le premier pattern qui matche est retenu.
     */
    val TRAVEL_MODES: Map<Regex, TravelMode> = linkedMapOf(
        Regex("\\b(a pied|en marchant|marche|pieds|pedestre)\\b")
                to TravelMode.WALKING,
        Regex("\\b(en voiture|en auto|en bagnole|en caisse|voiture|automobile|conduire)\\b")
                to TravelMode.DRIVING,
        Regex("\\b(en velo|a velo|en bicyclette|velo|cycliste|pedalant)\\b")
                to TravelMode.BICYCLING,
        Regex("\\b(en transport|transport en commun|en metro|en bus|en tram|en tramway|en rer|en train|transports|metro|bus|tram)\\b")
                to TravelMode.TRANSIT
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Heure de départ
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Patterns pour détecter une heure de départ dans le texte normalisé.
     * Le groupe 1 capture le texte brut de l'heure quand possible.
     */
    val DEPARTURE_TIME: List<Regex> = listOf(
        Regex("\\ba (\\d{1,2}h\\d{0,2})\\b"),                    // "à 8h", "à 14h30"
        Regex("\\ba (\\d{1,2} ?heures?(?: ?\\d{1,2})?)\\b"),     // "à 8 heures", "à 14 heures 30"
        Regex("\\b(demain (?:matin|soir|a \\d{1,2}h\\d{0,2}))\\b"),  // "demain matin", "demain à 8h"
        Regex("\\b(ce soir|cet apres midi|ce matin|maintenant)\\b"),  // périodes vagues
        Regex("\\bvers (\\d{1,2}h\\d{0,2})\\b"),                 // "vers 9h"
        Regex("\\bpour (\\d{1,2}h\\d{0,2})\\b")                  // "pour 8h30"
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Questions informationnelles
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Patterns détectant une question informative (durée, distance, temps)
     * plutôt qu'une commande de navigation.
     * Quand matchés ET l'action détectée est NAVIGATE → forcer SEARCH.
     */
    val INFO_QUESTION: List<Regex> = listOf(
        Regex("\\b(combien de temps|quelle duree|ca prend combien|il faut combien|temps de trajet|duree du trajet|temps pour aller)\\b"),
        Regex("\\b(quelle distance|a quelle distance|c est a combien|c est loin|est ce que c est loin)\\b"),
        Regex("\\b(ca met combien|c est long)\\b")
    )
}



