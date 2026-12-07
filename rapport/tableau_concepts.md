# TP3 – Point 5 : tableau global des concepts clés de la communication dans les architectures distribuées

Les concepts sont regroupés selon le plan du cours (chapitres 3 et 4). La dernière colonne indique le lien avec le code du TP3 lorsqu'il y en a un.

## 1. Communication

| Concept | Définition | Problème résolu ou posé | Exemple | Lien avec le TP3 |
|---|---|---|---|---|
| Transparence de communication | Le programmeur communique avec un processus distant comme avec un processus local, sans voir le réseau. | Cache la complexité du réseau (adresses, protocoles). | Appeler une méthode distante comme une méthode locale. | Le canal interne simule le réseau (`CanalReseau`). |
| Absence de mémoire partagée | Les nœuds n'ont pas de mémoire commune : ils échangent uniquement des messages. | Impose de synchroniser par messages ; des messages retardés peuvent conduire à de mauvaises décisions. | Deux serveurs qui n'ont que des messages pour se mettre d'accord. | Chaque `Processus` a ses propres files et son horloge, et n'échange que des `Message`. |
| Communication synchrone | L'émetteur attend la réponse avant de continuer. | Simple à programmer, mais bloquant et sensible aux retards et aux pannes. | Un appel RPC. | Un processus attend ses REPLY avant d'entrer en SC. |
| Communication asynchrone | L'émetteur envoie sans attendre la réponse. | Meilleur débit, mais messages retardés, perdus ou dupliqués. | File de messages, messagerie. | Les messages partent dans des threads avec un délai de 300 à 800 ms. |
| Communication orientée message | Primitives `send()` / `receive()` pour échanger des messages. | Base de toute coordination sans mémoire partagée. | Envoi d'un message REQUEST à tous les autres. | `diffuserMessage()` et `recevoirMessage()`. |
| Communication par flux (sockets TCP/UDP) | Échange d'un flux d'octets : TCP est fiable et ordonné, UDP est rapide mais sans garantie. | Choix entre fiabilité et rapidité. | Un client et un serveur TCP (Partie A du chapitre 2). | Non utilisé : le TP simule le réseau en mémoire. |
| RPC (Remote Procedure Call) | Mécanisme qui exécute une fonction sur une autre machine comme un appel local. | Cache le réseau, mais dépend de lui (retards, pannes, compatibilité entre machines). | `addition(3, 5)` exécutée sur un serveur. | Concept de cours (RMI, gRPC, SOAP en sont des dérivés). |
| Stub | Composant intermédiaire entre le programme et le réseau (stub client et stub serveur). | Prépare l'appel, l'envoie, reçoit et renvoie le résultat. | Le stub client convertit les arguments, le stub serveur exécute et renvoie. | Concept de cours. |
| Marshalling (sérialisation) | Conversion des arguments en une forme transmissible sur le réseau. | Permet d'envoyer des données entre machines hétérogènes. | Objet transformé en JSON ou en octets. | Concept de cours. |
| Risques de communication | Perte, duplication et retard des messages. | Peut bloquer ou fausser un protocole de coordination. | Un REPLY perdu. | Observé avec `PROBA_PERTE` : un processus attend indéfiniment. |
| Détection de défaillances | Savoir qu'un processus est en panne. | Éviter d'attendre indéfiniment un nœud mort. | Délai d'attente (timeout) ou « battement de cœur ». | `enPanne` et `nbPannes()` : on n'attend plus les REPLY des processus en panne. |

## 2. Temps et ordre des événements

| Concept | Définition | Problème résolu ou posé | Exemple | Lien avec le TP3 |
|---|---|---|---|---|
| Synchronisation physique | Aligner les horloges matérielles des machines sur le temps réel (UTC). | Les horloges dérivent : sans synchronisation, l'ordre des événements est faux. | NTP, algorithme de Cristian, algorithme de Berkeley. | Non utilisée : on emploie des horloges logiques. |
| Horloge logique de Lamport | Chaque processus a un compteur : +1 à chaque événement, et `max(local, reçu) + 1` à la réception. | Ordonne les événements sans horloge commune. Si A précède B causalement, alors L(A) < L(B). | P1 est à t=5, reçoit un message à t=9, passe à t=10. | `tick()` / `majHorloge()` ; `horlogeLamport` dans la Partie B. |
| Horloge vectorielle | Un vecteur de compteurs, un par processus. | Détecte la causalité fine et la concurrence entre événements, ce que Lamport ne fait pas. | Distinguer deux écritures concurrentes de deux causalement liées. | Concept de cours (non codé). |
| Horloge matricielle | Extension aux grands systèmes. | Suivi de la connaissance de chaque processus sur les autres. | Systèmes très étendus. | Concept de cours (non codé). |

## 3. Coordination et exclusion mutuelle

