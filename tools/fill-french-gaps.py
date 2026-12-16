#!/usr/bin/env python3
"""French rows for the keys Arabic carries and French does not, written from the English source.

The Arabic table is the reference: it is the owner's own language and the one kept complete. A key that exists there
and nowhere else in French is a row the interface will fall back to English for, so each one is translated here in
the same register as the rest of the table - identifiers a person looks up (SPI_SETDESKWALLPAPER, WorkerW, OSHI,
JavaFX, DSX_PYTHON) stay as they are, and "supported" is "pris en charge" because that is the word this table already
uses for it.
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

FRENCH = [
    " VRAM : la charge n'est pas exposée par le pilote",
    "Un profil fixe la vitesse et la hauteur transmises à la voix du système. Rien n'est enregistré et rien n'est envoyé.",
    "CLÉ D'API",
    'Adaptateur non signalé par ce bureau',
    'Tous les skins',
    "Disposez les panneaux sur un canevas, alignez-les sur une grille, réordonnez les calques, annulez et exportez la disposition en JSON. Cela modifie les dispositions de widgets du bureau ; cela ne réordonne pas les pages de l'application elle-même.",
    'INTÉGRÉ',
    'THÈME INTÉGRÉ',
    "L'écoute en arrière-plan est facultative et désactivée par défaut. Une fois l'interrupteur activé, le micro ne sert qu'à chercher ces phrases ; l'audio est transcrit sur cette machine et le clip est supprimé aussitôt.",
    'THÈME PERSONNALISÉ',
    "Modifie toutes les parties de l'interface.",
    'Modifie seulement {0} ; toutes les autres parties gardent le thème actuel.',
    'Fermer dans la zone de notification : non disponible sur ce bureau',
    'Composition appliquée',
    'Composition enregistrée',
    "L'historique de la conversation reste en mémoire pour cette session seulement ; il n'est pas écrit sur le disque.",
    'Personnalisé',
    "Aide à la conception pour cette application. Les réponses viennent soit d'un point d'accès de modèle que vous configurez avec votre propre clé, soit de l'assistant prédéfini intégré à cette copie ; le badge dit toujours lequel.",
    "POINT D'ACCÈS",
    'Effets activés',
    'Effets réduits',
    'Tous les éléments',
    "Chaque fichier est vérifié contre la somme de contrôle de l'éditeur avant toute installation, et les fichiers sont stockés chiffrés à côté de l'application.",
    'Entièrement pris en charge',
    'Donnez un nom à la composition pour la retrouver dans votre liste.',
    "Valeurs de registre dans HKCU DWM et Personalize ; un redémarrage d'Explorer est nécessaire pour la barre des tâches.",
    'DANS CETTE COMPILATION',
    'INSTALLÉ',
    "Application de bureau Java (JavaFX). Ce n'est pas un binaire Windows natif ; voir la matrice de compatibilité.",
    'Chemin de Java',
    "Environnement d'exécution Java",
    'LaunchAgent',
    "Linux : l'intégration au bureau se limite à ce que l'environnement de bureau expose",
    "Lisa répond avec le modèle de langage installé sur cette machine. Le badge au-dessus de la conversation nomme toujours le moteur qui répond, et la carte des actions liste ce qu'elle peut faire dans RYXO.",
    "Lisa pilote cette application, pas le système d'exploitation. RYXO exécute ces actions lui-même ; aucune n'est une commande shell. Pour la musique, Lisa dit au lecteur de musique du bureau quoi faire ; ce sont les commandes du lecteur lui-même, pas le contrôle du système d'exploitation. Une action sensible affiche ses arguments exacts et attend votre oui, et un refus est signalé comme un refus.",
    'MODÈLE',
    'CONNEXION AU MODÈLE',
    'PAS ENCORE EMPAQUETÉ',
    'NON PRIS EN CHARGE SUR CETTE PLATEFORME',
    'Nom requis',
    "Aucun capteur de ventilateur n'est exposé à l'application sur cette machine.",
    "Le système d'exploitation ne signale aucun adaptateur graphique. La charge du GPU n'est pas disponible sur cette machine.",
    "Aucun lieu n'est défini, donc il n'y a pas de météo à afficher. Définissez-en un dans les réglages.",
    "Aucun capteur n'a répondu sur cette machine, donc aucune valeur n'est affichée plutôt qu'une estimation.",
    'Non détecté',
    "Exposé par aucune API portable ; cette compilation ne l'invente pas",
    "Non signalé par le système d'exploitation sur cette machine",
    'Rien ne joue. Lancez une piste dans Spotify ou Musique et elle apparaît ici.',
    'Zone de notification : disponible sur ce bureau. Fermer dans la zone de notification prend effet à la prochaine fermeture de la fenêtre.',
    'Zone de notification : non disponible sur ce bureau ({0}), donc la fenêtre se ferme toujours normalement. Sous Windows, la fenêtre se ferme dans la zone de notification et le menu de la zone la rouvre ou la quitte.',
    'Les panneaux sont des emplacements de disposition. Un panneau devient actif quand un widget de ce type lui est lié sur la page Bureau.',
    'Partiellement pris en charge',
    "Choisissez parmi les applications en cours. La fermeture est propre et demande toujours confirmation. Les processus système, de sécurité, de pilote, audio, d'entrée et d'accessibilité sont refusés, et l'anti-triche n'est jamais touché.",
    'Python est introuvable sur cette machine, donc le moteur ne peut pas démarrer même une fois le modèle présent. Installez Python 3.10 ou plus récent, ou définissez DSX_PYTHON.',
    "RYXO s'installe petit et grandit à la demande. Chaque partie ci-dessous dit de quoi elle est responsable, ",
    "RYXO s'installe petit et grandit à la demande. Chaque partie ci-dessous dit de quoi elle est responsable, sa taille, sa licence et si elle est présente sur cette machine. Ce qui n'est pas installé reste visible ici comme une option avec la façon de l'obtenir, et ses fichiers sont stockés chiffrés à côté de l'application.",
    "Lues depuis le système d'exploitation via OSHI. Tout ce que le système n'expose pas est marqué comme indisponible.",
    "Lu depuis le système d'exploitation. Tout ce que le système n'expose pas est marqué comme indisponible.",
    'Compteurs réels échantillonnés sur cette machine toutes les {0} s via OSHI',
    'Supprimer la clé',
    "Rouvre les applications fermées seulement si vous le demandez ; tout ce qu'il ne peut pas restaurer est signalé.",
    'Selon OSHI',
    "Les coins arrondis, l'ombre et l'opacité de la fenêtre sont appliqués par l'application elle-même. Flouter ce qui est derrière la fenêtre n'est pas possible depuis JavaFX, donc le fichier l'enregistre comme indisponible plutôt que de le simuler.",
    'SIGTERM, liste de refus appliquée',
    'Enregistrer la clé',
    "Changement d'une partie appliqué",
    'Entrée dans le dossier de démarrage',
    'Stockée dans ai.key avec des droits réservés au propriétaire',
    'Pris en charge',
    "Changements d'état du système",
    'ÉDITEUR DE THÈMES',
    'BIBLIOTHÈQUE DE THÈMES',
    'Tester la connexion',
    "Ce n'est pas une des actions propres de RYXO, donc rien n'a été exécuté. Je pilote cette application, pas le système d'exploitation.",
    "Les fichiers viennent des deux dépôts indiqués plus haut, sont vérifiés contre les sommes de contrôle de l'éditeur et conservés dans le dossier de modèles de l'application. Rien d'autre n'est téléchargé.",
    "La clé est écrite dans ai.key dans le dossier de données de cette application, lisible par votre seul compte. Elle n'est jamais journalisée, jamais réaffichée dans cette page et jamais envoyée ailleurs qu'au point d'accès ci-dessus. Laissez-la vide pour continuer avec l'assistant prédéfini.",
    "Il n'y a ni point d'accès, ni clé, ni chemin réseau : le fichier du modèle est sur cette machine et chaque réponse est calculée ici.",
    "Cette application n'a pas encore de surface {0}, donc ce changement ne peut pas s'appliquer ici.",
    "C'est le thème de bureau lui-même, pas le skin de l'application : son fond, son horloge, ses widgets, son dock et son lecteur. L'horloge lit l'heure du système, le calendrier de vraies dates, les compteurs le même échantillonneur que le tableau de bord, le lecteur la session multimédia que cette machine expose, et le visualiseur un vrai enregistrement de la sortie. Tout ce que le système ne fournit pas est affiché comme indisponible.",
    "Cette plateforme n'expose aucun capteur de température du processeur aux programmes utilisateur.",
    'Indisponible sur cette machine',
    'Non pris en charge',
    "VRAM non signalée : le pilote n'expose pas la charge",
    'VRAM non signalée / inconnue',
    'CE QUE LE PRÉDÉFINI PEUT RÉPONDRE',
    "Windows 10 seulement ; Windows 11 ignore l'essentiel",
    'Interface COM IDesktopWallpaper de Windows 8 ou ultérieur',
    'Windows empêche le remplacement du menu Démarrer par un tiers sans modifier le shell ; volontairement non tenté',
    'hôte sans bordure et toujours au premier plan, éventuellement rattaché à WorkerW.',
    'horloge',
    "dépend du firmware qui l'expose via WMI",
    'fermeture propre seulement, liste de refus appliquée',
    "installé mais pas en cours d'exécution",
    'écran de verrouillage',
    'plus de fils que de processeurs : le travail fera la queue',
    'nécessite un processus de rendu séparé',
    "aucune source de capteurs sur cette machine ne l'expose",
    "non disponible comme déclencheur ; aucune règle ne peut s'en servir",
    'non disponible sur cette plateforme',
    "non implémenté : aucune règle ne s'en sert, et il est indiqué ici plutôt que proposé dans l'éditeur",
    'un processeur',
    'applications ouvertes',
    'une partie a changé',
    'plusieurs parties ont changé',
    'lecture seule sous Windows 11',
    "nécessite l'enregistrement d'une extension du shell",
    "planifiée par l'application",
    'affichage de {0} sur {1} skins correspondants, {2} dans la bibliothèque',
    'barre des tâches',
    "l'appel au fond d'écran de Windows, SPI_SETDESKWALLPAPER",
    "l'appel à la fenêtre au premier plan de Windows comparé au rectangle du moniteur",
    "l'appel aux attributs de fenêtre de Windows, attributs 20/34/35/36. Windows n'expose pas de lecture, donc restaurer revient à la valeur par défaut du système.",
    'le plafond est plus grand que le tas que cet environnement utilisera, donc il ne mord jamais',
    "ce bureau n'expose aucune API publique pour cela",
    'inconnu',
    'non pris en charge sur cette plateforme',
    'utilisateur',
    'mot d\'activation "{0}" - voix {1} - {2}',
    'cadre de fenêtre',
    'dans le tas que cet environnement utilisera',
    'dans les processeurs de cette machine',
    '{0} préférence',
    '{0} préférences',
    '{0} règle',
    '{0} règles',
]


def table(code):
    out = {}
    path = os.path.join(ROOT, "app/resources/i18n/%s.tsv" % code)
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out[key] = value
    return out


def main():
    ar = table("ar")
    fr = table("fr")
    missing = [k for k in ar if k not in fr]
    if len(missing) != len(FRENCH):
        print("the list has %d translations and %d keys are missing" % (len(FRENCH), len(missing)))
        return 1
    path = os.path.join(ROOT, "app/resources/i18n/fr.tsv")
    text = open(path, encoding="utf-8").read()
    if not text.endswith("\n"):
        text += "\n"
    for key, value in zip(missing, FRENCH):
        text += key + "\t" + value + "\n"
    open(path, "w", encoding="utf-8").write(text)
    print("added %d French rows" % len(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
