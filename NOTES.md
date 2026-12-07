# Déposer une déclaration en confiance

**Boris Bodin · Exercice technique SINAPSE · Décembre 2026**

## Un dépôt, une seule imputation

Si un employeur clique sur « Déposer » puis perd la connexion, il ignore si sa déclaration a été reçue. Il doit pouvoir recommencer et obtenir une confirmation sans que son compte soit crédité deux fois. J’ai pris ce scénario comme point de départ pour le service et pour l’écran.

**Hypothèses métier.** Un employeur connu possède un compte et dépose une seule déclaration par mois. Le montant saisi est la base sur laquelle sont calculées les cotisations. J’ai retenu un taux de 10 % pour l’exercice. Une déclaration enregistrée reste inchangée. Deux instances peuvent recevoir le même dépôt, ou traiter simultanément deux mois différents pour le même compte.

**Cohérence du compte.** Dans le service fourni, la méthode privée annotée `@Transactional` est appelée depuis la même classe. Cet appel ne passe pas par le proxy Spring. Une déclaration peut donc rester enregistrée après un échec du calcul. J’ai placé la transaction sur la méthode publique de dépôt et demandé explicitement son annulation sur `CalculException`, une exception vérifiée. Si le compte manque, le dépôt échoue. Un test d’intégration vérifie que la transaction ne laisse ni déclaration ni avis. Le solde est incrémenté directement en base pour que deux périodes déposées simultanément conservent chacune leur effet.

**Renvoi du portail.** La contrainte d’unicité sur l’employeur, l’année et le mois permet à PostgreSQL d’arbitrer deux dépôts simultanés. Le premier reçoit une confirmation (201). Un montant identique redonne la même confirmation (200). Un montant différent produit un conflit (409). J’ai fait réintroduire le contrôle d’existence avant insertion. Le test concurrent a échoué alors que le test séquentiel passait. Un second test vérifie qu’avec deux montants concurrents, le solde correspond au seul dépôt accepté.

**Avis d’échéance.** Un envoi JMS direct peut annoncer une déclaration ensuite annulée. Le déplacer après le commit laisse un autre risque : si Artemis est indisponible à cet instant, la déclaration existe, mais l’avis est perdu. J’ai retenu une outbox PostgreSQL. Un traitement reprend les avis en attente et réserve chaque ligne avec `FOR UPDATE SKIP LOCKED`. Un arrêt après l’envoi JMS et avant le marquage en base peut provoquer un second envoi. Artemis reçoit donc un identifiant de dédoublonnage stable dérivé de la clé métier. Le corps JMS conserve le format fourni, l’identifiant employeur seul. La période figure dans l’identifiant technique de dédoublonnage. Pour un consommateur réel, je formaliserais une clé d’événement et une période exploitables. La démonstration porte sur un broker unique et son cache de dédoublonnage est borné.

**Déploiement sur plusieurs instances.** La contrainte en base protège le dépôt quelle que soit l’instance qui le traite.

**Sessions.** La session HTTP reste locale à chaque instance. Cette version suppose que les requêtes d’une même session arrivent sur la même instance.

## Un formulaire utilisable au clavier et à l’oreille

**Saisir et confirmer.** J’ai choisi deux listes natives, Mois et Année, regroupées sous « Période ». Elles évitent d’imposer un format de date à saisir et offrent les commandes clavier habituelles du navigateur. Les années proposées vont de l’année en cours aux deux précédentes. Pendant l’envoi, un second clic ne déclenche pas de nouvelle requête. À la fin, le focus rejoint le résultat. En cas de conflit ou de panne réseau, l’employeur retrouve sa saisie. Si sa session expire, il peut se reconnecter avec le même identifiant et reprendre sa déclaration.

**Essais avec NVDA.** Sous Chrome, le journal de parole m’a permis de repérer des erreurs annoncées deux fois et une aide répétée sur Mois et Année. J’ai regroupé l’aide et conservé une seule annonce des champs à corriger. J’ai écarté le récapitulatif visible, qui alourdissait le formulaire. Le focus rejoint le premier champ invalide, y compris si le montant est vide, un cas que les premiers tests manquaient. En retirant temporairement ce déplacement du focus, j’ai vérifié que le test échouait.

