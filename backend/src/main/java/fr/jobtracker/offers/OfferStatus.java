package fr.jobtracker.offers;

/** Étape de suivi d'une offre (colonne du futur Kanban). */
public enum OfferStatus {
    /** Repérée */
    SPOTTED,
    /** Postulée */
    APPLIED,
    /** Relancée */
    FOLLOWED_UP,
    /** Entretien */
    INTERVIEW,
    /** Refus */
    REJECTED,
    /** Offre reçue */
    OFFER
}
