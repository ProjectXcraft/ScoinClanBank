# Scoin - Clan Bank (Fabric 1.20.1)

Ce mod ajoute l'item **S coin** + un système de **banque de clan (2 clans)**.

## Compilation (Windows)

⚠️ Utilise **Gradle 8.10.2** (Gradle 9.x casse Fabric Loom 1.6.x).

Dans le dossier du projet :

```powershell
cd .\ScoinClanBank-Fabric-1.20.1
# ou si tu es déjà dedans, adapte juste le chemin

& "C:\Gradle\gradle-8.10.2\bin\gradle.bat" build
```

Le .jar final sera dans :
`build/libs/`

## Installation

- Mets le `.jar` dans `mods/` du **serveur** (et aussi sur le **client** si tu veux voir l'item correctement).

## Commandes

### Admin (OP)
- `/scoin give <joueurs> <amount>` : donne des S coin
- `/scoin clans set <clan1> <clan2>` : configure les 2 clans
- `/scoin clan force <joueur> <clan>` : force un joueur dans un clan
- `/scoin season end` : termine la saison + annonce le vainqueur (bloque l'encaissement)
- `/scoin season reset` : remet les soldes à 0 (garde les clans & membres)
- `/scoin season resetall` : remet les soldes à 0 + efface les membres (les joueurs re-join)

### Joueurs
- `/scoin clan join <clan>` : rejoint un clan (1 seule fois)
- `/scoin clan info` : affiche ton clan + solde
- `/scoin cash all` : encaisse tous tes S coin dans le compte du clan
- `/scoin cash <amount>` : encaisse une quantité
- `/scoin balance` : solde du clan
- `/scoin top` : classement des clans

