# Journal des versions

## v0.4.1 — course plus lisible (24/12/2026)

- 🔠 **Réponses en grand** sous la question, alignées sur les trois voies : la voie de la mascotte
  est surlignée, et toucher une réponse y emmène directement. Panneaux plus grands sur la piste.
- ⏳ **Ralentissement mieux placé** : il commence quand les portes sont proches et lisibles, et
  laisse toujours 5 secondes pour choisir, même à pleine vitesse (au moins 3,5 s en mode infini).
- 🇫🇷 **Questions en français** : les quiz de cours restés en anglais (générés avant le passage au
  français) sont écartés de la course, et le menu propose de les régénérer en français.

## v0.4.0 — course v2, mode infini, trophées et contre-la-montre (23/12/2026)

### Course aux portes
- ⏳ **Ralentissement systématique** à l'approche des panneaux pour laisser le temps de choisir.
- 🪙 **Pièces** sur les voies (+2 points) pour inciter à changer de voie.
- 🚧 **Barrières** aléatoires (−1 vie), jamais dans les derniers mètres avant les portes,
  jamais sur une pièce ni sur toute la largeur de la piste.
- ♾️ **Mode infini** : on court jusqu'à la dernière vie, de plus en plus vite ; le **temps de
  survie** est le record à battre.
- 🏆 **Trophées** bronze, argent, or et platine : sur le score (bonnes portes × combo + pièces)
  en classique, sur le temps de survie en infini. Le prochain palier est affiché en fin de partie.

### Contre-la-montre
- ⏱️ 60 secondes de calcul mental au pavé numérique, adapté à la classe, avec trophées et record.

### Succès
- Section **Trophées**, nouveaux records (points, survie, contre-la-montre, pièces) et 4 badges :
  🪙 Tirelire, ⏱️ Survivant, ⚡ Éclair, 🎖️ Médaille d'or.

## v0.3.0 — course aux portes (23/12/2026)

### Nouveautés
- 🏃 **Course aux portes** : un mini-jeu d'action. La mascotte court sur trois voies vers des portes
  qui portent chacune une réponse ; on glisse le doigt (ou on touche un côté de l'écran) pour passer
  par la bonne. 3 vies ❤️, combo multiplicateur (x2 dès 5 bonnes réponses d'affilée), vitesse qui
  augmente, correction affichée après chaque erreur.
- Trois modes, accessibles depuis l'accueil :
  - 🔢 **Calcul mental** adapté à la classe (additions, tables, divisions, doubles et moitiés,
    priorités, carrés, fractions) — illimité et sans connexion ;
  - 📖 **Conjugaison** (présent, futur, imparfait selon la classe) avec des réponses pièges
    tirées des autres personnes du verbe ;
  - 📚 **Mes cours** : les QCM et vrai/faux des fiches, ou d'une seule fiche depuis « Révise en jouant ».
- Record et plus long combo, XP et 3 nouveaux badges : 🏃 En piste !, 🚀 Inarrêtable, 🏁 Coureur de fond.

### Installation
Télécharger `MesCours-v0.3.0.apk` ci-dessous et l'installer par-dessus la version précédente.

## v0.2.0 — jeux d'apprentissage et NotebookLM 0.8.7 (23/12/2026)

### Nouveautés
- **Révise en jouant** : chaque fiche propose une grille de jeux, en plus du quiz et des exercices :
  - ✅ **Vrai ou faux** en rafale, avec explication après chaque réponse ;
  - ✏️ **Texte à trous** : taper le mot manquant, correction tolérante (accents, majuscules,
    articles, une faute de frappe), indice et réponse à la demande ;
  - 🔗 **Associer** mots et définitions, à partir du vocabulaire de la fiche ;
  - 🃏 **Cartes mémoire** à retourner, les cartes « à revoir » repassent en fin de paquet.
- **Gamification** : XP pour chaque partie (bonus sans faute) et 3 nouveaux badges :
  🎲 Touche-à-jeux, 🎮 Joueur assidu, 🐘 Mémoire d'éléphant.

### Mises à jour NotebookLM (notebooklm-py 0.8.7)
- Quiz du Studio générés directement en français et limités aux QCM à une bonne réponse ;
  la langue de sortie du compte NotebookLM n'est plus modifiée.
- Connexion Google acceptée même sans le cookie `__Secure-1PSIDTS` quand les autres cookies
  d'identification sont présents.
- Passerelle mise à jour vers notebooklm-py 0.8.7 (nouvelle route `/courses/{id}/games`) :
  relancer « Installer la passerelle » pour en profiter.

### Installation
Télécharger `MesCours-v0.2.0.apk` ci-dessous et l'installer par-dessus la version précédente :
cours, réglages et progression sont conservés.

## v0.1.0 — première version (11/11/2026)

Application Android pour réviser les cours des enfants, dans l'esprit de Knowunity.

### Fonctionnalités
- **Cours en photo** : photographier le cahier ou importer des photos de la galerie (jusqu'à 20 pages) ;
  l'IA découpe le cours en **fiches par thème** (résumé, points clés, vocabulaire, exemples),
  rangées par enfant et par matière.
- **Quiz** QCM (indice, explication, score, propositions mélangées) et **exercices** progressifs corrigés.
- **Résumé audio** NotebookLM par thème (court ou détaillé), avec lecteur intégré.
- **Écran « Cours »** : photos d'origine (plein écran, zoom), résumés audio et fiches de chaque cours.
- **Maths lisibles** : notation LaTeX convertie, fractions empilées.
- **Gamification** : XP, 10 niveaux, série de jours 🔥, 16 badges, écran « Succès », récompenses.
- **Trois moteurs IA** :
  - Gemini (API officielle, clé gratuite) ;
  - **NotebookLM intégré** (expérimental) : client natif Rust `nlm-core`, sans passerelle,
    session Google chiffrée sur le téléphone ;
  - NotebookLM via la passerelle Python (PocketDock ou PC), installable et relancée depuis l'app.

### Installation
Télécharger `MesCours-v0.1.0.apk` ci-dessous, l'ouvrir sur le téléphone (autoriser les sources
inconnues). Elle s'installe par-dessus les APK de test précédentes (même signature).

### Limites connues
- Le moteur NotebookLM intégré et la passerelle reposent sur des protocoles **non officiels** :
  ils peuvent cesser de fonctionner si Google modifie NotebookLM.
- Lecture audio écran éteint et notification « résumé prêt » app fermée : pas encore (#13).
- Validation sur téléphone en cours pour plusieurs évolutions (#10 à #14).
