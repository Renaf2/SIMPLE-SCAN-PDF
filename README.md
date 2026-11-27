# 📄 Scan PDF

**Scanne tes documents en PDF depuis ton téléphone Android. Simple, gratuit, sans pub, sans pistage.**

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Licence MIT](https://img.shields.io/badge/licence-MIT-blue)
![Sans pub](https://img.shields.io/badge/publicit%C3%A9-aucune-brightgreen)
![Hors ligne](https://img.shields.io/badge/Internet-non%20requis-brightgreen)

<!--
Ajoute ici 2 ou 3 captures d'écran de l'application :
1. Mets les images dans un dossier `screenshots/` du dépôt.
2. Décommente les lignes ci-dessous et adapte les noms de fichiers.

<p align="center">
  <img src="screenshots/accueil.png" width="240" alt="Liste des documents">
  <img src="screenshots/apercu.png" width="240" alt="Aperçu d'un document">
</p>
-->

## ✨ Fonctions

| | |
|---|---|
| 📷 **Scanner** | Détection automatique des bords, recadrage, filtres, plusieurs pages, import depuis la galerie |
| 🪪 **Carte d'identité** | Onglet dédié : scan du recto puis du verso, réunis sur **une seule page A4**, avec filigrane facultatif (texte + date) contre la réutilisation frauduleuse |
| 📚 **Tes documents** | Liste, aperçu, renommer, supprimer |
| 🔍 **Recherche et tri** | Recherche par nom (sans tenir compte des accents), tri par date ou par nom |
| ✅ **Sélection multiple** | Appui long sur un document, puis partage, suppression ou fusion groupés |
| 🖼️ **Aperçus** | Miniature de la première page de chaque document dans la liste, avec la date, le nombre de pages et la taille du fichier |
| 📉 **Réduire la taille** | Menu ⋮ d'un document → « Réduire la taille » : 3 niveaux (haute qualité, équilibrée, très compact). Une copie plus légère est créée, l'original est conservé |
| 🔗 **Fusion de PDF** | Réunis plusieurs documents en un seul, dans l'ordre choisi. Les originaux sont conservés |
| 🔤 **Lire le texte (OCR)** | Reconnaît le texte d'un scan pour le copier ou le partager |
| 📤 **Partager / Enregistrer** | Feuille de partage Android, ou « Enregistrer sous… » dans le dossier de ton choix |

L'interface est disponible en **français** et en **anglais**, avec thème clair et sombre automatiques.

## 🔒 Vie privée

- **Aucun accès à Internet** : la permission est retirée explicitement dans le manifeste.
- **Aucune permission** demandée.
- **Aucune publicité**, aucun outil de statistiques, aucun suivi d'erreurs, aucun compte.
- Tes documents restent **sur ton téléphone**, dans l'espace privé de l'application, et ne sont pas inclus dans les sauvegardes Google.
- Un document ne sort que si **tu** le partages ou l'enregistres.
- La lecture du texte et la fusion de PDF se font **entièrement sur l'appareil**.

Détails : [politique de confidentialité](PRIVACY.md).

> **Une précision honnête :** le scan lui-même (caméra, détection des bords, filtres) est fourni par le scanner de documents de **Google ML Kit**, qui s'exécute via les **services Google Play** de ton téléphone. L'application n'envoie rien, mais elle ne contrôle pas la politique de ces services. Nécessite donc un téléphone avec Google Play Services et au moins 1,7 Go de RAM.

## 📥 Installer

1. Va dans l'onglet [**Releases**](../../releases) et télécharge le fichier `.apk` de la dernière version.
2. Ouvre-le sur ton téléphone. Android te demandera d'autoriser l'installation depuis ton navigateur ou ton gestionnaire de fichiers : accepte pour cette fois.
3. Si **Google Play Protect** affiche un avertissement « application inconnue », c'est normal : l'application n'est pas publiée sur le Play Store. Choisis **Installer quand même**.

**Prérequis :** Android 8.0 ou plus récent, avec les services Google Play.

## 🛠️ Compiler le projet

Pour modifier le code ou compiler toi-même :

1. Installe [Android Studio](https://developer.android.com/studio) (gratuit).
2. **Open** → choisis le dossier du projet. Accepte « Trust Project ».
3. Attends la fin de la synchronisation Gradle. Si on te demande un JDK pour Gradle, choisis la version **21**.
4. Active le **mode développeur** et le **débogage USB** sur ton téléphone (sur Xiaomi : aussi **Installer via USB**), branche-le, choisis-le en haut, puis clique sur ▶.

Pour fabriquer un APK : **Build → Generate Signed App Bundle / APK → APK**.
Garde ta clé de signature (`.jks`) **hors du dépôt** et sauvegarde-la : sans elle, impossible de publier des mises à jour.

## 🧱 Structure

```
app/src/main/java/com/simplescan/pdf/
├── MainActivity.kt        Scanner, navigation, sélection, fusion, OCR, partage
├── DocumentStore.kt       Import, fusion, renommage, suppression, recherche et tri
├── TextExtractor.kt       Lecture du texte (ML Kit, modèle embarqué)
├── PdfOptimizer.kt        Réduction de la taille (recompression JPEG, copie)
├── ThumbnailCache.kt      Aperçus de la première page (cache mémoire)
├── IdCardPdf.kt           Carte d'identité : recto + verso sur une page A4, filigrane
└── ui/
    ├── HomeScreen.kt      Liste, recherche, tri, sélection multiple
    ├── DocumentScreen.kt  Aperçu et menu du document
    ├── PdfPages.kt        Affichage des pages (moteur PDF d'Android)
    ├── PdfThumbnail.kt    Aperçu de la première page
    ├── OcrDialog.kt       Fenêtre du texte lu
    ├── Dialogs.kt         Confirmations et attente
    └── Theme.kt           Thème clair / sombre / couleurs dynamiques
```

**Technologies :** Kotlin 2.0, Jetpack Compose (Material 3), Android Gradle Plugin 8.7.

**Bibliothèques :**
- [Google ML Kit Document Scanner](https://developers.google.com/ml-kit/vision/doc-scanner/android) (scan)
- [Google ML Kit Text Recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2/android) (OCR, modèle latin embarqué)
- [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) (fusion de PDF, licence Apache 2.0)

## 🗺️ Idées pour la suite

- [ ] Signature manuscrite sur un document
- [ ] Réorganiser ou supprimer des pages d'un document
- [ ] Compression de PDF
- [ ] Version sans Google Play Services (scan à base d'OpenCV)

Les idées et retours sont les bienvenus : ouvre une [issue](../../issues).

## 🤝 Contribuer

Les contributions sont bienvenues : signale un bug, propose une amélioration, ou envoie une *pull request*. Garde l'esprit du projet : **simple, gratuit, sans pub, sans collecte de données**.

## 📜 Licence

Code publié sous licence [MIT](LICENSE).

## 📝 Historique

- **1.4** — Aperçu de la première page dans la liste, taille des fichiers affichée, réduction de la taille des PDF.
- **1.3** — Onglets « Documents » / « Carte d'identité » (recto + verso sur une page A4, filigrane facultatif), logo dans « À propos ».
- **1.2** — Écran « À propos » (version, vie privée, licence, lien vers le code source).
- **1.1** — Nouvelle icône, recherche et tri, sélection multiple, fusion de PDF, lecture du texte (OCR).
- **1.0** — Version initiale : scan, liste, partage, renommer, supprimer.
