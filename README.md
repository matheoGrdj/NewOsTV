# NewOsTV

Un écran d'accueil sans pub pour une Xiaomi Mi TV P1 43" (Android 11) : une horloge, un dock avec tes applis, et les réglages à portée de main.

- **Installer sur la télé, ou revenir en arrière :** [INSTALLATION.md](INSTALLATION.md)
- **Déplacer ou retirer une appli :** appui long sur OK dans le dock, ou bouton « Mes applis ».

## Pour développer

Application Android en Java, sans aucune bibliothèque. Il faut un JDK 17 ou plus récent et le SDK Android 34.

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew assembleRelease
```

Les tests pilotent l'écran avec les touches de la télécommande et enregistrent des captures dans `app/build/captures`.
L'application se trouve ensuite dans `app/build/outputs/apk/release/app-release.apk`.

`app/perso.keystore` est la clé de signature, volontairement dans le dépôt : sans elle, une mise à jour ne pourrait pas remplacer la version installée. Elle ne protège rien d'autre ; il ne faut pas la réutiliser pour une application publiée.

Pour changer le paysage, modifie `outils/images/paysage.svg`, puis lance `node outils/images/generer.js` (nécessite Playwright).
Police Outfit sous licence OFL : voir `licences/`.