**Ce que ces essais couvrent.** Après la refonte graphique, j’ai refait avec succès le parcours au clavier avec NVDA sur l’interface finale. Les tests axe portent sur les composants. Les règles qui dépendent de la page entière et les résultats indéterminés restent à examiner. Il reste à essayer le parcours avec d’autres couples navigateur et lecteur d’écran, sur mobile et auprès d’employeurs peu à l’aise avec le numérique.

## Design system

**Champs de saisie.** Je proposerai un composant qui exige un libellé visible et relie automatiquement le contrôle natif à son aide et à son erreur. Le champ de période regrouperait les deux listes sous une légende commune. Le formulaire piloterait le focus et l’annonce des champs à corriger pour que plusieurs erreurs restent compréhensibles à l’oreille.

**Encart de résultat.** Je proposerai un seul composant avec plusieurs variantes, succès, warning, info et erreur. Chacune afficherait un titre explicite, un message court et, si nécessaire, une action. Après un dépôt, l’encart de succès rappellerait la période et le montant. En cas de réponse perdue, l’encart d’erreur expliquerait que la confirmation manque et proposerait de renvoyer la déclaration. Le titre donnerait le sens de l’encart même sans couleur. Je vérifierai au clavier et avec NVDA que le résultat est annoncé une seule fois et que l’action est facile à atteindre.

## Avec plus de temps

**Pièce jointe facultative.** J’ai différé cette fonctionnalité pour tenir les quatre heures. L’employeur pourrait glisser son fichier dans une zone de dépôt ou utiliser le bouton « Choisir un fichier » au clavier. Pendant le transfert, une barre de progression afficherait le nom du fichier et le pourcentage envoyé. Le lecteur d’écran annoncerait le début du transfert, puis sa réussite ou son échec. En cas de coupure, l’employeur pourrait réessayer en conservant sa saisie. La confirmation du dépôt resterait distincte de celle du transfert.

**Suivi des déclarations.** J’aimerais que l’employeur puisse voir, dès l’ouverture du portail, quels mois il a déjà déclarés et lesquels restent à déclarer. J’explorerais une vue par année, éventuellement un tableau avec un mois par ligne, un statut explicite (« Déclaré » ou « À déclarer ») et une action pour ouvrir la période à renseigner.

**Connexion par mot de passe.** Pour la démonstration, l’identifiant employeur suffit à ouvrir une session. J’ajouterais un mot de passe pour que chaque employeur puisse accéder à ses propres déclarations. Le champ serait compatible avec les gestionnaires de mots de passe et proposerait une commande accessible pour afficher ou masquer la saisie.

**Modification d’une déclaration** Pour l’exercice, j’ai choisi de conserver la déclaration initiale. Avec plus de temps, je permettrai à l’employeur de corriger une erreur de saisie après le dépôt.

**Tests sur mobile et sur d’autres navigateurs** J’ai vérifié le parcours sous Chrome avec NVDA. Avec plus de temps, je l’aurais aussi essayé sur un téléphone Android et un iPhone pour vérifier que les listes de période restent faciles à manipuler au toucher, que le clavier permet de saisir les centimes et que les messages d’erreur restent visibles quand il est ouvert. Sur ordinateur, j’aurais repris le même parcours avec Firefox et NVDA, puis avec Safari et VoiceOver, en prêtant attention à l’ordre du focus et à l’annonce de la confirmation.

**Test de bout en bout** J’aurais automatisé le cas où l’employeur perd la confirmation de son dépôt. Le test aurait piloté le navigateur et laissé le backend enregistrer la déclaration avant de simuler la perte de la réponse. Il aurait ensuite activé « Réessayer » et vérifié que l’employeur reçoit la confirmation pour la bonne période et le bon montant. Côté backend, j’aurais vérifié qu’il reste une seule déclaration, une seule imputation sur le compte et un seul avis enregistré.