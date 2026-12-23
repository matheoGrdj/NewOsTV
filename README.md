# NewOsTV

Un écran d'accueil sans pub pour une Xiaomi Mi TV P1 43" (Android 11) : une horloge, un dock avec tes applis, et les réglages à portée de main.

- **Installer sur la télé, ou revenir en arrière :** [INSTALLATION.md](INSTALLATION.md)
- **Déplacer ou retirer une appli :** appui long sur OK dans le dock, ou bouton « Mes applis ».
- **Garder la télé fluide :** l'accueil ferme les applis restées en arrière-plan quand tu en ouvres une autre, et après 20 secondes puis 2 minutes sur l'accueil. La dernière appli ouverte est épargnée, tout comme la musique en cours et les applis propres à la télé.
- **Changer de fond d'écran, ajouter ou retirer tes photos :** bouton « Fond d'écran ». Les photos passent du téléphone à la télé par le Wi-Fi de la maison, sans passer par internet, et seulement pendant que le QR code est affiché.

## Pour développer

Application Android en Java. Une seule bibliothèque : ZXing, pour dessiner le QR code. Il faut un JDK 17 ou plus récent et le SDK Android 34.

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew assembleRelease
```

Les tests pilotent l'écran avec les touches de la télécommande et enregistrent des captures dans `app/build/captures`.
L'application se trouve ensuite dans `app/build/outputs/apk/release/app-release.apk`.

`app/perso.keystore` est la clé de signature, volontairement dans le dépôt : sans elle, une mise à jour ne pourrait pas remplacer la version installée. Elle ne protège rien d'autre ; il ne faut pas la réutiliser pour une application publiée.

Les paysages sont dans `app/src/main/assets/paysages` (JPEG en 1920 x 1080) : il suffit d'en ajouter ou d'en enlever. Auteurs et licences : `app/src/main/assets/credits-photos.txt`.
Le dessin `outils/images/paysage.svg` ne sert que s'il n'y a plus aucune image ; `node outils/images/generer.js` le régénère (nécessite Playwright).
Police Outfit sous licence OFL : voir `licences/`.
