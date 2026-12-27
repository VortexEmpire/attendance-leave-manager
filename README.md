# Gestion de pointage et de congé

Application desktop Java Swing de gestion des employés, des pointages, des congés, des absences et des fiches de paie PDF.

## Fonctionnalités

- Employés : ajout, modification, archivage, recherche instantanée, tri des salaires, dates d'embauche et de sortie, masques de saisie automatiques pour les dates et les salaires.
- Congés : congé annuel avec quota de 30 jours ouvrés par an et prorata embauche/sortie, maladie, maternité, congé sans solde, absence sans motif automatique les jours ouvrés.
- Pointages : présent/absent, jours ouvrés, week-ends, jours fériés et jours d'exception inversables.
- Jours restants : quota, jours pris et jours restants par employé.
- Fiche de paie : aperçu dans l'application, PDF moderne, salaire prorata, retenues, régularisations, mention provisoire pour le mois en cours.
- Interface sombre vert forêt et or, en français, anglais et allemand.
- Base de données H2 embarquée, sauvegarde quotidienne locale, aucune installation de serveur de base de données.

## Technique

- Java 21, Swing
- H2 Database embarquée
- iText pour la génération PDF

Les données sont conservées localement dans le dossier `.pointage-conge` du répertoire personnel de l'utilisateur.

## Compiler

Placer les bibliothèques H2 et iText dans un dossier `lib`, puis compiler les sources :

```bash
javac -cp "lib/*" -d out $(find src -name "*.java")
cp -r src/db out/
java -cp "out:lib/*" Sources.NewJFrame
```

Sous Windows, remplacer `:` par `;` dans le classpath.

## Licence

Ce projet est distribué sous licence MIT. Voir le fichier `LICENSE`.
