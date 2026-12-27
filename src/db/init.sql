CREATE TABLE IF NOT EXISTS employe (
  numemp VARCHAR(32) NOT NULL PRIMARY KEY,
  nom VARCHAR(32) NOT NULL,
  prenom VARCHAR(32) NOT NULL,
  poste VARCHAR(32) NOT NULL,
  salaire INT NOT NULL CHECK (salaire >= 0)
);
INSERT INTO employe (numemp, nom, prenom, poste, salaire) VALUES
('E01', 'DOE', 'Jane', 'developpeur front-end', 800000),
('E02', 'DOE', 'John', 'developpeur back-end', 800000),
('E03', 'MARTIN', 'Alex', 'developpeur full-stack', 1000000);
CREATE TABLE IF NOT EXISTS conge (
  numconge VARCHAR(32) NOT NULL PRIMARY KEY,
  numemp VARCHAR(32) NOT NULL REFERENCES employe(numemp) ON UPDATE CASCADE ON DELETE CASCADE,
  motif VARCHAR(32) NOT NULL,
  nbrjr INT NOT NULL CHECK (nbrjr BETWEEN 1 AND 30),
  datedemande DATE NOT NULL,
  dateretour DATE NOT NULL CHECK (dateretour >= datedemande)
);
INSERT INTO conge (numconge, numemp, motif, nbrjr, datedemande, dateretour) VALUES
('C01', 'E02', 'maladie', 5, '2024-04-10', '2024-04-15');
CREATE TABLE IF NOT EXISTS pointage (
  numpointage INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  datepointage TIMESTAMP NOT NULL,
  numemp VARCHAR(32) NOT NULL REFERENCES employe(numemp) ON UPDATE CASCADE ON DELETE CASCADE,
  pointage VARCHAR(32) NOT NULL
);
INSERT INTO pointage (numpointage, datepointage, numemp, pointage) VALUES
(1, '2024-04-10 03:00:00', 'E03', 'oui');
