# Score Ping-Pong — app Android

Compteur de score de tennis de table, en Java, sans aucune bibliothèque externe.
Android 8.0 ou plus récent.

## Fonctionnalités
- Réglages : noms des joueurs, **points par manche personnalisables** (5, 11, 21 ou autre valeur),
  2 points d'écart (activable/désactivable), match en 1, 3, 5 ou 7 manches,
  premier serveur choisi ou tiré au sort. Les derniers réglages sont mémorisés.
- On touche la moitié d'écran d'un joueur pour lui donner le point, avec une petite vibration.
- Bouton « Annuler » : revient en arrière point par point, même après la fin d'une manche.
- Service automatique : changement tous les 2 points, puis à chaque point à l'égalité
  (10-10 en 11 points, 4-4 en 5 points). Le serveur de départ alterne à chaque manche.
- Indication « Balle de manche » / « Balle de match » et rappel des scores des manches.
- **Voix enregistrée** (res/raw : v_* pour les mots, n_* pour les noms de joueurs) ;
  la voix du téléphone prend le relais pour ce qui n'est pas enregistré.
- **Annonce vocale** du score (score du serveur en premier, puis qui sert), des balles de manche/match,
  des fins de manche et du vainqueur. Bouton 🔊 / 🔇 pour couper le son.
- **Changement de côté** : les deux moitiés d'écran s'échangent à chaque manche, et dans chaque
  manche quand un joueur atteint le score réglé (6 par défaut, 0 = jamais), avec annonce.
- **Tournoi** : poules (chacun contre tous) puis tableau final (finale, demies ou quarts selon le
  nombre de joueurs, de 3 à 16). Tirage au sort ou selon l'ordre de la liste (têtes de série).
  Classements automatiques, qualifiés en couleur, matchs lancés depuis le tournoi.
- **Historique et statistiques** : chaque match terminé est enregistré (date, durée, scores) ;
  classement des joueurs (joués, victoires, défaites, %) et face-à-face. Les noms déjà utilisés
  sont proposés à la saisie. Appui long sur un match pour le supprimer.
- Écran toujours allumé pendant le match, fonctionne en portrait et en paysage.
- Fin de match : vainqueur et détail des manches, avec Revanche / Nouveau match.

## Obtenir l'APK
1. Installer **Android Studio** (gratuit) : https://developer.android.com/studio
2. Décompresser ce dossier, puis dans Android Studio : **File > Open** et choisir le dossier `pingpong`.
3. Attendre la fin de la synchronisation Gradle (première fois : quelques minutes).
4. Menu **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
5. Le fichier se trouve dans `app/build/outputs/apk/debug/app-debug.apk`.
6. Copier l'APK sur le téléphone et l'ouvrir (autoriser l'installation d'applications inconnues).

Plus rapide : brancher le téléphone en USB avec le « débogage USB » activé et cliquer sur ▶ Run.

## Structure
- `Match.java` : les règles du jeu (aucune dépendance Android).
- `SetupActivity.java` : écran de réglages.
- `MatchActivity.java` : écran de comptage.
- `HistoryActivity.java`, `HistoryStore.java`, `MatchRecord.java`, `Stats.java` : historique et statistiques.