| Concept | Définition | Problème résolu ou posé | Exemple | Lien avec le TP3 |
|---|---|---|---|---|
| Coordination | Ensemble des mécanismes qui font travailler plusieurs processus de façon ordonnée vers un objectif commun. | Concurrence, absence de mémoire partagée, ordre des événements, pannes. | Deux serveurs qui ne modifient pas le même fichier en même temps. | Tout le TP3. |
| Section critique (SC) | Partie de code qui accède à une ressource partagée ; un seul processus à la fois. | Évite les accès simultanés et la corruption de données. | Double débit sur un compte bancaire. | `entrerSC()` / `entrerSectionCritique()`. |
| Exclusion mutuelle distribuée | Garantit que deux processus de nœuds différents ne sont jamais en SC en même temps. | Propriétés visées : exclusion, progression, équité, tolérance aux pannes. | L'algorithme de Lamport avec REQUEST / REPLY / RELEASE. | Parties A et B. |
| Algorithme centralisé | Un nœud chef gère l'accès à la SC. | Simple et peu de messages, mais point de défaillance unique. | Un serveur de verrous. | Concept de cours. |
| Algorithme à jeton (Token Ring) | Un jeton unique circule ; le posséder donne le droit d'entrer en SC. | Pas de point unique de défaillance, mais la perte du jeton bloque le système. | Anneau logique de nœuds. | Concept de cours. |
| Algorithme décentralisé (Ricart-Agrawala) | Chaque nœud demande l'accès à tous les autres, qui répondent OK ou refusent. | Pas de chef, tolérant aux pannes, mais coûteux : 2·(N−1) messages par demande. | Demande diffusée à tous. | Concept de cours, voisin de l'algorithme codé. |
| Algorithme de Lamport (TP3) | Diffusion de REQUEST, REPLY de tous, file ordonnée par (horloge, identifiant), RELEASE à la sortie. | Ordre total des demandes : une seule demande en tête de file. | Le processus dont la demande est la plus ancienne entre en SC. | Coût mesuré : environ 3N messages par entrée en SC (graphe du point 4). |
| Deadlock (interblocage) | Des processus s'attendent mutuellement et aucun ne progresse. | Blocage définitif ; nécessite attente circulaire, détention et attente, pas de préemption, exclusion mutuelle. | A attend B qui attend A. | Blocage observé quand un REPLY est perdu. |
| Tolérance aux pannes | Capacité du système à continuer malgré la défaillance de nœuds. | Un nœud qui tombe en pleine transaction ne doit pas bloquer les autres. | Serveur qui tombe pendant une transaction. | `PROBA_PANNE` et panne de P2. |

## 4. Cohérence

| Concept | Définition | Problème résolu ou posé | Exemple | Lien avec le TP3 |
|---|---|---|---|---|
| Cohérence | Toutes les copies d'une donnée répliquée restent compatibles et à jour. | Évite que les utilisateurs voient des valeurs différentes. | Base de données répliquée. | Concept de cours. |
| Réplication / incohérence des répliques | Plusieurs copies d'une même donnée peuvent diverger si les mises à jour ne sont pas propagées. | Lecture de données obsolètes, conflits d'écriture. | Profil modifié sur le serveur A, pas encore sur B. | Concept de cours. |
| Propagation des mises à jour | Diffuser rapidement les modifications à toutes les copies. | Difficile avec un réseau asynchrone. | Deux clients modifient le même document sur deux serveurs. | Concept de cours. |
| Ordonnancement des opérations | Appliquer les mises à jour dans le même ordre sur toutes les copies. | Ordre global nécessaire. Solution : horloges logiques. | Débiter un compte avant d'en créditer un autre, partout. | Ordre prévu par Lamport (horloge, puis identifiant). Le code du TP utilise une file FIFO, d'où les entrées simultanées observées. |
| Latence du réseau | Délais de transmission variables. | Un client peut lire une donnée avant l'arrivée de la mise à jour. | Lecture sur un serveur local pas encore à jour. | Délai aléatoire de 300 à 800 ms dans `CanalReseau`. |
| Pannes et partitions (split-brain) | Un réseau coupé en deux laisse deux groupes écrire isolément. | Incohérence temporaire ou permanente à la reconnexion. | Deux clusters qui acceptent des écritures. | Concept de cours. |
| Conflits d'écriture | Deux processus modifient la même donnée simultanément. | Résolus par verrouillage, transactions distribuées ou résolution de conflits. | Inventaire modifié par deux magasins. | Concept de cours. |
| Cohérence éventuelle | Les copies deviennent cohérentes avec le temps, pas immédiatement. | Une lecture juste après une écriture peut renvoyer l'ancienne valeur. | Cassandra. | Concept de cours. |
| Verrouillage en deux phases (2PL) | Phase de croissance (acquérir les verrous) puis phase de décroissance (les libérer, sans plus en acquérir). | Garantit des transactions sérialisables, donc cohérentes ; n'empêche pas les deadlocks. | Un virement verrouille les comptes A et B. | Concept de cours (non codé). |

## 5. Consensus

| Concept | Définition | Problème résolu ou posé | Exemple | Lien avec le TP3 |
|---|---|---|---|---|
| Consensus | Des processus s'accordent sur une valeur unique malgré les pannes et retards. | Désigner un leader, valider des transactions distribuées, synchroniser des copies. Propriétés : validité, accord, terminaison, tolérance aux fautes. | Élection d'un leader dans un cluster. | Concept de cours. |
| Paxos | Algorithme de consensus avec rôles Proposer, Acceptor et Learner. | Robuste et tolérant aux pannes, mais difficile à implémenter directement. | Accord sur une valeur malgré des nœuds défaillants. | Concept de cours. |
| Raft | Algorithme de consensus plus intuitif : un leader gère la réplication des journaux, les followers le suivent, les candidats participent aux élections. | Même rôle que Paxos, plus facile à comprendre et à implémenter. | etcd, Consul. | Concept de cours. |
