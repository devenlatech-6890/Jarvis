package com.deven.jarvis.data

enum class BloatLevel(val label: String) {
    SAFE("Sûr à retirer"),
    CAUTION("À vérifier"),
    RISKY("À vos risques et périls")
}

data class BloatEntry(val pkg: String, val name: String, val why: String, val level: BloatLevel)

/**
 * Liste de départ pour OnePlus (OxygenOS) + Google. Elle est volontairement courte et prudente :
 * ces noms de paquets peuvent varier selon la version du système. Vérifie toujours avant de retirer.
 */
object BloatList {
    val entries = listOf(
        BloatEntry("com.facebook.appmanager", "Facebook App Manager", "Service Facebook préinstallé, il tourne en fond sans que tu aies l'appli.", BloatLevel.SAFE),
        BloatEntry("com.facebook.services", "Facebook Services", "Idem : service de fond lié à Facebook.", BloatLevel.SAFE),
        BloatEntry("com.facebook.system", "Facebook Installer", "Installateur Facebook préinstallé.", BloatLevel.SAFE),
        BloatEntry("com.netflix.partner.activation", "Netflix (activation partenaire)", "Sert uniquement à l'activation de Netflix par le constructeur.", BloatLevel.SAFE),
        BloatEntry("com.amazon.mShop.android.shopping", "Amazon Shopping", "Appli commerciale préinstallée.", BloatLevel.SAFE),
        BloatEntry("com.spotify.music", "Spotify", "Préinstallé par partenariat. Garde-le si tu l'utilises.", BloatLevel.SAFE),
        BloatEntry("com.linkedin.android", "LinkedIn", "Préinstallé par partenariat. Garde-le si tu l'utilises.", BloatLevel.SAFE),
        BloatEntry("com.android.egg", "Easter egg Android", "Gadget sans utilité.", BloatLevel.SAFE),
        BloatEntry("com.google.android.videos", "Google TV (Films)", "Remplaçable par YouTube ou une autre appli vidéo.", BloatLevel.SAFE),
        BloatEntry("com.google.android.apps.magazines", "Google Actualités", "Fil d'actus que beaucoup n'utilisent jamais.", BloatLevel.SAFE),
        BloatEntry("com.google.android.music", "Play Musique (ancien)", "Ancienne appli abandonnée par Google.", BloatLevel.SAFE),
        BloatEntry("com.google.android.printservice.recommendation", "Recommandation d'impression", "Utile seulement si tu imprimes depuis le téléphone.", BloatLevel.SAFE),
        BloatEntry("com.heytap.music", "Musique OnePlus", "Lecteur musique constructeur, inutile si tu as une autre appli.", BloatLevel.SAFE),
        BloatEntry("com.heytap.browser", "Navigateur OnePlus", "Inutile si tu utilises Brave, Chrome ou Firefox.", BloatLevel.CAUTION),
        BloatEntry("com.oplus.logkit", "Log Kit", "Outil de diagnostic constructeur, collecte des logs.", BloatLevel.CAUTION),
        BloatEntry("com.heytap.cloud", "Cloud OnePlus", "Sauvegarde cloud constructeur. À garder si tu t'en sers.", BloatLevel.CAUTION),
        BloatEntry("com.oplus.games", "Game Space", "Mode jeu OnePlus. Retire-le seulement si tu ne joues pas.", BloatLevel.CAUTION),
        BloatEntry("com.oplus.melody", "OnePlus Buds", "Appli des écouteurs OnePlus. Inutile sans eux.", BloatLevel.CAUTION),
        BloatEntry("com.google.android.apps.tachyon", "Google Meet", "Visio Google. Garde-le si tu t'en sers.", BloatLevel.CAUTION),
        BloatEntry("com.google.android.projection.gearhead", "Android Auto", "Nécessaire seulement en voiture compatible.", BloatLevel.CAUTION),
        BloatEntry("com.google.android.apps.wellbeing", "Bien-être numérique", "Statistiques de temps d'écran. Peut servir au contrôle parental.", BloatLevel.CAUTION),
        BloatEntry("com.heytap.mcs", "Heytap Push (MCS)", "Service de notifications constructeur. Le retirer peut casser des notifications.", BloatLevel.RISKY),
        BloatEntry("com.heytap.openid", "Heytap OpenID", "Identifiant publicitaire constructeur. Certaines fonctions OnePlus en dépendent.", BloatLevel.RISKY)
    )

    private val byPkg = entries.associateBy { it.pkg }
    fun find(pkg: String): BloatEntry? = byPkg[pkg]
}
