# Installer l'écran d'accueil sur la télé

Les étapes 1 à 4 ne changent rien à ton accueil actuel. Seules les étapes 5 et 6 le remplacent, et l'étape 7 annule tout.

Sur la Mi TV P1 43" (MiTV-MOOQ0), l'étape 6 est nécessaire : l'accueil d'origine a une priorité plus haute, donc l'étape 5 ne suffit pas.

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

Si la connexion échoue avec l'erreur 10060, l'adresse n'est sans doute pas la bonne. Cette ligne, dans PowerShell, cherche les appareils en mode débogage (adapte `192.168.1` à ton réseau) :

```bash
$r = 1..254 | ForEach-Object { $c = New-Object Net.Sockets.TcpClient; [pscustomobject]@{ ip = "192.168.1.$_"; c = $c; t = $c.ConnectAsync("192.168.1.$_", 5555) } }; Start-Sleep 5; $r | Where-Object { $_.c.Connected } | ForEach-Object { "Trouve : " + $_.ip }; "Recherche terminee"
```

### Mesurer la lenteur avant de toucher à quoi que ce soit

Ces commandes ne font que lire. Garde leurs réponses : elles disent d'où vient la lenteur, et serviront à comparer après.

La place libre (en dessous de 1 Go environ, la télé manque de place) :

```bash
adb shell df -h /data
```

La mémoire, et les applis qui en prennent le plus :

```bash
adb shell dumpsys meminfo
```

Ce qui fait travailler la télé en ce moment :

```bash
adb shell top -b -n 1 -m 15
```

Les applis installées en plus de celles d'origine :

```bash
adb shell pm list packages -3
```

Chronomètre aussi à la main : **Accueil** jusqu'à l'affichage, puis l'ouverture de YouTube et de Netflix.

## 4. Installer et essayer

Depuis le dossier où se trouve `NewOsTV.apk` :

```bash
adb install -r NewOsTV.apk
```

Sur la télé, ouvre **Applis**, puis **Le dock**. Essaie tout avant de continuer :

- [ ] chaque appli du dock s'ouvre ;
- [ ] Wi-Fi, Image, Son et Bluetooth ouvrent la bonne page ;
- [ ] HDMI affiche tes prises et bascule dessus ;
- [ ] si tu regardes la TNT par l'antenne : son appli est bien dans **Mes applis** ;
- [ ] le bouton micro de la télécommande lance toujours la recherche ;
- [ ] **Fond d'écran > Ajouter mes photos** : le téléphone, sur le même Wi-Fi, lit le code et envoie une photo ;
- [ ] les boutons Netflix et Prime de la télécommande marchent.

## 5. En faire l'accueil

```bash
adb shell cmd package set-home-activity fr.newostv.launcher/.HomeActivity
```

Appuie sur **Accueil**, puis éteins et rallume la télé. Si « Le dock » apparaît dans les deux cas, c'est fini : saute l'étape 6.

## 6. Si l'ancien accueil revient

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

## 8. Rendre la télé plus rapide

Le nouvel accueil ne corrige que la lenteur de l'accueil. Cette étape s'occupe du reste. Fais une chose à la fois et regarde si ça va mieux.

1. **Désinstaller les applis que tu n'utilises pas**, dans **Paramètres > Applis**.
2. **Vider les fichiers temporaires.** Tes comptes et tes réglages ne sont pas touchés :

   ```bash
   adb shell pm trim-caches 999999999999
   ```

3. **Raccourcir les animations** : dans **Options pour les développeurs**, mets les trois « Échelle d'animation » sur **0,5x**. Pour annuler, remets **1x**.
4. **Mettre l'ancien accueil en pause** (étape 6), même s'il ne revient pas : il ne tourne alors plus en arrière-plan. Vérifie d'abord que le nouveau s'affiche bien après un redémarrage.
5. **Redémarrer complètement :**

   ```bash
   adb reboot
   ```

6. **Mettre en pause ce qui ne sert plus.** Sur cette télé, c'est ce qui prenait de la mémoire pour rien :

   - l'assistant vocal (le micro de la télécommande ne cherche plus) ;
   - les recommandations de l'ancien accueil ;
   - PatchWall et Xiaomi TV+.

   ```bash
   adb shell 'for p in com.google.android.katniss com.google.android.tvrecommendations com.mitv.tvhome.atv com.mitv.tvhome.mitvplus; do pm disable-user --user 0 $p; done'
   ```

   Pour tout remettre :

   ```bash
   adb shell 'for p in com.google.android.katniss com.google.android.tvrecommendations com.mitv.tvhome.atv com.mitv.tvhome.mitvplus; do pm enable $p; done'
   ```

Refais ensuite les mesures de l'étape 3 et compare.

Si c'est encore lent, le dernier recours est de remettre la télé à zéro (**Paramètres > Préférences relatives à l'appareil > À propos > Réinitialiser**). Remets d'abord en marche tout ce que tu as mis en pause (étapes 7 et 8). Cela efface tout : il faudra se reconnecter à chaque appli, puis réinstaller cet accueil.

Ne désactive pas d'applis Xiaomi ou Google au hasard, même si une liste sur internet le conseille.

## 9. Quand tout marche

Désactive **Débogage USB** dans les options pour les développeurs : cet accès n'a plus d'utilité au quotidien. Réactive-le pour une mise à jour ou pour revenir en arrière.
