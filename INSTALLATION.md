# Installer l'écran d'accueil sur la télé

Les étapes 1 à 4 ne changent rien à ton accueil actuel. Seules les étapes 5 et 6 le remplacent, et l'étape 7 annule tout.

## 1. Préparer la télé

1. **Paramètres > Préférences relatives à l'appareil > À propos** : va sur **Build**, tout en bas, et appuie 7 fois sur OK. La télé annonce que tu es développeur.
2. Reviens en arrière, ouvre **Options pour les développeurs** et active **Débogage USB** (et **Débogage réseau** ou **sans fil** s'il existe).
3. Dans **Paramètres > Réseau et Internet**, ouvre ton Wi-Fi et note l'**adresse IP**, par exemple `192.168.1.25`.

## 2. Préparer l'ordinateur

Il faut `adb`, l'outil officiel de Google. Sous Windows, dans PowerShell :

```bash
winget install Google.PlatformTools
```

Ferme PowerShell et rouvre-le ensuite. Sous Mac, ou si la commande échoue : https://developer.android.com/tools/releases/platform-tools

## 3. Relier les deux

Remplace l'adresse par celle de ta télé :

```bash
adb connect 192.168.1.25
```

La télé demande d'autoriser l'ordinateur : coche **Toujours autoriser**, puis OK. Pour vérifier, cette commande doit afficher l'adresse suivie de `device` :

```bash
adb devices
```

## 4. Installer et essayer

Depuis le dossier où se trouve `NewOsTV.apk` :

```bash
adb install -r NewOsTV.apk
```

Sur la télé, ouvre **Applis**, puis **Le dock**. Essaie tout avant de continuer :

- [ ] chaque appli du dock s'ouvre ;
- [ ] Wi-Fi, Image, Son et Bluetooth ouvrent la bonne page ;
- [ ] HDMI affiche tes prises et bascule dessus ;
- [ ] **Fond d'écran > Ajouter mes photos** : le téléphone, sur le même Wi-Fi, lit le code et envoie une photo ;
- [ ] les boutons Netflix et Prime de la télécommande marchent.

## 5. En faire l'accueil

```bash
adb shell cmd package set-home-activity fr.newostv.launcher/.HomeActivity
```

Appuie sur **Accueil**, puis éteins et rallume la télé. Si « Le dock » apparaît dans les deux cas, c'est fini : saute l'étape 6.

## 6. Seulement si l'ancien accueil revient

Vérifie d'abord que cette commande cite bien `fr.newostv.launcher` et `com.google.android.tvlauncher` :

```bash
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Si oui, mets l'ancien accueil en pause (il n'est pas effacé) :

```bash
adb shell pm disable-user --user 0 com.google.android.tvlauncher
```

Si les noms sont différents, arrête-toi et demande. Ne désactive pas d'autre appli Xiaomi ou Google : certaines gèrent la télécommande ou les prises HDMI.

## 7. Revenir en arrière

```bash
adb shell pm enable com.google.android.tvlauncher
```

```bash
adb uninstall fr.newostv.launcher
```

## 8. Quand tout marche

Désactive **Débogage USB** dans les options pour les développeurs : cet accès n'a plus d'utilité au quotidien. Réactive-le pour une mise à jour ou pour revenir en arrière.
